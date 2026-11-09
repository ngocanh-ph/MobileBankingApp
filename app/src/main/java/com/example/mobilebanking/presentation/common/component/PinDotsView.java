package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;

/** Hàng chấm tròn hiển thị số ký tự PIN đã nhập (Figma: Thiết lập Smart OTP). */
public class PinDotsView extends LinearLayout {

    private static final int DEFAULT_LENGTH = 6;

    private final View[] dots;

    public PinDotsView(@NonNull Context context) {
        this(context, null);
    }

    public PinDotsView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PinDotsView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        int length = DEFAULT_LENGTH;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavPinDotsView, defStyleAttr, 0);
            try {
                length = a.getInt(R.styleable.MavPinDotsView_mavPinLength, DEFAULT_LENGTH);
            } finally {
                a.recycle();
            }
        }
        int size = getResources().getDimensionPixelSize(R.dimen.mav_size_pin_dot);
        int gap = getResources().getDimensionPixelSize(R.dimen.mav_space_md);
        dots = new View[length];
        for (int i = 0; i < length; i++) {
            View dot = new View(context);
            LayoutParams lp = new LayoutParams(size, size);
            if (i > 0) {
                lp.setMarginStart(gap);
            }
            dot.setLayoutParams(lp);
            addView(dot);
            dots[i] = dot;
        }
        setFilledCount(0);
    }

    /** Số chấm đã tô màu (0..độ dài PIN). */
    public void setFilledCount(int count) {
        for (int i = 0; i < dots.length; i++) {
            dots[i].setBackgroundResource(i < count ? R.drawable.bg_pin_dot_filled : R.drawable.bg_pin_dot_empty);
        }
    }
}
