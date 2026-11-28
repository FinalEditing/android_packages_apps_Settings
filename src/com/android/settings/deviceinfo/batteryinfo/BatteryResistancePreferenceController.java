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

/** Displays live battery internal resistance (ESR) and nominal ESR in milliohms. */
public class BatteryResistancePreferenceController extends BaseBatteryTelemetryController {

    public BatteryResistancePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.resistanceMohm > 0;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.resistanceMohm <= 0) {
            return null;
        }
        if (snapshot.esrNominalMohm > 0) {
            return mContext.getString(R.string.battery_info_resistance_with_nominal_summary,
                    snapshot.resistanceMohm, snapshot.esrNominalMohm);
        }
        return String.format(Locale.getDefault(), "%d mΩ", snapshot.resistanceMohm);
    }
}
