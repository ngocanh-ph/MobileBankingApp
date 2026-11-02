package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Ngày giờ theo giờ Việt Nam (java.time). Mọi thời điểm lưu là Instant, chỉ đổi múi giờ khi hiển thị. */
public final class DateUtils {

    public static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DAY_MONTH_TIME = DateTimeFormatter.ofPattern("dd/MM · HH:mm");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    /** So sánh ngày của một thời điểm với "bây giờ" theo lịch Việt Nam. */
    public enum DayRelation { TODAY, YESTERDAY, OTHER }

    private DateUtils() {
    }

    @NonNull
    public static LocalDate toLocalDate(@NonNull Instant instant) {
        return instant.atZone(VIETNAM).toLocalDate();
    }

    /** "15/10/2026". */
    @NonNull
    public static String formatDate(@NonNull LocalDate date) {
        return DATE.format(date);
    }

    @NonNull
    public static String formatDate(@NonNull Instant instant) {
        return DATE.format(instant.atZone(VIETNAM));
    }

    /** "08/10 · 14:20". */
    @NonNull
    public static String formatDateTimeShort(@NonNull Instant instant) {
        return DAY_MONTH_TIME.format(instant.atZone(VIETNAM));
    }

    /** "09:05". */
    @NonNull
    public static String formatTime(@NonNull Instant instant) {
        return TIME.format(instant.atZone(VIETNAM));
    }

    @NonNull
    public static DayRelation dayRelation(@NonNull Instant instant, @NonNull Instant now) {
        LocalDate day = toLocalDate(instant);
        LocalDate today = toLocalDate(now);
        if (day.equals(today)) {
            return DayRelation.TODAY;
        }
        return day.equals(today.minusDays(1)) ? DayRelation.YESTERDAY : DayRelation.OTHER;
    }
}
