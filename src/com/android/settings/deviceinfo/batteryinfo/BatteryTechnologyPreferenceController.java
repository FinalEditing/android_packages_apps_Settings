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
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

/** Displays real hardware battery chemistry / technology. */
public class BatteryTechnologyPreferenceController extends BaseBatteryTelemetryController {

    public BatteryTechnologyPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        return !TextUtils.isEmpty(snapshot.technology) ? snapshot.technology : null;
    }

    @Override
    protected CharSequence getUnavailableText() {
        return mContext.getText(R.string.battery_technology_not_available);
    }
}
