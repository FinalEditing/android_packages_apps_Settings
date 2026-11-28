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

package com.android.settings.accessibility.flashnotifications.ui

import android.content.Context
import android.provider.Settings
import androidx.preference.Preference
import com.android.settings.R
import com.android.settings.accessibility.FlashNotificationCustomizationFragment
import com.android.settings.accessibility.FlashNotificationCustomizationHelper
import com.android.settingslib.datastore.HandlerExecutor
import com.android.settingslib.datastore.KeyValueStore
import com.android.settingslib.datastore.KeyedObserver
import com.android.settingslib.datastore.SettingsSystemStore
import com.android.settingslib.metadata.PreferenceAvailabilityProvider
import com.android.settingslib.metadata.PreferenceLifecycleContext
import com.android.settingslib.metadata.PreferenceLifecycleProvider
import com.android.settingslib.metadata.PreferenceMetadata
import com.android.settingslib.metadata.PreferenceSummaryProvider
import com.android.settingslib.metadata.UI_ONLY_PREFERENCE
import com.android.settingslib.metadata.preferencesapi.preconditions.PreconditionStability
import com.android.settingslib.preference.PreferenceBinding

/**
 * Catalyst preference shown inside [FlashNotificationsScreen] whenever Flash notifications
 * is enabled, opening [FlashNotificationCustomizationFragment].
 */
class FlashNotificationCustomizationPreference :
    PreferenceMetadata,
    PreferenceBinding,
    PreferenceLifecycleProvider,
    PreferenceAvailabilityProvider,
    PreferenceSummaryProvider,
    KeyedObserver<String?> {

    private lateinit var lifecycleContext: PreferenceLifecycleContext
    private lateinit var dataStore: KeyValueStore

    override val key: String
        get() = KEY

    override val purpose: Int
        get() = R.string.flash_notification_customization_purpose

    override val title: Int
        get() = R.string.flash_notification_customization_title

    override val indexable: Boolean
        get() = false

    override fun tags(context: Context) = arrayOf(UI_ONLY_PREFERENCE)

    override fun onCreate(context: PreferenceLifecycleContext) {
        super.onCreate(context)
        lifecycleContext = context
        dataStore = SettingsSystemStore.get(context)
    }

    override fun onStart(context: PreferenceLifecycleContext) {
        super.onStart(context)
        for (observedKey in OBSERVED_KEYS) {
            dataStore.addObserver(observedKey, this, HandlerExecutor.main)
        }
    }

    override fun onStop(context: PreferenceLifecycleContext) {
        super.onStop(context)
        for (observedKey in OBSERVED_KEYS) {
            dataStore.removeObserver(observedKey, this)
        }
    }

    override val availabilityDescription = UI_ONLY_PREFERENCE

    override fun getAvailabilityStability() = PreconditionStability.STABLE_UNTIL_APK_UPDATE

    override fun isAvailable(context: Context): Boolean =
        FlashNotificationCustomizationHelper.isCustomizationAvailable(context)

    override fun getSummary(context: Context): CharSequence =
        FlashNotificationCustomizationHelper.buildEntrySummary(context)

    override fun bind(preference: Preference, metadata: PreferenceMetadata) {
        super.bind(preference, metadata)
        preference.fragment = FlashNotificationCustomizationFragment::class.java.name
    }

    override fun onKeyChanged(key: String?, reason: Int) {
        lifecycleContext.notifyPreferenceChange(KEY)
    }

    companion object {
        const val KEY = "flash_notification_customization_preference"

        private val OBSERVED_KEYS = arrayOf(
            Settings.System.CAMERA_FLASH_NOTIFICATION,
            Settings.System.SCREEN_FLASH_NOTIFICATION,
            Settings.System.FLASH_NOTIFICATION_PULSE_COUNT,
            Settings.System.FLASH_NOTIFICATION_SPEED_PRESET,
            Settings.System.FLASH_NOTIFICATION_ON_DURATION_MS,
            Settings.System.FLASH_NOTIFICATION_OFF_DURATION_MS,
            Settings.System.FLASH_NOTIFICATION_TORCH_STRENGTH,
            Settings.System.FLASH_NOTIFICATION_CALL_ALARM_SPEED,
        )
    }
}
