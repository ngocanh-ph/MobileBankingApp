package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.ViewSourceAccountCardBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.rules.AccountNumberRule;

/**
 * Thẻ tài khoản nguồn ở đầu các màn thanh toán tiện ích (tiền điện, nước, nạp điện thoại, đơn hàng): "TK nguồn", "Số dư"
 * và mũi tên xuống để đổi tài khoản. Chỉ hiện mũi tên và cho chạm khi khách có từ hai tài khoản thanh toán.
 */
public class SourceAccountCardView extends LinearLayout {

    private final ViewSourceAccountCardBinding binding;

    public SourceAccountCardView(@NonNull Context context) {
        this(context, null);
    }

    public SourceAccountCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SourceAccountCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int horizontal = getResources().getDimensionPixelSize(R.dimen.mav_space_lg);
        int vertical = getResources().getDimensionPixelSize(R.dimen.mav_space_md);
        setPadding(horizontal, vertical, horizontal, vertical);
        setBackgroundResource(R.drawable.bg_source_card);
        setElevation(getResources().getDimension(R.dimen.mav_elevation_card));
        binding = ViewSourceAccountCardBinding.inflate(LayoutInflater.from(context), this);
        bind(null, false);
    }

    /** Hiện tài khoản đang chọn; {@code switchable} là khách có thể đổi sang tài khoản khác. */
    public void bind(@Nullable Account account, boolean switchable) {
        Context context = getContext();
        if (account == null) {
            binding.tvSourceNumber.setText(context.getString(R.string.source_card_number, "—"));
            binding.tvSourceBalance.setText(context.getString(R.string.source_card_balance, "—"));
        } else {
            binding.tvSourceNumber.setText(context.getString(R.string.source_card_number,
                    AccountNumberRule.format(account.getNumber())));
            binding.tvSourceBalance.setText(context.getString(R.string.source_card_balance,
                    Money.format(account.getBalance())));
        }
        binding.ivSourceChevron.setVisibility(switchable ? View.VISIBLE : View.GONE);
        setClickable(switchable);
        setFocusable(switchable);
    }
}
