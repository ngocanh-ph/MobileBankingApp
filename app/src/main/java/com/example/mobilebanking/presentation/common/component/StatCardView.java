package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewStatCardBinding;

/** Thẻ thu/chi cho màn Thống kê (Figma: Stat Card). Income nền ink-soft, Expense nền brand. */
public class StatCardView extends LinearLayout {

    public enum Kind { INCOME, EXPENSE }

    private final ViewStatCardBinding binding;

    public StatCardView(@NonNull Context context) {
        this(context, null);
    }

    public StatCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public StatCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        int padding = getResources().getDimensionPixelSize(R.dimen.mav_space_md);
        setPadding(padding, padding, padding, padding);
        setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.mav_size_stat_card_min_height));
        setClipToOutline(true);
        binding = ViewStatCardBinding.inflate(LayoutInflater.from(context), this);

        Kind kind = Kind.INCOME;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavStatCardView, defStyleAttr, 0);
            try {
                kind = a.getInt(R.styleable.MavStatCardView_mavStatKind, 0) == 1 ? Kind.EXPENSE : Kind.INCOME;
                binding.tvStatLabel.setText(a.getString(R.styleable.MavStatCardView_mavStatLabel));
                binding.tvStatAmount.setText(a.getString(R.styleable.MavStatCardView_mavStatAmount));
            } finally {
                a.recycle();
            }
        }
        setKind(kind);
    }

    public void setKind(@NonNull Kind kind) {
        boolean expense = kind == Kind.EXPENSE;
        setBackgroundResource(expense ? R.drawable.bg_stat_card_expense : R.drawable.bg_stat_card_income);
        binding.ivStatIcon.setImageResource(expense ? R.drawable.ic_send : R.drawable.ic_receive);
        // Thu: icon mặc định (ink), Chi: icon brand để khớp Figma
        ImageViewCompat.setImageTintList(binding.ivStatIcon, expense
                ? ContextCompat.getColorStateList(getContext(), R.color.mav_icon_brand)
                : null);
    }

    public void setLabel(@Nullable CharSequence label) {
        binding.tvStatLabel.setText(label);
    }

    /** Số tiền đã định dạng sẵn, ví dụ "18.548.990 ₫". */
    public void setAmount(@Nullable CharSequence amount) {
        binding.tvStatAmount.setText(amount);
    }
}
