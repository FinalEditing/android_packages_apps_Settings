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

/** Displays live PMIC system power rail voltage (VPH_PWR). */
public class BatteryVphVoltagePreferenceController extends BaseBatteryTelemetryController {

    public BatteryVphVoltagePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.voltageVphUv > 0;
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.voltageVphUv <= 0) {
            return null;
        }
        final String voltage = String.format(
                Locale.getDefault(), "%.3f V", snapshot.voltageVphUv / 1_000_000.0);
        if (snapshot.bypassActive) {
            return mContext.getString(R.string.battery_info_vph_bypass_summary, voltage);
        }
        return voltage;
    }
}
