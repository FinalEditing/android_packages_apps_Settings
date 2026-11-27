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

import java.util.Locale;

/** Displays hardware charging stage (Fast, Taper, Trickle, Bypass) when plugged in. */
public class BatteryChargeTypePreferenceController extends BaseBatteryTelemetryController {

    public BatteryChargeTypePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.isPowerConnected
                && (snapshot.bypassActive || !TextUtils.isEmpty(snapshot.chargeType));
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.bypassActive) {
            return mContext.getString(R.string.battery_info_charge_type_bypass);
        }
        if (TextUtils.isEmpty(snapshot.chargeType)) {
            return null;
        }
        switch (snapshot.chargeType.trim().toLowerCase(Locale.US)) {
            case "fast":
                return mContext.getString(R.string.battery_info_charge_type_fast);
            case "taper":
                return mContext.getString(R.string.battery_info_charge_type_taper);
            case "trickle":
                return mContext.getString(R.string.battery_info_charge_type_trickle);
            case "n/a":
            case "none":
                return mContext.getString(R.string.battery_info_charge_type_none);
            default:
                return snapshot.chargeType;
        }
    }
}
