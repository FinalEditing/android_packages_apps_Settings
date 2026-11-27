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

/**
 * Displays real hardware learned full charge capacity (mAh) and percentage of design capacity.
 */
public class BatteryMaximumCapacityPreferenceController extends BaseBatteryTelemetryController {

    public BatteryMaximumCapacityPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        boolean isFeatureEnabled = mContext.getResources().getBoolean(
                R.bool.config_show_battery_maximum_capacity);
        return isFeatureEnabled ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.fullCapacityUah <= 0) {
            return null;
        }
        final int fullMah = (int) Math.round(snapshot.fullCapacityUah / 1_000.0);
        if (snapshot.designCapacityUah > 0) {
            final int designMah = (int) Math.round(snapshot.designCapacityUah / 1_000.0);
            if (designMah > 0) {
                final int percentage = (int) Math.round((fullMah * 100.0) / designMah);
                return mContext.getString(
                        R.string.battery_maximum_capacity_summary, fullMah, percentage);
            }
        }
        return mContext.getString(R.string.battery_design_capacity_summary, fullMah);
    }

    @Override
    protected CharSequence getUnavailableText() {
        return mContext.getString(R.string.battery_maximum_capacity_not_available);
    }
}
