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
import android.os.BatteryManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.deviceinfo.batteryinfo.BatteryHardwareReader.BatteryTelemetrySnapshot;

/** Displays live charging, discharging, full, or hardware bypass charging status. */
public class BatteryStatusPreferenceController extends BaseBatteryTelemetryController {

    public BatteryStatusPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (snapshot.bypassActive) {
            return mContext.getString(R.string.battery_info_status_bypass);
        }
        switch (snapshot.status) {
            case BatteryManager.BATTERY_STATUS_CHARGING:
                return mContext.getString(R.string.battery_info_status_charging_live);
            case BatteryManager.BATTERY_STATUS_DISCHARGING:
                return mContext.getString(R.string.battery_info_status_discharging_live);
            case BatteryManager.BATTERY_STATUS_FULL:
                return mContext.getString(R.string.battery_info_status_full_live);
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING:
                return mContext.getString(R.string.battery_info_status_not_charging_live);
            default:
                return mContext.getString(R.string.battery_health_unknown);
        }
    }
}
