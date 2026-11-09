package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewInfoRowBinding;

/** Dòng "nhãn bên trái, giá trị bên phải" trong thẻ thông tin (Figma: Xác nhận giao dịch, Tài khoản mới). */
public class InfoRowView extends LinearLayout {

    private final ViewInfoRowBinding binding;

    public InfoRowView(@NonNull Context context) {
        this(context, null);
    }

    public InfoRowView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public InfoRowView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        int vertical = getResources().getDimensionPixelSize(R.dimen.mav_space_sm);
        setPadding(0, vertical, 0, vertical);
        binding = ViewInfoRowBinding.inflate(LayoutInflater.from(context), this);
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavInfoRowView, defStyleAttr, 0);
            try {
                binding.tvInfoLabel.setText(a.getString(R.styleable.MavInfoRowView_mavInfoLabel));
            } finally {
                a.recycle();
            }
        }
    }

    public void setLabel(@Nullable CharSequence label) {
        binding.tvInfoLabel.setText(label);
    }

    public void setValue(@Nullable CharSequence value) {
        binding.tvInfoValue.setText(value);
    }

    /** Tô màu giá trị (ví dụ "Thành công" xanh, "Thất bại" đỏ). */
    public void setValueColor(@androidx.annotation.ColorInt int color) {
        binding.tvInfoValue.setTextColor(color);
    }
}
