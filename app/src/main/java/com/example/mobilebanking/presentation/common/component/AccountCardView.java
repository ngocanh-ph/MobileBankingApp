package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewAccountCardBinding;

/**
 * Thẻ tài khoản (Figma: Account Card). Glass dùng cho Home/Checking, Dark dùng cho Saving/Mortgage.
 * Nút mắt ẩn/hiện số dư; khi ẩn hiển thị dấu chấm thay cho số tiền.
 */
public class AccountCardView extends LinearLayout {

    public enum Style { GLASS, DARK }

    public interface OnBalanceVisibilityChangeListener {
        void onBalanceVisibilityChanged(boolean visible);
    }

    private final ViewAccountCardBinding binding;
    private String balance = "";
    private boolean balanceVisible = true;
    private OnBalanceVisibilityChangeListener listener;

    public AccountCardView(@NonNull Context context) {
        this(context, null);
    }

    public AccountCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public AccountCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        int padding = getResources().getDimensionPixelSize(R.dimen.mav_space_lg);
        setPadding(padding, padding, padding, padding);
        setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.mav_size_account_card_min_height));
        setClipToOutline(true);
        binding = ViewAccountCardBinding.inflate(LayoutInflater.from(context), this);
        binding.btnToggleBalance.setOnClickListener(v -> {
            setBalanceVisible(!balanceVisible);
            if (listener != null) {
                listener.onBalanceVisibilityChanged(balanceVisible);
            }
        });

        Style style = Style.GLASS;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavAccountCardView, defStyleAttr, 0);
            try {
                style = a.getInt(R.styleable.MavAccountCardView_mavAccountStyle, 0) == 1 ? Style.DARK : Style.GLASS;
                binding.tvAccountType.setText(a.getString(R.styleable.MavAccountCardView_mavAccountType));
                binding.tvAccountNumber.setText(a.getString(R.styleable.MavAccountCardView_mavAccountNumber));
                String attrBalance = a.getString(R.styleable.MavAccountCardView_mavBalance);
                balance = attrBalance != null ? attrBalance : "";
                balanceVisible = a.getBoolean(R.styleable.MavAccountCardView_mavBalanceVisible, true);
                setBalanceToggleVisible(a.getBoolean(R.styleable.MavAccountCardView_mavShowToggle, true));
            } finally {
                a.recycle();
            }
        }
        setCardStyle(style);
        renderBalance();
    }

    public void setCardStyle(@NonNull Style style) {
        setBackgroundResource(style == Style.DARK
                ? R.drawable.bg_account_card_dark
                : R.drawable.bg_account_card_glass);
    }

    public void setAccountType(@Nullable CharSequence accountType) {
        binding.tvAccountType.setText(accountType);
    }

    /** Nhãn phía trên số tiền: "Số dư khả dụng", "Số tiền gửi", "Dư nợ gốc". */
    public void setBalanceLabel(@Nullable CharSequence label) {
        binding.tvBalanceLabel.setText(label);
    }

    public void setAccountNumber(@Nullable CharSequence accountNumber) {
        binding.tvAccountNumber.setText(accountNumber);
    }

    /** Số dư đã định dạng sẵn, ví dụ "4.055.000 ₫". */
    public void setBalance(@Nullable String formattedBalance) {
        balance = formattedBalance != null ? formattedBalance : "";
        renderBalance();
    }

    public void setBalanceVisible(boolean visible) {
        balanceVisible = visible;
        renderBalance();
    }

    /** Ẩn nút mắt khi thẻ chỉ để hiển thị (vd. tài khoản nguồn ở màn chuyển tiền); số dư luôn hiện. */
    public void setBalanceToggleVisible(boolean visible) {
        binding.btnToggleBalance.setVisibility(visible ? VISIBLE : GONE);
    }

    public boolean isBalanceVisible() {
        return balanceVisible;
    }

    public void setOnBalanceVisibilityChangeListener(@Nullable OnBalanceVisibilityChangeListener listener) {
        this.listener = listener;
    }

    private void renderBalance() {
        binding.tvBalance.setText(balanceVisible ? balance : getContext().getString(R.string.mav_balance_hidden));
        binding.ivToggleBalance.setImageResource(balanceVisible ? R.drawable.ic_eye : R.drawable.ic_eye_off);
    }
}
