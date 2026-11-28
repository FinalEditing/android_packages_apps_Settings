/*
 * Copyright (C) 2024 Paranoid Android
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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

import java.util.Locale;

/**
 * Displays live battery terminal voltage with millivolt precision (3 decimal volts).
 */
public class BatteryVoltagePreferenceController extends BaseBatteryTelemetryController {

    private static final long UNDER_VOLTAGE_THRESHOLD_UV = 3_300_000L;
    private static final long OVER_VOLTAGE_THRESHOLD_UV = 4_550_000L;

    public BatteryVoltagePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.voltageUv <= 0) {
            return null;
        }
        final double volts = snapshot.voltageUv / 1_000_000.0;
        final String formattedVoltage = String.format(Locale.getDefault(), "%.3f V", volts);
        final int statusRes;
        if (snapshot.voltageUv < UNDER_VOLTAGE_THRESHOLD_UV) {
            statusRes = R.string.battery_voltage_under;
        } else if (snapshot.voltageUv > OVER_VOLTAGE_THRESHOLD_UV) {
            statusRes = R.string.battery_voltage_over;
        } else {
            statusRes = R.string.battery_voltage_normal;
        }
        if (snapshot.voltageAvgUv > 0) {
            final String formattedAvg = String.format(
                    Locale.getDefault(), "%.3f V", snapshot.voltageAvgUv / 1_000_000.0);
            return mContext.getString(R.string.battery_voltage_with_avg_summary,
                    mContext.getString(statusRes), formattedVoltage, formattedAvg);
        }
        return mContext.getString(R.string.battery_voltage_summary,
                mContext.getString(statusRes), formattedVoltage);
    }

    @Override
    protected CharSequence getUnavailableText() {
        return mContext.getText(R.string.battery_voltage_not_available);
    }
}
