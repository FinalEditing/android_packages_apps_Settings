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

import static com.android.settings.accessibility.ShadowFlashNotificationsUtils.setFlashNotificationsState;
import static com.android.settings.core.BasePreferenceController.AVAILABLE;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;
import android.util.FeatureFlagUtils;

import androidx.lifecycle.LifecycleOwner;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.MockitoJUnit;
import org.mockito.junit.MockitoRule;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(shadows = ShadowFlashNotificationsUtils.class)
public class FlashNotificationCustomizationPreferenceControllerTest {

    private static final String PREF_KEY = "flash_notification_customization_preference";

    @Rule
    public MockitoRule mMockitoRule = MockitoJUnit.rule();
    @Spy
    private final Context mContext = ApplicationProvider.getApplicationContext();
    @Spy
    private ContentResolver mContentResolver = mContext.getContentResolver();
    @Mock
    private PreferenceScreen mPreferenceScreen;

    private Preference mPreference;
    private FlashNotificationCustomizationPreferenceController mController;

    @Before
    public void setUp() {
        when(mContext.getContentResolver()).thenReturn(mContentResolver);
        FeatureFlagUtils.setEnabled(
                mContext, FeatureFlagUtils.SETTINGS_FLASH_NOTIFICATIONS, true);

        mPreference = new Preference(mContext);
        mPreference.setKey(PREF_KEY);
        when(mPreferenceScreen.findPreference(PREF_KEY)).thenReturn(mPreference);

        mController = new FlashNotificationCustomizationPreferenceController(mContext, PREF_KEY);
        mController.displayPreference(mPreferenceScreen);
    }

    @After
    public void tearDown() {
        ShadowFlashNotificationsUtils.reset();
    }

    @Test
    public void getAvailabilityStatus_featureEnabled_returnsAvailable() {
        assertThat(mController.getAvailabilityStatus()).isEqualTo(AVAILABLE);
    }

    @Test
    public void updateState_flashNotificationsOff_hidden() {
        setFlashNotificationsState(FlashNotificationsUtil.State.OFF);

        mController.updateState(mPreference);

        assertThat(mPreference.isVisible()).isFalse();
    }

    @Test
    public void updateState_cameraFlashOn_visibleWithSummary() {
        setFlashNotificationsState(FlashNotificationsUtil.State.CAMERA);

        mController.updateState(mPreference);

        assertThat(mPreference.isVisible()).isTrue();
        assertThat(mPreference.getSummary().toString()).isNotEmpty();
    }

    @Test
    public void updateState_screenFlashOn_visible() {
        setFlashNotificationsState(FlashNotificationsUtil.State.SCREEN);

        mController.updateState(mPreference);

        assertThat(mPreference.isVisible()).isTrue();
    }

    @Test
    public void updateState_cameraAndScreenFlashOn_visible() {
        setFlashNotificationsState(FlashNotificationsUtil.State.CAMERA_SCREEN);

        mController.updateState(mPreference);

        assertThat(mPreference.isVisible()).isTrue();
    }

    @Test
    public void lifecycle_registersAndUnregistersObservers() {
        final LifecycleOwner owner = mock(LifecycleOwner.class);
        mController.onStart(owner);

        verify(mContentResolver).registerContentObserver(
                eq(Settings.System.getUriFor(Settings.System.CAMERA_FLASH_NOTIFICATION)),
                anyBoolean(), eq(mController.mContentObserver));
        verify(mContentResolver).registerContentObserver(
                eq(Settings.System.getUriFor(Settings.System.SCREEN_FLASH_NOTIFICATION)),
                anyBoolean(), eq(mController.mContentObserver));

        mController.onStop(owner);
        verify(mContentResolver).unregisterContentObserver(eq(mController.mContentObserver));
    }
}
