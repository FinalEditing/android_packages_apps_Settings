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

/** Displays live battery percentage and remaining hardware charge counter in mAh. */
public class BatteryLevelPreferenceController extends BaseBatteryTelemetryController {

    public BatteryLevelPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.level < 0) {
            return null;
        }
        if (snapshot.chargeCounterUah > 0) {
            final int remainingMah = (int) Math.round(snapshot.chargeCounterUah / 1_000.0);
            return mContext.getString(
                    R.string.battery_info_level_with_charge_summary, snapshot.level, remainingMah);
        }
        return mContext.getString(R.string.battery_info_level_only_summary, snapshot.level);
    }

    @Override
    protected CharSequence getUnavailableText() {
        return mContext.getText(R.string.battery_cycle_count_not_available);
    }
}
