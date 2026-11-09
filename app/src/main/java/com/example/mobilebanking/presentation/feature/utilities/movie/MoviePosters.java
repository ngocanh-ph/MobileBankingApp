package com.example.mobilebanking.presentation.feature.utilities.movie;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;

import com.example.mobilebanking.R;

/** Ảnh poster theo mã phim (res/drawable-nodpi). */
final class MoviePosters {

    private MoviePosters() {
    }

    @DrawableRes
    static int of(@NonNull String movieId) {
        switch (movieId) {
            case "quy-an-tang":
                return R.drawable.img_poster_quy_an_tang;
            case "an-mang-karaoke":
                return R.drawable.img_poster_an_mang_karaoke;
            case "tren-con-duong-moi":
                return R.drawable.img_poster_tren_con_duong_moi;
            case "angry-bird":
                return R.drawable.img_poster_angry_bird;
            case "cong-tru-nhan-chia":
                return R.drawable.img_poster_cong_tru_nhan_chia;
            default:
                return R.drawable.img_poster_tham_tu;
        }
    }
}
