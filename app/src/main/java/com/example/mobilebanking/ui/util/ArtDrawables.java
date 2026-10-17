package com.example.mobilebanking.ui.util;

import androidx.annotation.DrawableRes;

import com.example.mobilebanking.R;

/** Bảng màu ảnh minh họa của vé, khách sạn và sản phẩm: chỉ số 0 đến 8 của {@code CatalogItem#getArt()}. */
public final class ArtDrawables {

    private static final int[] ART = {
            R.drawable.bg_art_0, R.drawable.bg_art_1, R.drawable.bg_art_2, R.drawable.bg_art_3, R.drawable.bg_art_4,
            R.drawable.bg_art_5, R.drawable.bg_art_6, R.drawable.bg_art_7, R.drawable.bg_art_8};

    private ArtDrawables() {
    }

    /** Drawable gradient theo chỉ số; chỉ số ngoài khoảng quay vòng về bảng màu đầu. */
    @DrawableRes
    public static int of(int art) {
        return ART[Math.floorMod(art, ART.length)];
    }
}
