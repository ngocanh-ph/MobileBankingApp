package com.example.mobilebanking.ui.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewQuickActionBinding;

/**
 * Nút tắt: ô bo góc chứa icon và nhãn bên dưới (Home: Chuyển tiền, Tiện ích...; Chi tiết tài khoản:
 * Nhận tiền, Sao kê...). Style surface = ô trắng 56dp có bóng, tint = ô tím nhạt 48dp.
 */
public class QuickActionView extends LinearLayout {

    public enum Style { SURFACE, TINT }

    private final ViewQuickActionBinding binding;

    public QuickActionView(@NonNull Context context) {
        this(context, null);
    }

    public QuickActionView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public QuickActionView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setMinimumWidth(getResources().getDimensionPixelSize(R.dimen.mav_size_quick_action_min_width));
        setClickable(true);
        setFocusable(true);
        binding = ViewQuickActionBinding.inflate(LayoutInflater.from(context), this);

        Style style = Style.SURFACE;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavQuickActionView, defStyleAttr, 0);
            try {
                style = a.getInt(R.styleable.MavQuickActionView_mavQuickStyle, 0) == 1 ? Style.TINT : Style.SURFACE;
                int icon = a.getResourceId(R.styleable.MavQuickActionView_mavQuickIcon, 0);
                if (icon != 0) {
                    binding.ivQuickIcon.setImageResource(icon);
                }
                binding.tvQuickLabel.setText(a.getString(R.styleable.MavQuickActionView_mavQuickLabel));
            } finally {
                a.recycle();
            }
        }
        setQuickStyle(style);
    }

    public void setQuickStyle(@NonNull Style style) {
        boolean tint = style == Style.TINT;
        int size = getResources().getDimensionPixelSize(
                tint ? R.dimen.mav_size_quick_tile_sm : R.dimen.mav_size_quick_tile_lg);
        ViewGroup.LayoutParams lp = binding.flQuickTile.getLayoutParams();
        lp.width = size;
        lp.height = size;
        binding.flQuickTile.setLayoutParams(lp);
        binding.flQuickTile.setBackgroundResource(tint ? R.drawable.bg_tile_tint : R.drawable.bg_tile_surface);
        binding.flQuickTile.setElevation(tint ? 0f : getResources().getDimension(R.dimen.mav_elevation_card));
    }

    public void setIcon(@DrawableRes int icon) {
        binding.ivQuickIcon.setImageResource(icon);
    }

    public void setLabel(@Nullable CharSequence label) {
        binding.tvQuickLabel.setText(label);
    }
}
