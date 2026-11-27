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
import android.os.BatteryManager;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

import java.util.Locale;

/**
 * Displays real hardware battery health status combined with real State of Health (SoH)
 * percentage when reported by the fuel gauge or learned-vs-design capacity.
 */
public class BatteryHealthPreferenceController extends BaseBatteryTelemetryController {

    private static final int REPLACEMENT_THRESHOLD_PERCENT = 75;

    public BatteryHealthPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        final String statusLabel = resolveHealthLabel(snapshot);
        if (snapshot.sohPercent > 0) {
            return mContext.getString(
                    R.string.battery_health_with_soh_summary, statusLabel, snapshot.sohPercent);
        }
        return statusLabel;
    }

    @NonNull
    private String resolveHealthLabel(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (!TextUtils.isEmpty(snapshot.rawHealthText)) {
            final String lower = snapshot.rawHealthText.trim().toLowerCase(Locale.US);
            if ("warm".equals(lower)) {
                return mContext.getString(R.string.battery_health_warm);
            } else if ("cool".equals(lower)) {
                return mContext.getString(R.string.battery_health_cool);
            }
        }

        switch (snapshot.health) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                if (snapshot.sohPercent > 0 && snapshot.sohPercent < REPLACEMENT_THRESHOLD_PERCENT) {
                    return mContext.getString(R.string.battery_health_needs_replacement);
                }
                return mContext.getString(R.string.battery_health_good);
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                return mContext.getString(R.string.battery_health_overheat);
            case BatteryManager.BATTERY_HEALTH_DEAD:
                return mContext.getString(R.string.battery_health_dead);
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                return mContext.getString(R.string.battery_health_over_voltage);
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE:
                return mContext.getString(R.string.battery_health_unspecified_failure);
            case BatteryManager.BATTERY_HEALTH_COLD:
                return mContext.getString(R.string.battery_health_cold);
            default:
                if (snapshot.sohPercent > 0) {
                    return mContext.getString(snapshot.sohPercent < REPLACEMENT_THRESHOLD_PERCENT
                            ? R.string.battery_health_needs_replacement
                            : R.string.battery_health_normal);
                }
                return mContext.getString(R.string.battery_health_unknown);
        }
    }
}
