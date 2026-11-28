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

/** Displays active charger thermal throttling level along with PMIC die and skin health. */
public class BatteryThermalStatePreferenceController extends BaseBatteryTelemetryController {

    public BatteryThermalStatePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.systemTempLevel >= 0
                || !TextUtils.isEmpty(snapshot.dieHealth)
                || !TextUtils.isEmpty(snapshot.skinHealth);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        final List<String> parts = new ArrayList<>();
        if (snapshot.systemTempLevel >= 0) {
            if (snapshot.systemTempLevelMax > 0) {
                parts.add(mContext.getString(
                        snapshot.systemTempLevel == 0
                                ? R.string.battery_info_thermal_level_none
                                : R.string.battery_info_thermal_level_throttled,
                        snapshot.systemTempLevel, snapshot.systemTempLevelMax));
            } else {
                parts.add(mContext.getString(
                        R.string.battery_info_thermal_level_simple, snapshot.systemTempLevel));
            }
        }
        if (!TextUtils.isEmpty(snapshot.dieHealth)) {
            parts.add(mContext.getString(R.string.battery_info_die_health_part, snapshot.dieHealth));
        }
        if (!TextUtils.isEmpty(snapshot.skinHealth)) {
            parts.add(mContext.getString(
                    R.string.battery_info_skin_health_part, snapshot.skinHealth));
        }
        return parts.isEmpty() ? null : TextUtils.join(" • ", parts);
    }
}
