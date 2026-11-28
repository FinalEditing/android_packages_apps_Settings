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

import android.app.settings.SettingsEnums;
import android.content.Context;

import com.android.settings.R;
import com.android.settings.dashboard.DashboardFragment;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;

/**
 * Fragment for customizing Flash Notification pulse count, speed, frequency, on/off durations,
 * flashlight strength, and call/alarm cadence across all devices.
 */
@SearchIndexable(forTarget = SearchIndexable.ALL & ~SearchIndexable.ARC)
public class FlashNotificationCustomizationFragment extends DashboardFragment {

    private static final String LOG_TAG = "FlashNotifCustomFrag";

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.flash_notification_customization_settings;
    }

    @Override
    protected String getLogTag() {
        return LOG_TAG;
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.FLASH_NOTIFICATION_SETTINGS;
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        final FlashNotificationSpeedController speedController =
                use(FlashNotificationSpeedController.class);
        if (speedController != null) {
            speedController.setHostFragment(this);
        }
        final FlashNotificationCustomValuesController customValuesController =
                use(FlashNotificationCustomValuesController.class);
        if (customValuesController != null) {
            customValuesController.setHostFragment(this);
        }
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.flash_notification_customization_settings) {
                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    return FlashNotificationCustomizationHelper.isCustomizationAvailable(context);
                }
            };
}
