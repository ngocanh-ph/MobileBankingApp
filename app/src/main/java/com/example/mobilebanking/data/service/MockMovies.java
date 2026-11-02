package com.example.mobilebanking.data.service;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.service.MovieInfo;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Danh sách phim và rạp mock (Figma V3). Phim đã khởi chiếu có suất chiếu trong {@link MockCatalogProvider}. */
public final class MockMovies {

    public static final List<MovieInfo> MOVIES = Collections.unmodifiableList(Arrays.asList(
            new MovieInfo("tham-tu", "THÁM TỬ LỪNG DANH", "Hành động", 122, "T13", LocalDate.of(2026, 10, 28), true),
            new MovieInfo("quy-an-tang", "QUỶ ĂN TẠNG 2", "Kinh dị", 111, "T18", LocalDate.of(2026, 10, 16), true),
            new MovieInfo("an-mang-karaoke", "ÁN MẠNG KARAOKE", "Kinh dị", 96, "T16", LocalDate.of(2026, 10, 23), true),
            new MovieInfo("tren-con-duong-moi", "TRÊN CON ĐƯỜNG MỚI", "Hành động", 105, "T16",
                    LocalDate.of(2027, 1, 1), false),
            new MovieInfo("angry-bird", "THE ANGRY BIRD 3", "Hoạt hình", 98, "T13", LocalDate.of(2027, 1, 1), false),
            new MovieInfo("cong-tru-nhan-chia", "CỘNG TRỪ NHÂN CHIA", "Tâm lý", 110, "T18",
                    LocalDate.of(2027, 1, 29), false)));

    /** Rạp: {mã, tên, khu vực}. */
    public static final String[][] CINEMAS = {
            {"CGV", "CGV Vincom Landmark 81", "Bình Thạnh, TP.HCM"},
            {"LOTTE", "Lotte Cinema Cantavil", "Quận 2, TP.HCM"},
            {"BHD", "BHD Star Vincom Thảo Điền", "Quận 2, TP.HCM"}};

    private MockMovies() {
    }

    @Nullable
    public static MovieInfo find(@NonNull String id) {
        for (MovieInfo movie : MOVIES) {
            if (movie.getId().equals(id)) {
                return movie;
            }
        }
        return null;
    }
}
