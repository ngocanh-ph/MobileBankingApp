package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewBottomNavBinding;

/**
 * Thanh điều hướng tím đậm (Figma V3: Bottom Nav): 5 mục ngang hàng, nhãn dưới icon, nút VNPay (nạp tiền)
 * ở giữa là vòng tròn tím đặc. Tab đang chọn tô trắng, các tab còn lại tô tím nhạt.
 */
public class BottomNavView extends FrameLayout {

    public enum Tab { HOME, ACCOUNTS, UTILITIES, PROFILE }

    public interface OnTabSelectedListener {
        void onTabSelected(@NonNull Tab tab);
    }

    private final ViewBottomNavBinding binding;
    private Tab activeTab = Tab.HOME;
    private OnTabSelectedListener tabListener;

    public BottomNavView(@NonNull Context context) {
        this(context, null);
    }

    public BottomNavView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public BottomNavView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setBackgroundResource(R.drawable.bg_bottom_nav_bar);
        binding = ViewBottomNavBinding.inflate(LayoutInflater.from(context), this);
        binding.tabHome.setOnClickListener(v -> select(Tab.HOME));
        binding.tabAccounts.setOnClickListener(v -> select(Tab.ACCOUNTS));
        binding.tabUtilities.setOnClickListener(v -> select(Tab.UTILITIES));
        binding.tabProfile.setOnClickListener(v -> select(Tab.PROFILE));

        Tab tab = Tab.HOME;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavBottomNavView, defStyleAttr, 0);
            try {
                tab = Tab.values()[a.getInt(R.styleable.MavBottomNavView_mavActiveTab, 0)];
            } finally {
                a.recycle();
            }
        }
        setActiveTab(tab);
    }

    public void setActiveTab(@NonNull Tab tab) {
        activeTab = tab;
        render(binding.tabHomeIcon, binding.tabHomeLabel, tab == Tab.HOME);
        render(binding.tabAccountsIcon, binding.tabAccountsLabel, tab == Tab.ACCOUNTS);
        render(binding.tabUtilitiesIcon, binding.tabUtilitiesLabel, tab == Tab.UTILITIES);
        render(binding.tabProfileIcon, binding.tabProfileLabel, tab == Tab.PROFILE);
    }

    @NonNull
    public Tab getActiveTab() {
        return activeTab;
    }

    public void setOnTabSelectedListener(@Nullable OnTabSelectedListener listener) {
        tabListener = listener;
    }

    public void setOnVnPayClickListener(@Nullable OnClickListener listener) {
        binding.tabVnPay.setOnClickListener(listener);
    }

    private void select(Tab tab) {
        setActiveTab(tab);
        if (tabListener != null) {
            tabListener.onTabSelected(tab);
        }
    }

    private void render(ImageView icon, TextView label, boolean active) {
        int color = active ? R.color.mav_text_on_brand : R.color.mav_text_on_brand_muted;
        ImageViewCompat.setImageTintList(icon, ContextCompat.getColorStateList(getContext(), color));
        label.setTextColor(ContextCompat.getColor(getContext(), color));
    }
}
