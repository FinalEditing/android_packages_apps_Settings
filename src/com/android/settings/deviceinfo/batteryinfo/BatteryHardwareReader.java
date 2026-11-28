/*
 * Copyright (C) 2026 RisingOS (revived) Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.deviceinfo.batteryinfo;

import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settingslib.fuelgauge.BatteryUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Kernel-agnostic hardware telemetry reader for battery and charging subsystems.
 *
 * <p>Dynamically discovers Linux {@code /sys/class/power_supply/*} nodes (and
 * {@code /sys/class/qcom-battery}) with graceful fallback to Android's {@link BatteryManager}
 * APIs so that real hardware values are read accurately across stock and third-party kernels
 * without ever fabricating unavailable sensor data.
 */
public final class BatteryHardwareReader {

    private static final String POWER_SUPPLY_ROOT = "/sys/class/power_supply";
    private static final String QCOM_BATTERY_DIR = "/sys/class/qcom-battery";

    public static final long INVALID_LONG = Long.MIN_VALUE;
    public static final int INVALID_INT = Integer.MIN_VALUE;

    private static final String[] PREFERRED_BATTERY_NAMES = {
            "battery", "Battery", "BAT0", "BAT1", "main_battery"
    };
    private static final String[] PREFERRED_BMS_NAMES = {
            "bms", "fg", "max170xx_battery", "cw2015-battery", "bq27xxx-battery", "fuel_gauge"
    };
    private static final String[] PREFERRED_USB_NAMES = {
            "usb", "pc_port", "main", "ac", "dc", "wireless", "wls"
    };
    private static final String[] PREFERRED_CP_NAMES = {
            "charge_pump_master", "cp_master", "charge_pump", "cp_slave", "parallel"
    };
    private static final String[] PREFERRED_VERIFY_NAMES = {
            "batt_verify", "xiaomi_verify", "battery_verify"
    };

    private static volatile BatteryHardwareReader sInstance;

    private final Context mAppContext;
    private final Object mDiscoveryLock = new Object();

    private List<File> mBatteryDirs = Collections.emptyList();
    private List<File> mBmsDirs = Collections.emptyList();
    private List<File> mUsbDirs = Collections.emptyList();
    private List<File> mCpDirs = Collections.emptyList();
    private List<File> mVerifyDirs = Collections.emptyList();
    private boolean mDiscovered = false;

    /**
     * Detected sign multiplier for raw kernel battery current so that normalized current is always:
     * positive (+) = charging into battery, negative (-) = discharging from battery.
     * 0 = undecided, +1 = Linux standard, -1 = QTI/Qualcomm inverted convention.
     */
    private volatile int mCurrentSignMultiplier = 0;

    /**
     * Detected multiplier for raw current unit: 1 for microamperes (Linux ABI), 1000 for mA.
     */
    private volatile int mCurrentUnitMultiplier = 1;

    private volatile BatteryTelemetrySnapshot mLastSnapshot;

    private BatteryHardwareReader(@NonNull Context context) {
        mAppContext = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
    }

    @NonNull
    public static BatteryHardwareReader getInstance(@NonNull Context context) {
        BatteryHardwareReader instance = sInstance;
        if (instance == null) {
            synchronized (BatteryHardwareReader.class) {
                instance = sInstance;
                if (instance == null) {
                    instance = new BatteryHardwareReader(context);
                    sInstance = instance;
                }
            }
        }
        return instance;
    }

    @Nullable
    public BatteryTelemetrySnapshot getCachedSnapshot() {
        return mLastSnapshot;
    }

    /**
     * Captures a coherent atomic snapshot of all real hardware battery and charger telemetry.
     * Safe to invoke from a background worker thread (recommended) or fallback sync paths.
     */
    @NonNull
    public BatteryTelemetrySnapshot readSnapshot(@Nullable Context callerContext) {
        final Context ctx = callerContext != null ? callerContext : mAppContext;
        ensureDiscovered();

        final Intent batteryIntent = BatteryUtils.getBatteryIntent(ctx);
        final BatteryManager bm = ctx.getSystemService(BatteryManager.class);

        // 1. Power path / plugged / online detection
        final int intentPlugged = batteryIntent != null
                ? batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) : 0;
        final boolean usbOnline = readAnyOnline(mUsbDirs);
        final boolean isPowerConnected = usbOnline || intentPlugged != 0;

        // 2. Bypass & input_suspend hardware state
        final Boolean inputSuspended = readInputSuspend();
        final BypassProbeResult bypassProbe = readBypassState();
        final boolean isInputSuspended = Boolean.TRUE.equals(inputSuspended);

        // 3. Battery status (live sysfs preferred over sticky intent)
        final String rawStatusText = readStringFromDirs(mBatteryDirs, "status");
        int status = parseBatteryStatus(rawStatusText);
        if (status == BatteryManager.BATTERY_STATUS_UNKNOWN && batteryIntent != null) {
            status = batteryIntent.getIntExtra(
                    BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN);
        }

        final boolean bypassActive = isPowerConnected
                && !isInputSuspended
                && bypassProbe.supported
                && bypassProbe.chargingDisabled;

        // 4. Battery level (%) & live charge counter (uAh)
        int level = readIntFromDirs(mBatteryDirs, "capacity");
        if (level < 0 || level > 100) {
            level = readIntFromDirs(mBmsDirs, "capacity");
        }
        if ((level < 0 || level > 100) && bm != null) {
            int propCap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if (propCap >= 0 && propCap <= 100) {
                level = propCap;
            }
        }
        if ((level < 0 || level > 100) && batteryIntent != null) {
            int rawLevel = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (rawLevel >= 0 && scale > 0) {
                level = Math.round((rawLevel * 100f) / scale);
            }
        }

        long chargeCounterUah = normalizeCapacityUah(
                readLongFromDirs(mBatteryDirs, "charge_counter"));
        if (chargeCounterUah <= 0) {
            chargeCounterUah = normalizeCapacityUah(
                    readLongFromDirs(mBmsDirs, "charge_counter"));
        }
        if (chargeCounterUah <= 0 && bm != null) {
            long propCc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
            if (propCc > 0 && propCc != Long.MIN_VALUE) {
                chargeCounterUah = normalizeCapacityUah(propCc);
            }
        }

        final int rawCapacityTenthsPct = readRawCapacityTenthsPct(level);

