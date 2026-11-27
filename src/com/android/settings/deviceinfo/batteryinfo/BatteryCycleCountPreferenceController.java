/*
 * Copyright (C) 2023 The Android Open Source Project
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
 * Displays real hardware battery cycle count (including valid 0 cycles on fresh cells).
 */
public class BatteryCycleCountPreferenceController extends BaseBatteryTelemetryController {

    public BatteryCycleCountPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return mContext.getResources().getBoolean(R.bool.config_show_battery_cycle_count)
                ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.cycleCount >= 0 ? Integer.toString(snapshot.cycleCount) : null;
    }

    @Override
    protected CharSequence getUnavailableText() {
        return mContext.getText(R.string.battery_cycle_count_not_available);
    }
}
