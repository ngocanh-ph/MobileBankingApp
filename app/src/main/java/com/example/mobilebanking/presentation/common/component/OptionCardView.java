package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewOptionCardBinding;

/** Thẻ chọn một loại (loại tài khoản, phương thức nạp tiền): icon, tiêu đề, mô tả và vòng chọn bên phải. */
public class OptionCardView extends LinearLayout {

    private final ViewOptionCardBinding binding;

    public OptionCardView(@NonNull Context context) {
        this(context, null);
    }

    public OptionCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public OptionCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int horizontal = getResources().getDimensionPixelSize(R.dimen.mav_space_md);
        int vertical = getResources().getDimensionPixelSize(R.dimen.mav_space_sm);
        setPadding(horizontal, vertical, horizontal, vertical);
        setBackgroundResource(R.drawable.bg_option_card);
        setElevation(getResources().getDimension(R.dimen.mav_elevation_card));
        setClickable(true);
        setFocusable(true);
        binding = ViewOptionCardBinding.inflate(LayoutInflater.from(context), this);
    }

    public void setContent(@DrawableRes int icon, @StringRes int title, @StringRes int subtitle) {
        binding.ivOptionIcon.setImageResource(icon);
        binding.tvOptionTitle.setText(title);
        binding.tvOptionSub.setText(subtitle);
    }

    /** Đã chọn: viền tím, nền tím nhạt, vòng chọn có dấu tick. */
    public void setOptionSelected(boolean selected) {
        setSelected(selected);
        binding.optionTile.setBackgroundResource(selected ? R.drawable.bg_card_surface : R.drawable.bg_icon_tile_brand);
        binding.radio.setBackgroundResource(selected ? R.drawable.bg_radio_on : R.drawable.bg_radio_off);
        binding.ivRadioCheck.setVisibility(selected ? VISIBLE : GONE);
    }
}