        // 5. Voltage (uV), Avg Voltage (uV), VPH_PWR (uV), OCV (uV), Min/Max range (uV)
        long voltageUv = normalizeVoltageUv(readLongFromDirs(mBatteryDirs, "voltage_now"));
        if (voltageUv <= 0) {
            voltageUv = normalizeVoltageUv(readLongFromDirs(mBmsDirs, "voltage_now"));
        }
        if (voltageUv <= 0 && batteryIntent != null) {
            int mv = batteryIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
            if (mv > 0) {
                voltageUv = mv * 1000L;
            }
        }

        long voltageAvgUv = normalizeVoltageUv(readLongFromDirs(mBmsDirs, "voltage_avg"));
        if (voltageAvgUv <= 0) {
            voltageAvgUv = normalizeVoltageUv(readLongFromDirs(mBatteryDirs, "voltage_avg"));
        }

        long voltageVphUv = normalizeVoltageUv(readLongFromDirs(mUsbDirs, "voltage_vph"));
        if (voltageVphUv <= 0) {
            voltageVphUv = normalizeVoltageUv(readLongFromDirs(mBatteryDirs, "voltage_vph"));
        }
        if (voltageVphUv <= 0) {
            voltageVphUv = normalizeVoltageUv(readLongFromDirs(mBmsDirs, "voltage_vph"));
        }

        long voltageOcvUv = normalizeVoltageUv(readLongFromDirs(mBmsDirs, "voltage_ocv"));
        if (voltageOcvUv <= 0) {
            voltageOcvUv = normalizeVoltageUv(readLongFromDirs(mBatteryDirs, "voltage_ocv"));
        }

