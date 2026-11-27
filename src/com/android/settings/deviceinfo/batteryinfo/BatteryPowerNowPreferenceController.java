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
 * Displays live signed battery power in watts, calculated atomically from live hardware
 * voltage and current (P = V * I) for both charging and discharging.
 */
public class BatteryPowerNowPreferenceController extends BaseBatteryTelemetryController {

    public BatteryPowerNowPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.batteryPowerUw != BatteryHardwareReader.INVALID_LONG;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.batteryPowerUw == BatteryHardwareReader.INVALID_LONG) {
            return null;
        }
        final double watts = snapshot.batteryPowerUw / 1_000_000.0;
        final String signedWatts;
        if (watts > 0.005) {
            signedWatts = String.format(Locale.getDefault(), "+%.2f W", watts);
        } else if (watts < -0.005) {
            signedWatts = String.format(Locale.getDefault(), "-%.2f W", Math.abs(watts));
        } else {
            signedWatts = String.format(Locale.getDefault(), "%.2f W", 0.0);
        }

        if (snapshot.bypassActive) {
            return mContext.getString(R.string.battery_info_flow_summary,
                    signedWatts, mContext.getString(R.string.battery_info_flow_bypass));
        }
        if (watts > 0.005) {
            return mContext.getString(R.string.battery_info_flow_summary,
                    signedWatts, mContext.getString(R.string.battery_info_flow_charging));
        }
        if (watts < -0.005) {
            return mContext.getString(R.string.battery_info_flow_summary,
                    signedWatts, mContext.getString(R.string.battery_info_flow_discharging));
        }
        return signedWatts;
    }

    @Override
    protected CharSequence getUnavailableText() {
        return mContext.getText(R.string.battery_cycle_count_not_available);
    }
}
