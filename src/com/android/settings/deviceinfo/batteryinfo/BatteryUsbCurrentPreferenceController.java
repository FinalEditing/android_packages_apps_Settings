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

/** Displays live USBIN input current (and settled/max limit when available). */
public class BatteryUsbCurrentPreferenceController extends BaseBatteryTelemetryController {

    public BatteryUsbCurrentPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    protected boolean shouldShow(@NonNull BatteryTelemetrySnapshot snapshot) {
        return snapshot.isPowerConnected
                && (snapshot.usbCurrentNowUa >= 0 || snapshot.usbCurrentMaxUa > 0);
    }

    @Override
    @Nullable
    protected CharSequence formatSummary(@NonNull BatteryTelemetrySnapshot snapshot) {
        if (!snapshot.isPowerConnected) {
            return null;
        }
        final boolean hasNow = snapshot.usbCurrentNowUa >= 0;
        final boolean hasMax = snapshot.usbCurrentMaxUa > 0;
        if (hasNow && hasMax) {
            final long nowMa = Math.round(snapshot.usbCurrentNowUa / 1000.0);
            final long maxMa = Math.round(snapshot.usbCurrentMaxUa / 1000.0);
            return mContext.getString(
                    R.string.battery_info_usb_current_with_max_summary, nowMa, maxMa);
        } else if (hasNow) {
            final long nowMa = Math.round(snapshot.usbCurrentNowUa / 1000.0);
            return String.format(Locale.getDefault(), "%,d mA", nowMa);
        } else if (hasMax) {
            final long maxMa = Math.round(snapshot.usbCurrentMaxUa / 1000.0);
            return mContext.getString(R.string.battery_info_usb_current_max_only_summary, maxMa);
        }
        return null;
    }
}
