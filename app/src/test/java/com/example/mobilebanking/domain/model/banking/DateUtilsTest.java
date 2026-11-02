package com.example.mobilebanking.domain.model.banking;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class DateUtilsTest {

    private static Instant vn(int y, int mo, int d, int h, int mi) {
        return LocalDateTime.of(y, mo, d, h, mi).atZone(DateUtils.VIETNAM).toInstant();
    }

    @Test
    public void formats_useVietnamTimeZone() {
        // 07:20 UTC ngày 8/10 = 14:20 giờ Việt Nam (UTC+7)
        Instant instant = Instant.parse("2026-10-08T07:20:00Z");
        assertEquals("08/10 · 14:20", DateUtils.formatDateTimeShort(instant));
        assertEquals("14:20", DateUtils.formatTime(instant));
        assertEquals("08/10/2026", DateUtils.formatDate(instant));
    }

    @Test
    public void formatDate_localDate() {
        assertEquals("15/10/2026", DateUtils.formatDate(LocalDate.of(2026, 10, 15)));
    }

    @Test
    public void toLocalDate_crossesMidnightInVietnam() {
        // 20:00 UTC ngày 7 đã là 03:00 ngày 8 ở Việt Nam
        assertEquals(LocalDate.of(2026, 10, 8), DateUtils.toLocalDate(Instant.parse("2026-10-07T20:00:00Z")));
    }

    @Test
    public void dayRelation_comparesByVietnamCalendarDay() {
        Instant now = vn(2026, 10, 14, 10, 0);
        assertEquals(DateUtils.DayRelation.TODAY, DateUtils.dayRelation(vn(2026, 10, 14, 0, 5), now));
        assertEquals(DateUtils.DayRelation.YESTERDAY, DateUtils.dayRelation(vn(2026, 10, 13, 23, 59), now));
        assertEquals(DateUtils.DayRelation.OTHER, DateUtils.dayRelation(vn(2026, 10, 8, 9, 0), now));
    }
}
