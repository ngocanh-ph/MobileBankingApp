package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewOfficerCustomerCardBinding;
import com.example.mobilebanking.domain.model.customer.Customer;

/**
 * Thẻ khách hàng đang chọn ở màn Mở tài khoản và Khoản vay (Figma: thẻ "Phạm Ngọc Anh · CIF · eKYC đã xác minh").
 * Chạm để mở danh sách chọn khách; chưa chọn thì hiện lời nhắc.
 */
public class OfficerCustomerCardView extends LinearLayout {

    private final ViewOfficerCustomerCardBinding binding;

    public OfficerCustomerCardView(@NonNull Context context) {
        this(context, null);
    }

    public OfficerCustomerCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public OfficerCustomerCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int horizontal = getResources().getDimensionPixelSize(R.dimen.mav_space_md);
        int vertical = getResources().getDimensionPixelSize(R.dimen.mav_space_sm);
        setPadding(horizontal, vertical, horizontal, vertical);
        setBackgroundResource(R.drawable.bg_card_surface);
        setElevation(getResources().getDimension(R.dimen.mav_elevation_card));
        setClickable(true);
        setFocusable(true);
        binding = ViewOfficerCustomerCardBinding.inflate(LayoutInflater.from(context), this);
        bind(null);
    }

    /** Hiện khách đã chọn (tên, CIF, dấu tick xác minh) hoặc lời nhắc chọn khách khi {@code customer} là null. */
    public void bind(@Nullable Customer customer) {
        Context context = getContext();
        if (customer == null) {
            binding.tvCardInitial.setText("?");
            binding.tvCardName.setText(R.string.officer_customer_placeholder);
            binding.tvCardSub.setText(R.string.officer_customer_placeholder_sub);
            binding.ivCardTrailing.setImageResource(R.drawable.ic_chevron_down);
            ImageViewCompat.setImageTintList(binding.ivCardTrailing,
                    ContextCompat.getColorStateList(context, R.color.mav_icon_muted));
            return;
        }
        binding.tvCardInitial.setText(customer.getInitial());
        binding.tvCardName.setText(customer.getFullName());
        binding.tvCardSub.setText(context.getString(R.string.officer_customer_card_sub, customer.getCif()));
        binding.ivCardTrailing.setImageResource(R.drawable.ic_check);
        ImageViewCompat.setImageTintList(binding.ivCardTrailing,
                ContextCompat.getColorStateList(context, R.color.mav_state_success));
    }
}
