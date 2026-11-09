package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewTransactionRowBinding;

/** Dòng lịch sử giao dịch (Figma: Transaction Row). Out = tiền ra (đỏ), In = tiền vào (xanh). */
public class TransactionRowView extends LinearLayout {

    public enum Direction { OUT, IN }

    private final ViewTransactionRowBinding binding;

    public TransactionRowView(@NonNull Context context) {
        this(context, null);
    }

    public TransactionRowView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public TransactionRowView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.mav_size_tx_row_min_height));
        binding = ViewTransactionRowBinding.inflate(LayoutInflater.from(context), this);

        Direction direction = Direction.OUT;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavTransactionRowView, defStyleAttr, 0);
            try {
                direction = a.getInt(R.styleable.MavTransactionRowView_mavTxDirection, 0) == 1
                        ? Direction.IN : Direction.OUT;
                binding.tvTxTitle.setText(a.getString(R.styleable.MavTransactionRowView_mavTxTitle));
                binding.tvTxTime.setText(a.getString(R.styleable.MavTransactionRowView_mavTxTime));
                binding.tvTxAmount.setText(a.getString(R.styleable.MavTransactionRowView_mavTxAmount));
                binding.tvTxStatus.setText(a.getString(R.styleable.MavTransactionRowView_mavTxStatus));
            } finally {
                a.recycle();
            }
        }
        setDirection(direction);
    }

    public void setDirection(@NonNull Direction direction) {
        boolean in = direction == Direction.IN;
        binding.flTxIcon.setBackgroundResource(in ? R.drawable.bg_tx_icon_in : R.drawable.bg_tx_icon_out);
        binding.ivTxIcon.setImageResource(in ? R.drawable.ic_receive : R.drawable.ic_send);
        int color = ContextCompat.getColor(getContext(), in ? R.color.mav_state_success : R.color.mav_state_danger);
        ImageViewCompat.setImageTintList(binding.ivTxIcon, android.content.res.ColorStateList.valueOf(color));
        binding.tvTxAmount.setTextColor(ContextCompat.getColor(getContext(),
                in ? R.color.mav_text_positive : R.color.mav_text_negative));
    }

    public void setTitle(@Nullable CharSequence title) {
        binding.tvTxTitle.setText(title);
    }

    public void setTime(@Nullable CharSequence time) {
        binding.tvTxTime.setText(time);
    }

    /** Số tiền đã định dạng sẵn kèm dấu, ví dụ "−35.430 ₫" hoặc "+1.250.000 ₫". */
    public void setAmount(@Nullable CharSequence amount) {
        binding.tvTxAmount.setText(amount);
    }

    public void setStatus(@Nullable CharSequence status) {
        binding.tvTxStatus.setText(status);
    }
}
