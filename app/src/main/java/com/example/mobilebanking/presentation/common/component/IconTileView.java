package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewIconTileBinding;

/** Ô dịch vụ tiện ích: icon trong ô bo góc + nhãn bên dưới (Figma: Icon Tile, 8 loại). */
public class IconTileView extends LinearLayout {

    public enum Category {
        ELECTRIC(R.drawable.ic_zap, R.color.mav_tile_electric, R.string.mav_tile_electric),
        WATER(R.drawable.ic_droplet, R.color.mav_tile_water, R.string.mav_tile_water),
        PHONE(R.drawable.ic_smartphone, R.color.mav_tile_phone, R.string.mav_tile_phone),
        FLIGHT(R.drawable.ic_plane, R.color.mav_tile_flight, R.string.mav_tile_flight),
        MOVIE(R.drawable.ic_film, R.color.mav_tile_movie, R.string.mav_tile_movie),
        HOTEL(R.drawable.ic_building, R.color.mav_tile_hotel, R.string.mav_tile_hotel),
        SHOP(R.drawable.ic_bag, R.color.mav_tile_shop, R.string.mav_tile_shop),
        MAP(R.drawable.ic_map_pin, R.color.mav_tile_map, R.string.mav_tile_map);

        @DrawableRes final int icon;
        @ColorRes final int tint;
        @StringRes final int label;

        Category(@DrawableRes int icon, @ColorRes int tint, @StringRes int label) {
            this.icon = icon;
            this.tint = tint;
            this.label = label;
        }
    }

    private final ViewIconTileBinding binding;

    public IconTileView(@NonNull Context context) {
        this(context, null);
    }

    public IconTileView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public IconTileView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setMinimumWidth(getResources().getDimensionPixelSize(R.dimen.mav_size_icon_tile_item_min_width));
        binding = ViewIconTileBinding.inflate(LayoutInflater.from(context), this);

        Category category = Category.ELECTRIC;
        String label = null;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavIconTileView, defStyleAttr, 0);
            try {
                int index = a.getInt(R.styleable.MavIconTileView_mavTileCategory, 0);
                category = Category.values()[index];
                label = a.getString(R.styleable.MavIconTileView_mavTileLabel);
            } finally {
                a.recycle();
            }
        }
        setCategory(category);
        if (label != null) {
            setLabel(label);
        }
    }

    /** Đổi loại: cập nhật icon, màu icon và nhãn mặc định. */
    public void setCategory(@NonNull Category category) {
        binding.ivTileIcon.setImageResource(category.icon);
        ImageViewCompat.setImageTintList(binding.ivTileIcon,
                ContextCompat.getColorStateList(getContext(), category.tint));
        binding.tvTileLabel.setText(category.label);
    }

    public void setLabel(@Nullable CharSequence label) {
        binding.tvTileLabel.setText(label);
    }
}