        long voltageMinUv = normalizeVoltageUv(
                readLongFromDirs(mBmsDirs, "voltage_min", "voltage_min_design"));
        if (voltageMinUv <= 0) {
            voltageMinUv = normalizeVoltageUv(
                    readLongFromDirs(mBatteryDirs, "voltage_min_design", "voltage_min"));
        }
        if (voltageMinUv <= 0 && bm != null) {
            long propVmin = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_VOLTAGE_MIN_DESIGN);
            if (propVmin > 0 && propVmin != Long.MIN_VALUE) {
                voltageMinUv = normalizeVoltageUv(propVmin);
            }
        }

        long voltageMaxUv = normalizeVoltageUv(
                readLongFromDirs(mBatteryDirs, "voltage_max", "voltage_max_design"));
        if (voltageMaxUv <= 0) {
            voltageMaxUv = normalizeVoltageUv(
                    readLongFromDirs(mBmsDirs, "voltage_max", "voltage_max_design"));
        }

        // 6. Charge current limits (FCC) & current unit calibration (bypass-safe!)
        long chargeCurrentLimitRaw = readLongFromDirs(mBatteryDirs, "constant_charge_current");
        long chargeCurrentMaxRaw = readLongFromDirs(mBatteryDirs, "constant_charge_current_max");
        long usbCurrentMaxRaw = readLongFromDirs(mUsbDirs,
                "input_current_settled", "current_max", "hw_current_max");
        calibrateCurrentUnit(chargeCurrentMaxRaw, chargeCurrentLimitRaw, usbCurrentMaxRaw);

        long chargeCurrentLimitUa = scaleCurrentUa(chargeCurrentLimitRaw);
        long chargeCurrentMaxUa = scaleCurrentUa(chargeCurrentMaxRaw);
        long usbCurrentMaxUa = scaleCurrentUa(usbCurrentMaxRaw);

        // 7. Live battery current (uA) & hardware average current (uA) + polarity normalization
        long rawCurrentNow = readLongFromDirs(mBatteryDirs, "current_now");
        if (rawCurrentNow == INVALID_LONG) {
            rawCurrentNow = readLongFromDirs(mBmsDirs, "current_now");
        }
        if (rawCurrentNow == INVALID_LONG && bm != null) {
            int propI = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (propI != Integer.MIN_VALUE) {
                rawCurrentNow = propI;
            }
        }

        long rawCurrentAvg = readLongFromDirs(mBmsDirs, "current_avg");
        if (rawCurrentAvg == INVALID_LONG) {
            rawCurrentAvg = readLongFromDirs(mBatteryDirs, "current_avg");
        }
        if (rawCurrentAvg == INVALID_LONG && bm != null) {
            int propIAvg = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE);
            if (propIAvg != Integer.MIN_VALUE) {
                rawCurrentAvg = propIAvg;
            }
        }

        long currentNowUa = INVALID_LONG;
        if (rawCurrentNow != INVALID_LONG) {
            long scaledNow = rawCurrentNow * mCurrentUnitMultiplier;
            calibrateCurrentSign(scaledNow, status, isPowerConnected, bypassActive, usbCurrentMaxUa);
            int sign = mCurrentSignMultiplier != 0 ? mCurrentSignMultiplier : 1;
            currentNowUa = scaledNow * sign;
        }

        long currentAvgUa = INVALID_LONG;
        if (rawCurrentAvg != INVALID_LONG) {
            long scaledAvg = rawCurrentAvg * mCurrentUnitMultiplier;
            int sign = mCurrentSignMultiplier != 0 ? mCurrentSignMultiplier : 1;
            currentAvgUa = scaledAvg * sign;
        }

        // 8. Live battery power (uW) computed atomically from live V_batt * I_batt
        long batteryPowerUw = INVALID_LONG;
        if (voltageUv > 0 && currentNowUa != INVALID_LONG) {
            batteryPowerUw = (voltageUv * currentNowUa) / 1_000_000L;
        }

        // 9. Battery temperature & charger IC temperature (tenths of C)
        int temperatureTenthsC = normalizeTempTenthsC(
                readIntFromDirs(mBatteryDirs, "temp"));
        if (temperatureTenthsC == INVALID_INT) {
            temperatureTenthsC = normalizeTempTenthsC(readIntFromDirs(mBmsDirs, "temp"));
        }
        if (temperatureTenthsC == INVALID_INT && batteryIntent != null) {
            int intentTemp = batteryIntent.getIntExtra(
                    BatteryManager.EXTRA_TEMPERATURE, INVALID_INT);
            if (intentTemp != INVALID_INT && isValidTempTenthsC(intentTemp)) {
                temperatureTenthsC = intentTemp;
            }
        }

        int chargerTempTenthsC = normalizeTempTenthsC(
                readIntFromDirs(mBatteryDirs, "charger_temp"));
        if (chargerTempTenthsC == INVALID_INT) {
            chargerTempTenthsC = normalizeTempTenthsC(readIntFromDirs(mUsbDirs, "temp"));
        }
        if (chargerTempTenthsC == INVALID_INT) {
            chargerTempTenthsC = normalizeTempTenthsC(
                    readIntFromDirs(mCpDirs, "die_temp", "temp"));
        }

        // 10. USB / Adapter input telemetry (VBUS, USBIN, Input Power, System Draw, PD, Type-C)
        long usbVoltageUv = INVALID_LONG;
        long usbCurrentNowUa = INVALID_LONG;
        long usbPowerUw = INVALID_LONG;
        long systemPowerDrawUw = INVALID_LONG;
        int pdActive = 0;
        long pdVoltageMinUv = INVALID_LONG;
        long pdVoltageMaxUv = INVALID_LONG;
        long pdCurrentMaxUa = INVALID_LONG;
        if (isPowerConnected) {
            usbVoltageUv = normalizeVoltageUv(readLongFromDirs(mUsbDirs, "voltage_now"));
            long rawUsbIn = readLongFromDirs(mUsbDirs, "input_current_now", "current_now");
            if (rawUsbIn != INVALID_LONG) {
                usbCurrentNowUa = Math.abs(rawUsbIn * mCurrentUnitMultiplier);
            } else {
                long rawCpIn = readLongFromDirs(mCpDirs, "input_current_now", "current_now");
                if (rawCpIn != INVALID_LONG) {
                    usbCurrentNowUa = Math.abs(rawCpIn * mCurrentUnitMultiplier);
                }
            }
            if (usbVoltageUv > 0 && usbCurrentNowUa >= 0) {
                usbPowerUw = (usbVoltageUv * usbCurrentNowUa) / 1_000_000L;
            }
            if (usbPowerUw > 0) {
                if (bypassActive) {
                    systemPowerDrawUw = usbPowerUw;
                } else if (batteryPowerUw != INVALID_LONG) {
                    long battInUw = Math.max(0L, batteryPowerUw);
                    if (usbPowerUw > battInUw) {
                        systemPowerDrawUw = usbPowerUw - battInUw;
                    }
                }
            }

            int rawPdActive = readIntFromDirs(mUsbDirs, "pd_active");
            if (rawPdActive > 0) {
                pdActive = rawPdActive;
                pdVoltageMinUv = normalizeVoltageUv(readLongFromDirs(mUsbDirs, "pd_voltage_min"));
                pdVoltageMaxUv = normalizeVoltageUv(readLongFromDirs(mUsbDirs, "pd_voltage_max"));
                pdCurrentMaxUa = scaleCurrentUa(readLongFromDirs(mUsbDirs, "pd_current_max"));
            }
        }

        final String chargeType = readStringFromDirs(mBatteryDirs, "charge_type");
        final String powerSourceLabel = detectPowerSourceProtocol(isPowerConnected, intentPlugged);

        final String typecMode = cleanHardwareLabel(readStringFromDirs(mUsbDirs, "typec_mode"));
        final int typecCcOrientation = readIntFromDirs(mUsbDirs, "typec_cc_orientation");
        final String connectorHealth = cleanHardwareLabel(
                readStringFromDirs(mUsbDirs, "connector_health"));
        final int moistureDetected = readIntFromDirs(mUsbDirs, "moisture_detected");

        // 10b. Hardware BMS Time-To-Full / Time-To-Empty (seconds)
        long timeToFullSec = INVALID_LONG;
        long timeToEmptySec = INVALID_LONG;
        if (isPowerConnected && !bypassActive && status == BatteryManager.BATTERY_STATUS_CHARGING) {
            long rawTtf = readLongFromDirs(mBmsDirs, "time_to_full_now", "time_to_full_avg");
            if (rawTtf <= 0) {
                rawTtf = readLongFromDirs(mBatteryDirs, "time_to_full_now", "time_to_full_avg");
            }
            if (rawTtf > 0 && rawTtf < 604_800L) {
                timeToFullSec = rawTtf;
            } else if (bm != null) {
                long computedMs = bm.computeChargeTimeRemaining();
                if (computedMs > 0) {
                    long sec = computedMs / 1000L;
                    if (sec > 0 && sec < 604_800L) {
                        timeToFullSec = sec;
                    }
                }
            }
        } else if (!isPowerConnected) {
            long rawTte = readLongFromDirs(mBmsDirs, "time_to_empty_avg", "time_to_empty_now");
            if (rawTte <= 0) {
                rawTte = readLongFromDirs(mBatteryDirs, "time_to_empty_avg", "time_to_empty_now");
            }
            if (rawTte > 0 && rawTte < 2_592_000L) {
                timeToEmptySec = rawTte;
            }
        }

        // 10c. Thermal throttling, IC die/skin health, and charging protection flags
        final int systemTempLevel = readIntFromDirs(mBatteryDirs,
                "system_temp_level", "charge_control_limit");
        final int systemTempLevelMax = readIntFromDirs(mBatteryDirs,
                "system_temp_level_max", "charge_control_limit_max");
        final String dieHealth = cleanHardwareLabel(readStringFromDirs(mBatteryDirs, "die_health"));
        String skinHealth = cleanHardwareLabel(readStringFromDirs(mBatteryDirs, "skin_health"));
        if (TextUtils.isEmpty(skinHealth)) {
            skinHealth = cleanHardwareLabel(readStringFromDirs(mUsbDirs, "skin_health"));
        }

        final int swJeitaEnabled = readIntFromDirs(mBatteryDirs, "sw_jeita_enabled");
        final int stepChargingEnabled = readIntFromDirs(mBatteryDirs, "step_charging_enabled");
        int fastchargeMode = readIntFromDirs(mUsbDirs, "fastcharge_mode");
        if (fastchargeMode == INVALID_INT) {
            fastchargeMode = readIntFromDirs(mBmsDirs, "fastcharge_mode");
        }
        if (fastchargeMode == INVALID_INT) {
            fastchargeMode = readIntFromDirs(mBatteryDirs, "fastcharge_mode");
        }
        final long chargeTermCurrentUa = normalizeTerminationCurrentUa(
                readLongFromDirs(mBatteryDirs, "charge_term_current"));

        // 11. Health, Capacities (real hardware ONLY), SoH, Cycle Count, ESR
        final String rawHealthText = readStringFromDirs(mBatteryDirs, "health");
        int health = parseBatteryHealth(rawHealthText);
        if (health == BatteryManager.BATTERY_HEALTH_UNKNOWN && batteryIntent != null) {
            health = batteryIntent.getIntExtra(
                    BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN);
        }

        long designCapacityUah = normalizeCapacityUah(
                readLongFromDirs(mBatteryDirs, "charge_full_design"));
        if (designCapacityUah <= 0) {
            designCapacityUah = normalizeCapacityUah(
                    readLongFromDirs(mBmsDirs, "charge_full_design"));
        }
        if (designCapacityUah <= 0 && batteryIntent != null) {
            int intentDesign = batteryIntent.getIntExtra(
                    BatteryManager.EXTRA_DESIGN_CAPACITY, -1);
            if (intentDesign > 0) {
                designCapacityUah = normalizeCapacityUah(intentDesign);
            }
        }

        long fullCapacityUah = normalizeCapacityUah(
                readLongFromDirs(mBatteryDirs, "charge_full"));
        if (fullCapacityUah <= 0) {
            fullCapacityUah = normalizeCapacityUah(
                    readLongFromDirs(mBmsDirs, "charge_full"));
        }
        if (fullCapacityUah <= 0 && batteryIntent != null) {
            int intentMax = batteryIntent.getIntExtra(
                    BatteryManager.EXTRA_MAXIMUM_CAPACITY, -1);
            if (intentMax > 0) {
                fullCapacityUah = normalizeCapacityUah(intentMax);
            }
        }

        int sohPercent = readIntFromDirs(mBmsDirs, "soh");
        if (sohPercent <= 0 || sohPercent > 100) {
            sohPercent = readIntFromDirs(mBatteryDirs, "state_of_health", "health_index");
        }
        if ((sohPercent <= 0 || sohPercent > 100) && bm != null) {
            int propSoh = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATE_OF_HEALTH);
            if (propSoh > 0 && propSoh <= 100) {
                sohPercent = propSoh;
            }
        }
        if ((sohPercent <= 0 || sohPercent > 100)
                && fullCapacityUah > 0 && designCapacityUah > 0) {
            int ratio = (int) Math.round((fullCapacityUah * 100.0) / designCapacityUah);
            if (ratio > 0) {
                sohPercent = Math.min(ratio, 100);
            }
        }

        int cycleCount = readIntFromDirs(mBatteryDirs, "cycle_count");
        if (cycleCount < 0) {
            cycleCount = readIntFromDirs(mBmsDirs, "cycle_count");
        }
        if (cycleCount < 0 && batteryIntent != null) {
            int intentCycles = batteryIntent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1);
            if (intentCycles >= 0) {
                cycleCount = intentCycles;
            }
        }

        int resistanceMohm = normalizeResistanceMohm(
                readLongFromDirs(mBmsDirs, "esr_actual", "resistance_now", "resistance"));
        if (resistanceMohm <= 0) {
            resistanceMohm = normalizeResistanceMohm(
                    readLongFromDirs(mBatteryDirs, "esr_actual", "resistance_now", "resistance"));
        }

        int esrNominalMohm = normalizeResistanceMohm(readLongFromDirs(mBmsDirs, "esr_nominal"));
        if (esrNominalMohm <= 0) {
            esrNominalMohm = normalizeResistanceMohm(readLongFromDirs(mBatteryDirs, "esr_nominal"));
        }

        int batteryAgeLevel = readIntFromDirs(mBmsDirs, "batt_age_level");
        if (batteryAgeLevel < 0) {
            batteryAgeLevel = readIntFromDirs(mBatteryDirs, "batt_age_level");
        }
        if (batteryAgeLevel < 0) {
            batteryAgeLevel = INVALID_INT;
        }

        int batteryAuthentic = readIntFromDirs(mVerifyDirs, "authentic");
        if (batteryAuthentic == INVALID_INT) {
            batteryAuthentic = readIntFromDirs(mBatteryDirs, "authentic");
        }
        if (batteryAuthentic == INVALID_INT) {
            batteryAuthentic = readIntFromDirs(mBmsDirs, "authentic");
        }

        // 12. Hardware specifications (technology, cell profile/model)
        String technology = readStringFromDirs(mBatteryDirs, "technology");
        if (TextUtils.isEmpty(technology) && batteryIntent != null) {
            technology = batteryIntent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
        }

        String batteryModel = cleanHardwareLabel(
                readStringFromDirs(mBmsDirs, "battery_type", "model_name"));
        if (TextUtils.isEmpty(batteryModel)) {
            batteryModel = cleanHardwareLabel(
                    readStringFromDirs(mBatteryDirs, "model_name", "battery_type", "manufacturer"));
        }
        if (TextUtils.isEmpty(batteryModel) && bm != null) {
            batteryModel = cleanHardwareLabel(
                    bm.getStringProperty(BatteryManager.BATTERY_PROPERTY_MODEL_NAME));
        }
        if (TextUtils.isEmpty(batteryModel) && bm != null) {
            batteryModel = cleanHardwareLabel(
                    bm.getStringProperty(BatteryManager.BATTERY_PROPERTY_MANUFACTURER));
        }

        final BatteryTelemetrySnapshot snapshot = new BatteryTelemetrySnapshot(
                status,
                rawStatusText,
                isPowerConnected,
                intentPlugged,
                bypassProbe.supported,
                bypassActive,
                isInputSuspended,
                level,
                rawCapacityTenthsPct,
                chargeCounterUah,
                voltageUv,
                voltageAvgUv,
                voltageVphUv,
                voltageOcvUv,
                voltageMinUv,
                voltageMaxUv,
                currentNowUa,
                currentAvgUa,
                batteryPowerUw,
                systemPowerDrawUw,
                timeToFullSec,
                timeToEmptySec,
                temperatureTenthsC,
                chargerTempTenthsC,
                usbVoltageUv,
                usbCurrentNowUa,
                usbCurrentMaxUa,
                usbPowerUw,
                chargeCurrentLimitUa,
                chargeCurrentMaxUa,
                chargeType,
                powerSourceLabel,
                pdActive,
                pdVoltageMinUv,
                pdVoltageMaxUv,
                pdCurrentMaxUa,
                typecMode,
                typecCcOrientation,
                connectorHealth,
                moistureDetected,
                systemTempLevel,
                systemTempLevelMax,
                dieHealth,
                skinHealth,
                swJeitaEnabled,
                stepChargingEnabled,
                fastchargeMode,
                chargeTermCurrentUa,
                health,
                rawHealthText,
                sohPercent,
                designCapacityUah,
                fullCapacityUah,
                cycleCount,
                resistanceMohm,
                esrNominalMohm,
                batteryAgeLevel,
                batteryAuthentic,
                technology,
                batteryModel
        );
        mLastSnapshot = snapshot;
        return snapshot;
    }

    private void ensureDiscovered() {
        if (mDiscovered) {
            return;
        }
        synchronized (mDiscoveryLock) {
            if (mDiscovered) {
                return;
            }
            final Set<File> batterySet = new LinkedHashSet<>();
            final Set<File> bmsSet = new LinkedHashSet<>();
            final Set<File> usbSet = new LinkedHashSet<>();
            final Set<File> cpSet = new LinkedHashSet<>();
            final Set<File> verifySet = new LinkedHashSet<>();

            final File root = new File(POWER_SUPPLY_ROOT);
            // Add well-known preferred names first so ordering is deterministic
            addIfDir(root, PREFERRED_BATTERY_NAMES, batterySet);
            addIfDir(root, PREFERRED_BMS_NAMES, bmsSet);
            addIfDir(root, PREFERRED_USB_NAMES, usbSet);
            addIfDir(root, PREFERRED_CP_NAMES, cpSet);
            addIfDir(root, PREFERRED_VERIFY_NAMES, verifySet);

            // Dynamically classify any other power_supply directories exposed by third-party kernels
            final File[] entries = root.listFiles();
            if (entries != null) {
                for (File dir : entries) {
                    if (dir == null || !dir.isDirectory()) {
                        continue;
                    }
                    final String scope = readRawString(new File(dir, "scope"));
                    if ("Device".equalsIgnoreCase(scope)) {
                        // Skip peripheral batteries (stylus, Bluetooth accessories, etc.)
                        continue;
                    }
                    final String type = readRawString(new File(dir, "type"));
                    if (TextUtils.isEmpty(type)) {
                        continue;
                    }
                    final String t = type.toUpperCase(Locale.US);
                    if ("BATTERY".equals(t)) {
                        batterySet.add(dir);
                    } else if ("BMS".equals(t)) {
                        bmsSet.add(dir);
                    } else if (t.startsWith("USB") || "MAINS".equals(t) || "UPS".equals(t)
                            || "WIRELESS".equals(t) || "DOCK".equals(t) || "DASH".equals(t)) {
                        usbSet.add(dir);
                    } else if ("CHARGE_PUMP".equals(t) || "PARALLEL".equals(t)) {
                        cpSet.add(dir);
                    }
                }
            }

            final File qcomBatt = new File(QCOM_BATTERY_DIR);
            if (qcomBatt.isDirectory()) {
                batterySet.add(qcomBatt);
            }

            mBatteryDirs = Collections.unmodifiableList(new ArrayList<>(batterySet));
            mBmsDirs = Collections.unmodifiableList(new ArrayList<>(bmsSet));
            mUsbDirs = Collections.unmodifiableList(new ArrayList<>(usbSet));
            mCpDirs = Collections.unmodifiableList(new ArrayList<>(cpSet));
            mVerifyDirs = Collections.unmodifiableList(new ArrayList<>(verifySet));

            // On QTI QG/FG kernels exposing a BMS power_supply, current_now is negative when
            // charging and positive when discharging. Live calibration will confirm or override.
            if (!mBmsDirs.isEmpty() && mCurrentSignMultiplier == 0) {
                mCurrentSignMultiplier = -1;
            }
            mDiscovered = true;
        }
    }

    private static void addIfDir(File root, String[] names, Set<File> target) {
        for (String name : names) {
            File f = new File(root, name);
            if (f.isDirectory()) {
                target.add(f);
            }
        }
    }

    private void calibrateCurrentUnit(long fccMax, long fccNow, long usbMax) {
        long reference = fccMax > 0 ? fccMax : (fccNow > 0 ? fccNow : usbMax);
        if (reference > 0 && reference < 25_000L) {
            mCurrentUnitMultiplier = 1000;
        } else if (reference >= 25_000L) {
            mCurrentUnitMultiplier = 1;
        }
    }

    private void calibrateCurrentSign(long rawScaledUa, int status, boolean isPowerConnected,
            boolean bypassActive, long usbCurrentMaxUa) {
        final long absUa = Math.abs(rawScaledUa);
        if (status == BatteryManager.BATTERY_STATUS_DISCHARGING
                && !isPowerConnected && absUa >= 20_000L) {
            // Unplugged discharge must always be negative after normalization.
            mCurrentSignMultiplier = rawScaledUa > 0 ? -1 : 1;
        } else if (mCurrentSignMultiplier == 0
                && status == BatteryManager.BATTERY_STATUS_CHARGING
                && isPowerConnected && !bypassActive
                && usbCurrentMaxUa >= 1_000_000L && absUa >= 300_000L) {
            // Active fast/standard charging must be positive after normalization.
            mCurrentSignMultiplier = rawScaledUa < 0 ? -1 : 1;
        }
    }

    private long scaleCurrentUa(long raw) {
        if (raw == INVALID_LONG || raw < 0) {
            return INVALID_LONG;
        }
        return raw * mCurrentUnitMultiplier;
    }

    private boolean readAnyOnline(List<File> dirs) {
        for (File dir : dirs) {
            int online = readRawInt(new File(dir, "online"));
            if (online > 0) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private Boolean readInputSuspend() {
        int val = readIntFromDirs(mBatteryDirs, "input_suspend");
        if (val != INVALID_INT) {
            return val != 0;
        }
        return null;
    }

    @NonNull
    private BypassProbeResult readBypassState() {
        // Priority 1: battery_charging_enabled / charging_enabled (1 = enabled, 0 = bypass active)
        int chgEnabled = readIntFromDirs(mBatteryDirs,
                "battery_charging_enabled", "charging_enabled");
        if (chgEnabled != INVALID_INT) {
            return new BypassProbeResult(true, chgEnabled == 0);
        }
        // Priority 2: charge_disable / charge_bypass / bypass_charging (1 = bypass active)
        int chgDisabled = readIntFromDirs(mBatteryDirs,
                "charge_disable", "bypass_charging", "charge_bypass");
        if (chgDisabled != INVALID_INT) {
            return new BypassProbeResult(true, chgDisabled != 0);
        }
        return new BypassProbeResult(false, false);
    }

    @Nullable
    private String detectPowerSourceProtocol(boolean isPowerConnected, int intentPlugged) {
        if (!isPowerConnected) {
            return null;
        }
        final String realType = readStringFromDirs(mUsbDirs, "real_type");
        final int pdActive = readIntFromDirs(mUsbDirs, "pd_active");
        final int quickChargeType = readIntFromDirs(mUsbDirs, "quick_charge_type");
        final int hvdcp3Type = readIntFromDirs(mUsbDirs, "hvdcp3_type");

        if (pdActive == 2) {
            return quickChargeType == 3 ? "USB PD PPS (Turbo)" : "USB PD (PPS)";
        }
        if (pdActive == 1 || "USB_PD".equalsIgnoreCase(realType)) {
            return quickChargeType == 3 ? "USB PD (Turbo)" : "USB PD";
        }
        if ("USB_HVDCP_3P5".equalsIgnoreCase(realType)) {
            return "Quick Charge 3.5";
        }
        if ("USB_HVDCP_3".equalsIgnoreCase(realType)) {
            if (hvdcp3Type == 2) {
                return "Quick Charge 3.0 (27W)";
            } else if (hvdcp3Type == 1) {
                return "Quick Charge 3.0 (18W)";
            }
            return "Quick Charge 3.0";
        }
        if ("USB_HVDCP".equalsIgnoreCase(realType)) {
            return "Quick Charge 2.0 (HVDCP)";
        }
        if ("USB_DCP".equalsIgnoreCase(realType)) {
            return "AC Adapter (DCP)";
        }
        if ("USB_CDP".equalsIgnoreCase(realType)) {
            return "USB (CDP)";
        }
        if ("USB".equalsIgnoreCase(realType)) {
            return "USB (SDP)";
        }
        if ("USB_C".equalsIgnoreCase(realType) || "USB_PD_DRP".equalsIgnoreCase(realType)) {
            return "USB-C";
        }
        if ("USB_FLOAT".equalsIgnoreCase(realType)) {
            return "USB (Floating)";
        }
        if ("Wireless".equalsIgnoreCase(realType)) {
            return "Wireless";
        }

        // Fallback to online usbDirs type file or BatteryManager plugged bitmask
        for (File dir : mUsbDirs) {
            if (readRawInt(new File(dir, "online")) > 0) {
                String t = readRawString(new File(dir, "type"));
                if (!TextUtils.isEmpty(t) && !"Unknown".equalsIgnoreCase(t)) {
                    return prettifyPowerSupplyType(t);
                }
            }
        }
        if ((intentPlugged & BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0) {
            return "Wireless";
        }
        if ((intentPlugged & BatteryManager.BATTERY_PLUGGED_AC) != 0) {
            return "AC Adapter";
        }
        if ((intentPlugged & BatteryManager.BATTERY_PLUGGED_USB) != 0) {
            return "USB";
        }
        if ((intentPlugged & BatteryManager.BATTERY_PLUGGED_DOCK) != 0) {
            return "Dock";
        }
        return null;
    }

    private static String prettifyPowerSupplyType(String raw) {
        switch (raw.toUpperCase(Locale.US)) {
            case "USB_PD":
                return "USB PD";
            case "USB_DCP":
            case "MAINS":
                return "AC Adapter";
            case "USB_CDP":
                return "USB (CDP)";
            case "USB":
                return "USB (SDP)";
            case "USB_HVDCP":
                return "Quick Charge 2.0";
            case "USB_HVDCP_3":
                return "Quick Charge 3.0";
            case "USB_HVDCP_3P5":
                return "Quick Charge 3.5";
            case "WIRELESS":
                return "Wireless";
            default:
                return raw.replace('_', ' ');
        }
    }

    private static int parseBatteryStatus(@Nullable String text) {
        if (TextUtils.isEmpty(text)) {
            return BatteryManager.BATTERY_STATUS_UNKNOWN;
        }
        switch (text.trim().toLowerCase(Locale.US)) {
            case "charging":
                return BatteryManager.BATTERY_STATUS_CHARGING;
            case "discharging":
                return BatteryManager.BATTERY_STATUS_DISCHARGING;
            case "not charging":
                return BatteryManager.BATTERY_STATUS_NOT_CHARGING;
            case "full":
                return BatteryManager.BATTERY_STATUS_FULL;
            default:
                return BatteryManager.BATTERY_STATUS_UNKNOWN;
        }
    }

    private static int parseBatteryHealth(@Nullable String text) {
        if (TextUtils.isEmpty(text)) {
            return BatteryManager.BATTERY_HEALTH_UNKNOWN;
        }
        switch (text.trim().toLowerCase(Locale.US)) {
            case "good":
            case "warm":
            case "cool":
                return BatteryManager.BATTERY_HEALTH_GOOD;
            case "overheat":
            case "hot":
                return BatteryManager.BATTERY_HEALTH_OVERHEAT;
            case "dead":
                return BatteryManager.BATTERY_HEALTH_DEAD;
            case "over voltage":
                return BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE;
            case "unspecified failure":
                return BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE;
            case "cold":
                return BatteryManager.BATTERY_HEALTH_COLD;
            default:
                return BatteryManager.BATTERY_HEALTH_UNKNOWN;
        }
    }

    private static long normalizeVoltageUv(long raw) {
        if (raw <= 0 || raw == INVALID_LONG) {
            return INVALID_LONG;
        }
        // Standard Linux power_supply reports microvolts (e.g. 4200000 uV).
        // Some custom kernels report millivolts (e.g. 4200 mV).
        return raw < 100_000L ? raw * 1000L : raw;
    }

    private static long normalizeCapacityUah(long raw) {
        if (raw <= 0 || raw == INVALID_LONG) {
            return INVALID_LONG;
        }
        // Standard Linux power_supply reports uAh (e.g. 5020000 uAh).
        // Values under 100,000 are unambiguously mAh (e.g. 5020 mAh).
        return raw < 100_000L ? raw * 1000L : raw;
    }

    private static int normalizeTempTenthsC(int raw) {
        if (raw == INVALID_INT) {
            return INVALID_INT;
        }
        int tenths = Math.abs(raw) > 1500 ? raw / 100 : raw;
        return isValidTempTenthsC(tenths) ? tenths : INVALID_INT;
    }

    private static boolean isValidTempTenthsC(int tenthsC) {
        return tenthsC >= -400 && tenthsC <= 1500;
    }

    private int readRawCapacityTenthsPct(int reportedLevel) {
        int raw = readIntFromDirs(mBmsDirs, "soc_decimal", "capacity_raw");
        if (raw == INVALID_INT) {
            raw = readIntFromDirs(mBatteryDirs, "soc_decimal", "capacity_raw");
        }
        if (raw <= 0 || raw == INVALID_INT) {
            return INVALID_INT;
        }
        // QPNP QG soc_decimal / sys_soc reports 0..10000 (hundredths of a percent).
        if (raw > 100 && raw <= 10_000) {
            int tenths = (int) Math.round(raw / 10.0);
            if (reportedLevel < 0 || Math.abs((tenths / 10.0) - reportedLevel) <= 15.0) {
                return Math.min(tenths, 1000);
            }
            // Some kernels report 0..1000 (tenths of a percent) directly.
            if (raw <= 1000 && Math.abs((raw / 10.0) - reportedLevel) <= 15.0) {
                return raw;
            }
        }
        return INVALID_INT;
    }

    private static long normalizeTerminationCurrentUa(long raw) {
        if (raw == INVALID_LONG || raw == 0) {
            return INVALID_LONG;
        }
        long abs = Math.abs(raw);
        // SMB5 charge_term_current can be reported in mA (e.g. 150) or uA (e.g. 150000).
        long ua = abs < 5_000L ? abs * 1000L : abs;
        return (ua > 0 && ua <= 2_000_000L) ? ua : INVALID_LONG;
    }

    private static int normalizeResistanceMohm(long raw) {
        if (raw <= 0 || raw == INVALID_LONG) {
            return INVALID_INT;
        }
        // QPNP QG esr_actual & resistance are in uOhms (e.g. 142000 uOhm = 142 mOhm),
        // while resistance_now is in mOhms (e.g. 142 mOhm).
        long mohm = raw > 2000L ? Math.round(raw / 1000.0) : raw;
        return (mohm > 0 && mohm <= 5000L) ? (int) mohm : INVALID_INT;
    }

    @Nullable
    private static String cleanHardwareLabel(@Nullable String raw) {
        if (TextUtils.isEmpty(raw)) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()
                || "unknown".equalsIgnoreCase(trimmed)
                || "default".equalsIgnoreCase(trimmed)
                || "missing".equalsIgnoreCase(trimmed)
                || "none".equalsIgnoreCase(trimmed)) {
            return null;
        }
        return trimmed;
    }

    @Nullable
    private static String readStringFromDirs(List<File> dirs, String... fileNames) {
        for (File dir : dirs) {
            for (String name : fileNames) {
                String value = readRawString(new File(dir, name));
                if (!TextUtils.isEmpty(value)) {
                    return value;
                }
            }
        }
        return null;
    }

    private static int readIntFromDirs(List<File> dirs, String... fileNames) {
        for (File dir : dirs) {
            for (String name : fileNames) {
                int value = readRawInt(new File(dir, name));
                if (value != INVALID_INT) {
                    return value;
                }
            }
        }
        return INVALID_INT;
    }

    private static long readLongFromDirs(List<File> dirs, String... fileNames) {
        for (File dir : dirs) {
            for (String name : fileNames) {
                long value = readRawLong(new File(dir, name));
                if (value != INVALID_LONG) {
                    return value;
                }
            }
        }
        return INVALID_LONG;
    }

    @Nullable
    private static String readRawString(File file) {
        if (!file.exists() || !file.canRead()) {
            return null;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line = reader.readLine();
            return line != null ? line.trim() : null;
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    private static int readRawInt(File file) {
        String s = readRawString(file);
        if (TextUtils.isEmpty(s)) {
            return INVALID_INT;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return INVALID_INT;
        }
    }

    private static long readRawLong(File file) {
        String s = readRawString(file);
        if (TextUtils.isEmpty(s)) {
            return INVALID_LONG;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return INVALID_LONG;
        }
    }

    private static final class BypassProbeResult {
        final boolean supported;
        final boolean chargingDisabled;

        BypassProbeResult(boolean supported, boolean chargingDisabled) {
            this.supported = supported;
            this.chargingDisabled = chargingDisabled;
        }
    }

    /** Immutable atomic snapshot of live hardware battery and charging telemetry. */
    public static final class BatteryTelemetrySnapshot {
        public final int status;
        @Nullable public final String rawStatusText;
        public final boolean isPowerConnected;
        public final int plugged;
        public final boolean bypassSupported;
        public final boolean bypassActive;
        public final boolean inputSuspended;

        public final int level;
        /** Raw fuel-gauge SOC in tenths of percent (e.g. 846 = 84.6%), or INVALID_INT. */
        public final int rawCapacityTenthsPct;
        public final long chargeCounterUah;

        public final long voltageUv;
        public final long voltageAvgUv;
        public final long voltageVphUv;
        public final long voltageOcvUv;
        public final long voltageMinUv;
        public final long voltageMaxUv;

        /** Signed normalized current: (+) charging into battery, (-) discharging. */
        public final long currentNowUa;
        /** Signed normalized hardware average current, or INVALID_LONG if unsupported. */
        public final long currentAvgUa;
        /** Signed live battery power in microwatts: (+) charging, (-) discharging. */
        public final long batteryPowerUw;
        /** Live system power draw from charger in microwatts (or INVALID_LONG when unplugged). */
        public final long systemPowerDrawUw;

        /** Hardware BMS estimated time to full in seconds, or INVALID_LONG. */
        public final long timeToFullSec;
        /** Hardware BMS estimated time to empty in seconds, or INVALID_LONG. */
        public final long timeToEmptySec;

        public final int temperatureTenthsC;
        public final int chargerTempTenthsC;

        public final long usbVoltageUv;
        public final long usbCurrentNowUa;
        public final long usbCurrentMaxUa;
        public final long usbPowerUw;
        public final long chargeCurrentLimitUa;
        public final long chargeCurrentMaxUa;
        @Nullable public final String chargeType;
        @Nullable public final String powerSourceLabel;

        public final int pdActive;
        public final long pdVoltageMinUv;
        public final long pdVoltageMaxUv;
        public final long pdCurrentMaxUa;

        @Nullable public final String typecMode;
        public final int typecCcOrientation;
        @Nullable public final String connectorHealth;
        public final int moistureDetected;

        public final int systemTempLevel;
        public final int systemTempLevelMax;
        @Nullable public final String dieHealth;
        @Nullable public final String skinHealth;

        public final int swJeitaEnabled;
        public final int stepChargingEnabled;
        public final int fastchargeMode;
        public final long chargeTermCurrentUa;

        public final int health;
        @Nullable public final String rawHealthText;
        public final int sohPercent;
        public final long designCapacityUah;
        public final long fullCapacityUah;
        public final int cycleCount;
        public final int resistanceMohm;
        public final int esrNominalMohm;
        public final int batteryAgeLevel;
        public final int batteryAuthentic;

        @Nullable public final String technology;
        @Nullable public final String batteryModel;

        BatteryTelemetrySnapshot(
                int status,
                @Nullable String rawStatusText,
                boolean isPowerConnected,
                int plugged,
                boolean bypassSupported,
                boolean bypassActive,
                boolean inputSuspended,
                int level,
                int rawCapacityTenthsPct,
                long chargeCounterUah,
                long voltageUv,
                long voltageAvgUv,
                long voltageVphUv,
                long voltageOcvUv,
                long voltageMinUv,
                long voltageMaxUv,
                long currentNowUa,
                long currentAvgUa,
                long batteryPowerUw,
                long systemPowerDrawUw,
                long timeToFullSec,
                long timeToEmptySec,
                int temperatureTenthsC,
                int chargerTempTenthsC,
                long usbVoltageUv,
                long usbCurrentNowUa,
                long usbCurrentMaxUa,
                long usbPowerUw,
                long chargeCurrentLimitUa,
                long chargeCurrentMaxUa,
                @Nullable String chargeType,
                @Nullable String powerSourceLabel,
                int pdActive,
                long pdVoltageMinUv,
                long pdVoltageMaxUv,
                long pdCurrentMaxUa,
                @Nullable String typecMode,
                int typecCcOrientation,
                @Nullable String connectorHealth,
                int moistureDetected,
                int systemTempLevel,
                int systemTempLevelMax,
                @Nullable String dieHealth,
                @Nullable String skinHealth,
                int swJeitaEnabled,
                int stepChargingEnabled,
                int fastchargeMode,
                long chargeTermCurrentUa,
                int health,
                @Nullable String rawHealthText,
                int sohPercent,
                long designCapacityUah,
                long fullCapacityUah,
                int cycleCount,
                int resistanceMohm,
                int esrNominalMohm,
                int batteryAgeLevel,
                int batteryAuthentic,
                @Nullable String technology,
                @Nullable String batteryModel) {
            this.status = status;
            this.rawStatusText = rawStatusText;
            this.isPowerConnected = isPowerConnected;
            this.plugged = plugged;
            this.bypassSupported = bypassSupported;
            this.bypassActive = bypassActive;
            this.inputSuspended = inputSuspended;
            this.level = level;
            this.rawCapacityTenthsPct = rawCapacityTenthsPct;
            this.chargeCounterUah = chargeCounterUah;
            this.voltageUv = voltageUv;
            this.voltageAvgUv = voltageAvgUv;
            this.voltageVphUv = voltageVphUv;
            this.voltageOcvUv = voltageOcvUv;
            this.voltageMinUv = voltageMinUv;
            this.voltageMaxUv = voltageMaxUv;
            this.currentNowUa = currentNowUa;
            this.currentAvgUa = currentAvgUa;
            this.batteryPowerUw = batteryPowerUw;
            this.systemPowerDrawUw = systemPowerDrawUw;
            this.timeToFullSec = timeToFullSec;
            this.timeToEmptySec = timeToEmptySec;
            this.temperatureTenthsC = temperatureTenthsC;
            this.chargerTempTenthsC = chargerTempTenthsC;
            this.usbVoltageUv = usbVoltageUv;
            this.usbCurrentNowUa = usbCurrentNowUa;
            this.usbCurrentMaxUa = usbCurrentMaxUa;
            this.usbPowerUw = usbPowerUw;
            this.chargeCurrentLimitUa = chargeCurrentLimitUa;
            this.chargeCurrentMaxUa = chargeCurrentMaxUa;
            this.chargeType = chargeType;
            this.powerSourceLabel = powerSourceLabel;
            this.pdActive = pdActive;
            this.pdVoltageMinUv = pdVoltageMinUv;
            this.pdVoltageMaxUv = pdVoltageMaxUv;
            this.pdCurrentMaxUa = pdCurrentMaxUa;
            this.typecMode = typecMode;
            this.typecCcOrientation = typecCcOrientation;
            this.connectorHealth = connectorHealth;
            this.moistureDetected = moistureDetected;
            this.systemTempLevel = systemTempLevel;
            this.systemTempLevelMax = systemTempLevelMax;
            this.dieHealth = dieHealth;
            this.skinHealth = skinHealth;
            this.swJeitaEnabled = swJeitaEnabled;
            this.stepChargingEnabled = stepChargingEnabled;
            this.fastchargeMode = fastchargeMode;
            this.chargeTermCurrentUa = chargeTermCurrentUa;
            this.health = health;
            this.rawHealthText = rawHealthText;
            this.sohPercent = sohPercent;
            this.designCapacityUah = designCapacityUah;
            this.fullCapacityUah = fullCapacityUah;
            this.cycleCount = cycleCount;
            this.resistanceMohm = resistanceMohm;
            this.esrNominalMohm = esrNominalMohm;
            this.batteryAgeLevel = batteryAgeLevel;
            this.batteryAuthentic = batteryAuthentic;
            this.technology = technology;
            this.batteryModel = batteryModel;
        }
    }
}
