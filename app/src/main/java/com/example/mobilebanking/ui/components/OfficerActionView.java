package com.example.mobilebanking.ui.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewOfficerActionBinding;

/** Thẻ nghiệp vụ của cán bộ: ô icon tím nhạt và nhãn, nền trắng bo góc (Figma: Officer · Tổng quan). */
public class OfficerActionView extends LinearLayout {

    private final ViewOfficerActionBinding binding;

    public OfficerActionView(@NonNull Context context) {
        this(context, null);
    }

    public OfficerActionView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public OfficerActionView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        int padding = getResources().getDimensionPixelSize(R.dimen.mav_space_md);
        setPadding(padding, padding, padding, padding);
        setBackgroundResource(R.drawable.bg_card_surface);
        setElevation(getResources().getDimension(R.dimen.mav_elevation_card));
        setClickable(true);
        setFocusable(true);
        binding = ViewOfficerActionBinding.inflate(LayoutInflater.from(context), this);
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavOfficerActionView, defStyleAttr, 0);
            try {
                binding.ivActionIcon.setImageResource(
                        a.getResourceId(R.styleable.MavOfficerActionView_mavQuickIcon, 0));
                binding.tvActionLabel.setText(a.getString(R.styleable.MavOfficerActionView_mavQuickLabel));
            } finally {
                a.recycle();
            }
        }
    }
}
