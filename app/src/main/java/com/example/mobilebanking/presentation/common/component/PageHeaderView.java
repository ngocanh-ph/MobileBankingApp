package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.activity.ComponentActivity;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewPageHeaderBinding;

/**
 * Header trang: nút quay lại, tiêu đề giữa, ô phải để đặt icon (Figma: Page Header).
 * Dark dùng trên nền tím, Glass dùng trên nền tối có gradient (nền trong suốt). Mặc định nút back gọi onBackPressed của Activity; có thể ghi đè bằng listener.
 */
public class PageHeaderView extends LinearLayout {

    public enum Style { LIGHT, DARK, GLASS }

    private final ViewPageHeaderBinding binding;
    private OnClickListener backClickListener;

    public PageHeaderView(@NonNull Context context) {
        this(context, null);
    }

    public PageHeaderView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PageHeaderView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int padding = getResources().getDimensionPixelSize(R.dimen.mav_space_lg);
        setPadding(padding, 0, padding, 0);
        setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.mav_size_page_header));
        binding = ViewPageHeaderBinding.inflate(LayoutInflater.from(context), this);
        binding.btnBack.setOnClickListener(v -> {
            if (backClickListener != null) {
                backClickListener.onClick(v);
            } else {
                ComponentActivity activity = findActivity(getContext());
                if (activity != null) {
                    activity.getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        Style style = Style.LIGHT;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavPageHeaderView, defStyleAttr, 0);
            try {
                style = Style.values()[a.getInt(R.styleable.MavPageHeaderView_mavHeaderStyle, 0)];
                binding.tvHeaderTitle.setText(a.getString(R.styleable.MavPageHeaderView_mavHeaderTitle));
                if (!a.getBoolean(R.styleable.MavPageHeaderView_mavHeaderShowBack, true)) {
                    binding.btnBack.setVisibility(GONE);
                }
            } finally {
                a.recycle();
            }
        }
        setHeaderStyle(style);
    }

    public void setHeaderStyle(@NonNull Style style) {
        // GLASS: nền trong suốt chữ sáng, dùng trên nền tối có gradient (màn xác thực khuôn mặt)
        boolean glass = style == Style.GLASS;
        boolean dark = style == Style.DARK || glass;
        setBackgroundResource(style == Style.DARK ? R.color.mav_bg_brand_deep : android.R.color.transparent);
        binding.btnBack.setBackgroundResource(dark ? R.drawable.bg_page_back_dark : R.drawable.bg_page_back_light);
        ImageViewCompat.setImageTintList(binding.ivBack, dark
                ? ContextCompat.getColorStateList(getContext(), R.color.mav_text_on_brand)
                : null);
        binding.tvHeaderTitle.setTextColor(ContextCompat.getColor(getContext(),
                dark ? R.color.mav_text_on_brand : R.color.mav_text_primary));
        // Kiểu sáng (Figma V3): tiêu đề cỡ H2, căn trái cạnh nút quay lại
        binding.tvHeaderTitle.setTextAppearance(style == Style.LIGHT ? R.style.MAV_TextAppearance_H2
                : R.style.MAV_TextAppearance_H3);
        binding.tvHeaderTitle.setGravity(style == Style.LIGHT ? Gravity.CENTER_VERTICAL | Gravity.START
                : Gravity.CENTER);
        binding.tvHeaderTitle.setTextColor(ContextCompat.getColor(getContext(),
                dark ? R.color.mav_text_on_brand : R.color.mav_text_primary));
    }

    public void setTitle(@Nullable CharSequence title) {
        binding.tvHeaderTitle.setText(title);
    }

    public void setOnBackClickListener(@Nullable OnClickListener listener) {
        backClickListener = listener;
    }

    /** Ô bên phải (40dp) để đặt icon hành động. */
    @NonNull
    public FrameLayout getRightSlot() {
        return binding.flRightSlot;
    }

    public void setBackVisible(boolean visible) {
        binding.btnBack.setVisibility(visible ? VISIBLE : INVISIBLE);
    }

    @Nullable
    private static ComponentActivity findActivity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof ComponentActivity) {
                return (ComponentActivity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }
}
