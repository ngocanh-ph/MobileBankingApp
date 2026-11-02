package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewSectionHeaderBinding;

/** Tiêu đề nhóm + liên kết hành động bên phải (Figma: Section Header). Hành động ẩn nếu để trống. */
public class SectionHeaderView extends LinearLayout {

    private final ViewSectionHeaderBinding binding;

    public SectionHeaderView(@NonNull Context context) {
        this(context, null);
    }

    public SectionHeaderView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SectionHeaderView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.mav_size_section_header_min_height));
        binding = ViewSectionHeaderBinding.inflate(LayoutInflater.from(context), this);

        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavSectionHeaderView, defStyleAttr, 0);
            try {
                binding.tvSectionTitle.setText(a.getString(R.styleable.MavSectionHeaderView_mavSectionTitle));
                setActionText(a.getString(R.styleable.MavSectionHeaderView_mavSectionAction));
            } finally {
                a.recycle();
            }
        } else {
            setActionText(null);
        }
    }

    public void setTitle(@Nullable CharSequence title) {
        binding.tvSectionTitle.setText(title);
    }

    public void setActionText(@Nullable CharSequence action) {
        binding.tvSectionAction.setText(action);
        binding.tvSectionAction.setVisibility(TextUtils.isEmpty(action) ? GONE : VISIBLE);
    }

    public void setOnActionClickListener(@Nullable OnClickListener listener) {
        binding.tvSectionAction.setOnClickListener(listener);
    }
}
