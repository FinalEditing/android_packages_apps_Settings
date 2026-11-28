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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

import java.util.Locale;

/**
 * Displays live direct system power draw when powered by the charger (total direct load during
 * bypass charging, or system + conversion power delta while charging).
 */
public class BatterySystemLoadPreferenceController extends BaseBatteryTelemetryController {

    public BatterySystemLoadPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.isPowerConnected && snapshot.systemPowerDrawUw > 0;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (!snapshot.isPowerConnected || snapshot.systemPowerDrawUw <= 0) {
            return null;
        }
        final String watts = String.format(
                Locale.getDefault(), "%.2f W", snapshot.systemPowerDrawUw / 1_000_000.0);
        if (snapshot.bypassActive) {
            return mContext.getString(R.string.battery_info_system_load_bypass_summary, watts);
        }
        return mContext.getString(R.string.battery_info_system_load_charging_summary, watts);
    }
}
