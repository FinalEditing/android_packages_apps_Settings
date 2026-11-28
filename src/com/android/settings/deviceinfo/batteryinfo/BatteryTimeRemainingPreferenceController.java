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

/** Displays live hardware fuel-gauge time-to-full or time-to-empty estimate. */
public class BatteryTimeRemainingPreferenceController extends BaseBatteryTelemetryController {

    public BatteryTimeRemainingPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return !snapshot.bypassActive
                && (snapshot.timeToFullSec > 0 || snapshot.timeToEmptySec > 0);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.bypassActive) {
            return null;
        }
        if (snapshot.timeToFullSec > 0) {
            return mContext.getString(
                    R.string.battery_info_eta_full_summary, formatDuration(snapshot.timeToFullSec));
        }
        if (snapshot.timeToEmptySec > 0) {
            return mContext.getString(
                    R.string.battery_info_eta_empty_summary,
                    formatDuration(snapshot.timeToEmptySec));
        }
        return null;
    }

    private String formatDuration(long totalSeconds) {
        final long totalMinutes = Math.max(1L, Math.round(totalSeconds / 60.0));
        final long days = totalMinutes / (24L * 60L);
        final long hours = (totalMinutes % (24L * 60L)) / 60L;
        final long minutes = totalMinutes % 60L;
        if (days > 0) {
            return mContext.getString(R.string.battery_info_duration_days_hours, days, hours);
        }
        if (hours > 0) {
            return mContext.getString(R.string.battery_info_duration_hours_minutes, hours, minutes);
        }
        return mContext.getString(R.string.battery_info_duration_minutes, minutes);
    }
}
