package com.example.mobilebanking.ui.components;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.os.Build;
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
 * Thanh điều hướng nổi (Figma: Bottom Nav): 4 tab, nhãn dưới icon, nút tròn Chuyển tiền ở giữa.
 * Tab đang chọn tô màu brand và hiện vạch chỉ báo phía trên.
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

    @SuppressLint("NewApi")
    public BottomNavView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        // Cho phép bóng đổ của thanh và nút giữa vẽ ra ngoài biên
        setClipChildren(false);
        setClipToPadding(false);
        binding = ViewBottomNavBinding.inflate(LayoutInflater.from(context), this);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            binding.navBar.setOutlineSpotShadowColor(ContextCompat.getColor(context, R.color.mav_shadow_float));
            binding.fabTransfer.setOutlineSpotShadowColor(ContextCompat.getColor(context, R.color.mav_shadow_brand_glow));
        }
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
        render(binding.tabHomeIcon, binding.tabHomeLabel, binding.tabHomeIndicator, tab == Tab.HOME);
        render(binding.tabAccountsIcon, binding.tabAccountsLabel, binding.tabAccountsIndicator, tab == Tab.ACCOUNTS);
        render(binding.tabUtilitiesIcon, binding.tabUtilitiesLabel, binding.tabUtilitiesIndicator, tab == Tab.UTILITIES);
        render(binding.tabProfileIcon, binding.tabProfileLabel, binding.tabProfileIndicator, tab == Tab.PROFILE);
    }

    @NonNull
    public Tab getActiveTab() {
        return activeTab;
    }

    public void setOnTabSelectedListener(@Nullable OnTabSelectedListener listener) {
        tabListener = listener;
    }

    public void setOnTransferClickListener(@Nullable OnClickListener listener) {
        binding.fabTransfer.setOnClickListener(listener);
    }

    private void select(Tab tab) {
        setActiveTab(tab);
        if (tabListener != null) {
            tabListener.onTabSelected(tab);
        }
    }

    private void render(ImageView icon, TextView label, View indicator, boolean active) {
        int iconColor = active ? R.color.mav_icon_brand : R.color.mav_icon_muted;
        ImageViewCompat.setImageTintList(icon, ContextCompat.getColorStateList(getContext(), iconColor));
        label.setTextColor(ContextCompat.getColor(getContext(),
                active ? R.color.mav_text_brand : R.color.mav_text_secondary));
        indicator.setVisibility(active ? VISIBLE : INVISIBLE);
    }
}
