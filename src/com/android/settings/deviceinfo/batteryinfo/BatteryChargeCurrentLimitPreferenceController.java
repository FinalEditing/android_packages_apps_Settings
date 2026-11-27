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

/** Displays effective and hardware maximum fast charge current limit (FCC). */
public class BatteryChargeCurrentLimitPreferenceController extends BaseBatteryTelemetryController {

    public BatteryChargeCurrentLimitPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.isPowerConnected
                && (snapshot.chargeCurrentLimitUa > 0 || snapshot.chargeCurrentMaxUa > 0);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (!snapshot.isPowerConnected) {
            return null;
        }
        final boolean hasEffective = snapshot.chargeCurrentLimitUa > 0;
        final boolean hasMax = snapshot.chargeCurrentMaxUa > 0;
        if (hasEffective && hasMax) {
            final long effMa = Math.round(snapshot.chargeCurrentLimitUa / 1000.0);
            final long maxMa = Math.round(snapshot.chargeCurrentMaxUa / 1000.0);
            return mContext.getString(
                    R.string.battery_info_charge_limit_effective_max_summary, effMa, maxMa);
        } else if (hasEffective) {
            return String.format(Locale.getDefault(), "%,d mA",
                    Math.round(snapshot.chargeCurrentLimitUa / 1000.0));
        } else if (hasMax) {
            return String.format(Locale.getDefault(), "%,d mA",
                    Math.round(snapshot.chargeCurrentMaxUa / 1000.0));
        }
        return null;
    }
}
