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

import java.util.Locale;

/** Displays hardware battery operating voltage range (min cutoff – max float voltage). */
public class BatteryVoltageRangePreferenceController extends BaseBatteryTelemetryController {

    public BatteryVoltageRangePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.voltageMinUv > 0 && snapshot.voltageMaxUv > 0;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.voltageMinUv <= 0 || snapshot.voltageMaxUv <= 0) {
            return null;
        }
        return String.format(Locale.getDefault(), "%.2f V – %.2f V",
                snapshot.voltageMinUv / 1_000_000.0,
                snapshot.voltageMaxUv / 1_000_000.0);
    }
}
