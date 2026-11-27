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

import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

/**
 * Displays real hardware average battery current (current_avg) when exposed by the kernel.
 * Automatically hidden when the fuel gauge driver does not expose a hardware average.
 */
public class BatteryCurrentAvgPreferenceController extends BaseBatteryTelemetryController {

    public BatteryCurrentAvgPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.currentAvgUa != BatteryHardwareReader.INVALID_LONG;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.currentAvgUa == BatteryHardwareReader.INVALID_LONG) {
            return null;
        }
        final long ma = Math.round(snapshot.currentAvgUa / 1000.0);
        return BatteryCurrentNowPreferenceController.formatSignedMa(ma);
    }
}
