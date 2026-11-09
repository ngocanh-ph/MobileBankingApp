package com.example.mobilebanking.domain.model.utility;

import androidx.annotation.NonNull;

import java.time.LocalDate;

/** Thông tin một bộ phim (Figma V3: Vé xem phim): tên, thể loại, thời lượng, nhãn độ tuổi và ngày khởi chiếu. */
public final class MovieInfo {

    private final String id;
    private final String title;
    private final String genre;
    private final int minutes;
    private final String rating;
    private final LocalDate release;
    private final boolean nowShowing;

    public MovieInfo(@NonNull String id, @NonNull String title, @NonNull String genre, int minutes,
                     @NonNull String rating, @NonNull LocalDate release, boolean nowShowing) {
        this.id = id;
        this.title = title;
        this.genre = genre;
        this.minutes = minutes;
        this.rating = rating;
        this.release = release;
        this.nowShowing = nowShowing;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    @NonNull
    public String getGenre() {
        return genre;
    }

    public int getMinutes() {
        return minutes;
    }

    /** Nhãn độ tuổi: T13, T16, T18. */
    @NonNull
    public String getRating() {
        return rating;
    }

    @NonNull
    public LocalDate getRelease() {
        return release;
    }

    /** Đang chiếu (có suất chiếu) hay sắp chiếu. */
    public boolean isNowShowing() {
        return nowShowing;
    }
}
