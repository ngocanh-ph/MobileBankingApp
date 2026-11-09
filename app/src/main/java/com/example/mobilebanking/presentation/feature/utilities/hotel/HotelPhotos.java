package com.example.mobilebanking.presentation.feature.utilities.hotel;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;

import com.example.mobilebanking.R;

/** Ảnh khách sạn theo mã mục danh mục (res/drawable-nodpi). */
final class HotelPhotos {

    private HotelPhotos() {
    }

    @DrawableRes
    static int of(@NonNull String itemId) {
        switch (itemId) {
            case "HT-SILKPATH":
                return R.drawable.img_hotel_silk_path;
            case "HT-NOVOTEL":
                return R.drawable.img_hotel_novotel;
            case "HT-MINERVA":
                return R.drawable.img_hotel_minerva;
            default:
                return R.drawable.img_hotel_muong_thanh;
        }
    }
}
