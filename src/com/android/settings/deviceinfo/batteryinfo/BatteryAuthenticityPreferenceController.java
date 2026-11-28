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
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

import java.util.ArrayList;
import java.util.List;

/** Displays hardware battery authentication status (e.g. DS28E16) and BMS battery age level. */
public class BatteryAuthenticityPreferenceController extends BaseBatteryTelemetryController {

    public BatteryAuthenticityPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.batteryAuthentic != BatteryHardwareReader.INVALID_INT
                || snapshot.batteryAgeLevel >= 0;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        final List<String> parts = new ArrayList<>();
        if (snapshot.batteryAuthentic != BatteryHardwareReader.INVALID_INT) {
            parts.add(mContext.getString(snapshot.batteryAuthentic > 0
                    ? R.string.battery_info_authentic_verified
                    : R.string.battery_info_authentic_unverified));
        }
        if (snapshot.batteryAgeLevel >= 0) {
            parts.add(mContext.getString(
                    R.string.battery_info_age_level_part, snapshot.batteryAgeLevel));
        }
        return parts.isEmpty() ? null : TextUtils.join(" • ", parts);
    }
}
