/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.settings.accessibility;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceScreen;

import com.android.settings.core.BasePreferenceController;
import com.android.settingslib.widget.ButtonPreference;

/** Action controller for previewing incoming call & alarm flash cadence (~3 seconds). */
public class FlashNotificationPreviewCallAlarmController extends BasePreferenceController {

    public FlashNotificationPreviewCallAlarmController(
            @NonNull Context context, @NonNull String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public void displayPreference(@NonNull PreferenceScreen screen) {
        super.displayPreference(screen);
        final ButtonPreference button = screen.findPreference(getPreferenceKey());
        if (button != null) {
            button.setOnClickListener(v -> FlashNotificationCustomizationHelper.triggerPreview(
                    mContext, FlashNotificationsUtil.TYPE_SEQUENCE_PREVIEW));
        }
    }
}
