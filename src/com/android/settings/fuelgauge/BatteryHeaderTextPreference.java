/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.settings.fuelgauge;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settingslib.widget.GroupSectionDividerMixin;
import com.android.settingslib.widget.OnScreenWidgetMixin;

/** A preference for battery header text. */
public class BatteryHeaderTextPreference extends Preference implements GroupSectionDividerMixin,
        OnScreenWidgetMixin {
    private static final String TAG = "BatteryHeaderTextPreference";

    @Nullable private CharSequence mText;
    @Nullable private CharSequence mContentDescription;
    @DrawableRes private int mIconRes;

    public BatteryHeaderTextPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.preference_battery_header_text);
    }

    @Override
    public void onBindViewHolder(PreferenceViewHolder view) {
        final TextView textView = (TextView) view.findViewById(R.id.text);
        textView.setText(mText);
        textView.setMovementMethod(LinkMovementMethod.getInstance());
        if (!TextUtils.isEmpty(mContentDescription)) {
            textView.setContentDescription(mContentDescription);
        }
        if (mIconRes != 0) {
            final Drawable icon = getContext().getDrawable(mIconRes);
            if (icon != null) {
                final int sizePx = Math.round(TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP, 18f,
                        getContext().getResources().getDisplayMetrics()));
                final int padPx = Math.round(TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP, 6f,
                        getContext().getResources().getDisplayMetrics()));
                icon.setBounds(0, 0, sizePx, sizePx);
                textView.setCompoundDrawablesRelative(icon, null, null, null);
                textView.setCompoundDrawablePadding(padPx);
            }
        } else {
            textView.setCompoundDrawablesRelative(null, null, null, null);
            textView.setCompoundDrawablePadding(0);
        }
    }

    void setText(@Nullable CharSequence text) {
        mText = text;
        notifyChanged();
    }

    void setIconRes(@DrawableRes int iconRes) {
        if (mIconRes != iconRes) {
            mIconRes = iconRes;
            notifyChanged();
        }
    }

    void setContentDescription(@Nullable CharSequence contentDescription) {
        mContentDescription = contentDescription;
        notifyChanged();
    }
}
