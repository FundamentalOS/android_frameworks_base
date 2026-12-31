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

import android.content.Context;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.widget.Chronometer;
import android.widget.RemoteViews;
import android.widget.TextView;

import java.time.InstantSource;
import java.util.function.LongSupplier;

/**
 * A {@link Chronometer} that stays equally wide from second to second, so that what comes after it
 * does not move. It is as wide as the widest digits would need, and not wider than it may be. This
 * is for fonts with proportional digits; equally wide ones look uneven in a text this short.
 *
 * @hide
 */
@RemoteViews.RemoteView
public class NotificationChronometer extends Chronometer {

    public NotificationChronometer(Context context) {
        super(context);
    }

    public NotificationChronometer(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public NotificationChronometer(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public NotificationChronometer(Context context, AttributeSet attrs, int defStyleAttr,
            int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    protected NotificationChronometer(Context context, LongSupplier elapsedRealtimeClock,
            InstantSource systemClock, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, elapsedRealtimeClock, systemClock, attrs, defStyleAttr, defStyleRes);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int mode = MeasureSpec.getMode(widthMeasureSpec);
        if (mode != MeasureSpec.EXACTLY) {
            int width = getWidestWidth(this);
            if (mode == MeasureSpec.AT_MOST) {
                width = Math.min(width, MeasureSpec.getSize(widthMeasureSpec));
            }
            widthMeasureSpec = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    /** How wide the view would be in one line if all digits of its text were the widest one. */
    public static int getWidestWidth(TextView view) {
        final char[] text = view.getText().toString().toCharArray();
        final TextPaint paint = view.getPaint();
        float widest = 0;
        for (int digit = 0; digit <= 9; digit++) {
            for (int i = 0; i < text.length; i++) {
                if (Character.isDigit(text[i])) {
                    // Not every language writes 0 to 9.
                    text[i] += (char) (digit - Character.digit(text[i], 10));
                }
            }
            widest = Math.max(widest, paint.measureText(text, 0, text.length));
        }
        return (int) Math.ceil(widest) + view.getCompoundPaddingLeft()
                + view.getCompoundPaddingRight();
    }
}
