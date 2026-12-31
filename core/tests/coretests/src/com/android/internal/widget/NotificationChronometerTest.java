/*
 * Copyright (C) 2027 FundamentalOS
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

package com.android.internal.widget;

import static android.view.View.MeasureSpec.AT_MOST;
import static android.view.View.MeasureSpec.UNSPECIFIED;
import static android.view.View.MeasureSpec.makeMeasureSpec;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import static androidx.test.platform.app.InstrumentationRegistry.getInstrumentation;

import static com.google.common.truth.Truth.assertThat;

import android.platform.test.annotations.Presubmit;
import android.view.ViewGroup;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@android.platform.test.annotations.DisabledOnRavenwood
@RunWith(AndroidJUnit4.class)
@SmallTest
@Presubmit
public class NotificationChronometerTest {
    private NotificationChronometer mChronometer;

    @Before
    public void setUp() {
        mChronometer = new NotificationChronometer(getInstrumentation().getContext());
        mChronometer.setLayoutParams(new ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        // Whatever the default font is, these are not equally wide.
        mChronometer.setFontFeatureSettings("pnum");
    }

    @Test
    public void measure_otherDigits_widthStaysTheSame() {
        assertThat(widthOf("11:11", UNSPECIFIED, 0)).isEqualTo(widthOf("04:44", UNSPECIFIED, 0));
    }

    @Test
    public void measure_moreDigits_widthGetsLarger() {
        assertThat(widthOf("1:00:00", UNSPECIFIED, 0))
                .isGreaterThan(widthOf("59:59", UNSPECIFIED, 0));
    }

    @Test
    public void measure_limitedSpace_staysWithinIt() {
        final int limit = widthOf("04:44", UNSPECIFIED, 0) - 1;

        assertThat(widthOf("11:11", AT_MOST, limit)).isAtMost(limit);
    }

    private int widthOf(String text, int mode, int size) {
        mChronometer.setText(text);
        mChronometer.measure(makeMeasureSpec(size, mode), makeMeasureSpec(0, UNSPECIFIED));
        return mChronometer.getMeasuredWidth();
    }
}
