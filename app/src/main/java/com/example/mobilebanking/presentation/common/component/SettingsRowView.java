package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewSettingsRowBinding;
import com.google.android.material.materialswitch.MaterialSwitch;

/**
 * Dòng cài đặt (Figma: màn Cá nhân): ô icon, tiêu đề và phía phải là mũi tên, công tắc hoặc trống.
 * Style danger tô đỏ cho "Đăng xuất". Bấm cả dòng bằng setOnClickListener.
 */
public class SettingsRowView extends LinearLayout {

    public enum Trailing { CHEVRON, SWITCH, NONE }

    private final ViewSettingsRowBinding binding;

    public SettingsRowView(@NonNull Context context) {
        this(context, null);
    }

    public SettingsRowView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SettingsRowView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int vertical = getResources().getDimensionPixelSize(R.dimen.mav_space_xs);
        setPadding(0, vertical, 0, vertical);
        setClickable(true);
        setFocusable(true);
        binding = ViewSettingsRowBinding.inflate(LayoutInflater.from(context), this);

        boolean danger = false;
        Trailing trailing = Trailing.CHEVRON;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavSettingsRowView, defStyleAttr, 0);
            try {
                danger = a.getInt(R.styleable.MavSettingsRowView_mavRowStyle, 0) == 1;
                trailing = Trailing.values()[a.getInt(R.styleable.MavSettingsRowView_mavRowTrailing, 0)];
                int icon = a.getResourceId(R.styleable.MavSettingsRowView_mavRowIcon, 0);
                if (icon != 0) {
                    binding.ivRowIcon.setImageResource(icon);
                }
                binding.tvRowTitle.setText(a.getString(R.styleable.MavSettingsRowView_mavRowTitle));
                setSubtitle(a.getString(R.styleable.MavSettingsRowView_mavRowSubtitle));
            } finally {
                a.recycle();
            }
        }
        applyStyle(danger);
        setTrailing(trailing);
    }

    private void applyStyle(boolean danger) {
        binding.flRowTile.setBackgroundResource(danger ? R.drawable.bg_icon_tile_danger : R.drawable.bg_icon_tile_brand);
        ImageViewCompat.setImageTintList(binding.ivRowIcon, ContextCompat.getColorStateList(getContext(),
                danger ? R.color.mav_state_danger : R.color.mav_icon_brand));
        binding.tvRowTitle.setTextColor(ContextCompat.getColor(getContext(),
                danger ? R.color.mav_text_negative : R.color.mav_text_primary));
    }

    public void setTrailing(@NonNull Trailing trailing) {
        binding.ivRowChevron.setVisibility(trailing == Trailing.CHEVRON ? VISIBLE : GONE);
        binding.switchRow.setVisibility(trailing == Trailing.SWITCH ? VISIBLE : GONE);
    }

    public void setTitle(@Nullable CharSequence title) {
        binding.tvRowTitle.setText(title);
    }

    /** Dòng mô tả nhỏ dưới tiêu đề; null hoặc rỗng thì ẩn. */
    public void setSubtitle(@Nullable CharSequence subtitle) {
        binding.tvRowSubtitle.setText(subtitle);
        binding.tvRowSubtitle.setVisibility(subtitle == null || subtitle.length() == 0 ? GONE : VISIBLE);
    }

    /** Công tắc ở phía phải (chỉ hiện khi trailing = SWITCH). */
    @NonNull
    public MaterialSwitch getSwitch() {
        return binding.switchRow;
    }

    @Override
    public void setOnClickListener(@Nullable View.OnClickListener listener) {
        super.setOnClickListener(listener);
    }
}
