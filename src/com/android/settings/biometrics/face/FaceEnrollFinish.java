/*
 * Copyright (C) 2018 The Android Open Source Project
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
 * limitations under the License
 */

package com.android.settings.biometrics.face;

import android.app.settings.SettingsEnums;
import android.content.ComponentName;
import android.content.Intent;
import android.hardware.face.FaceManager;
import android.hardware.face.FaceSensorPropertiesInternal;
import android.os.Bundle;
import android.os.UserHandle;
import android.text.TextUtils;
import android.view.View;

import com.android.settings.R;
import com.android.settings.Utils;
import com.android.settings.biometrics.BiometricEnrollBase;
import com.android.settings.biometrics.BiometricUtils;
import com.android.settings.password.ChooseLockSettingsHelper;

import com.google.android.setupcompat.template.FooterBarMixin;
import com.google.android.setupcompat.template.FooterButton;
import com.google.android.setupcompat.util.WizardManagerHelper;

import java.util.List;

/**
 * Activity which concludes face enrollment.
 */
public class FaceEnrollFinish extends BiometricEnrollBase {

    private boolean mIsAddAnotherOrFinish;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.face_enroll_finish);
        setHeaderText(R.string.security_settings_face_enroll_finish_title);

        mFooterBarMixin = getLayout().getMixin(FooterBarMixin.class);
        mFooterBarMixin.setSecondaryButton(
                new FooterButton.Builder(this)
                        .setText(R.string.face_enroll_button_add)
                        .setButtonType(FooterButton.ButtonType.SKIP)
                        .setTheme(com.google.android.setupdesign.R.style.SudGlifButton_Secondary)
                        .build()
        );
        mFooterBarMixin.setPrimaryButton(
                new FooterButton.Builder(this)
                        .setText(R.string.security_settings_face_enroll_done)
                        .setListener(this::onNextButtonClick)
                        .setButtonType(FooterButton.ButtonType.NEXT)
                        .setTheme(com.google.android.setupdesign.R.style.SudGlifButton_Primary)
                        .build()
        );
    }

    @Override
    protected void onStart() {
        super.onStart();
        mIsAddAnotherOrFinish = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        final FooterButton addButton = mFooterBarMixin.getSecondaryButton();
        final FaceManager faceManager = Utils.getFaceManagerOrNull(this);
        final boolean isSetupWizard = WizardManagerHelper.isAnySetupWizard(getIntent());
        boolean hideAddAnother = true;
        if (!isSetupWizard && faceManager != null && mToken != null) {
            final List<FaceSensorPropertiesInternal> props =
                    faceManager.getSensorPropertiesInternal();
            final int maxEnrollments = (props != null && !props.isEmpty()
                    && props.get(0).maxEnrollmentsPerUser > 0)
                    ? props.get(0).maxEnrollmentsPerUser
                    : getResources().getInteger(
                            com.android.internal.R.integer.config_faceMaxTemplatesPerUser);
            final int enrolled = faceManager.getEnrolledFaces(mUserId).size();
            hideAddAnother = enrolled >= maxEnrollments;
        }
        if (hideAddAnother) {
            addButton.setVisibility(View.INVISIBLE);
        } else {
            addButton.setVisibility(View.VISIBLE);
            addButton.setOnClickListener(this::onAddAnotherButtonClick);
        }
    }

    private void onAddAnotherButtonClick(View view) {
        mIsAddAnotherOrFinish = true;
        final Intent intent = new Intent();
        if (mToken != null) {
            intent.putExtra(ChooseLockSettingsHelper.EXTRA_KEY_CHALLENGE_TOKEN, mToken);
        }
        if (mUserId != UserHandle.USER_NULL) {
            intent.putExtra(Intent.EXTRA_USER_ID, mUserId);
        }
        intent.putExtra(EXTRA_KEY_CHALLENGE, mChallenge);
        intent.putExtra(EXTRA_KEY_SENSOR_ID, mSensorId);
        final String flattenedString = getString(R.string.config_face_enroll);
        if (!TextUtils.isEmpty(flattenedString)) {
            final ComponentName componentName =
                    ComponentName.unflattenFromString(flattenedString);
            if (componentName != null) {
                intent.setComponent(componentName);
            } else {
                intent.setClass(this, FaceEnrollEnrolling.class);
            }
        } else {
            intent.setClass(this, FaceEnrollEnrolling.class);
        }
        startActivityForResult(intent, BiometricUtils.REQUEST_ADD_ANOTHER);
    }

    @Override
    protected boolean shouldFinishWhenBackgrounded() {
        return !mIsAddAnotherOrFinish && super.shouldFinishWhenBackgrounded();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == BiometricUtils.REQUEST_ADD_ANOTHER && resultCode == RESULT_TIMEOUT) {
            mIsAddAnotherOrFinish = true;
            setResult(resultCode);
            finish();
        } else if (requestCode == BiometricUtils.REQUEST_ADD_ANOTHER
                && resultCode != RESULT_CANCELED) {
            mIsAddAnotherOrFinish = true;
            setResult(RESULT_FINISHED);
            finish();
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.FACE_ENROLL_FINISHED;
    }

    @Override
    public void onNextButtonClick(View view) {
        mIsAddAnotherOrFinish = true;
        setResult(RESULT_FINISHED);
        finish();
    }
}
