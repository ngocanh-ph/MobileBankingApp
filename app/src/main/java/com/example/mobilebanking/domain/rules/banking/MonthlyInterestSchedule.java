package com.example.mobilebanking.domain.rules.banking;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Bảng lãi theo tháng của sổ tiết kiệm (Product Definition mục 7), tính từ lãi suất năm, ngày gửi và kỳ hạn, không lưu.
 * Tháng k kéo dài từ {@code start + (k-1) tháng} đến {@code start + k tháng}. Lãi tích lũy cuối tháng k được tính trực
 * tiếp trên tổng số ngày đã gửi (HALF_UP một lần) và lãi trong tháng là hiệu hai mốc tích lũy liên tiếp, nên dòng cuối
 * luôn đúng bằng lãi trọn kỳ hạn ({@link InterestCalculator#interestAtMaturity}) không lệch do làm tròn từng tháng.
 */
public final class MonthlyInterestSchedule {

    private MonthlyInterestSchedule() {
    }

    /** Một tháng của bảng: kỳ [from, to), lãi trong tháng và lãi tích lũy tới hết tháng. */
    public static final class Row {
        private final int month;
        private final LocalDate from;
        private final LocalDate to;
        private final long interest;
        private final long cumulative;

        Row(int month, @NonNull LocalDate from, @NonNull LocalDate to, long interest, long cumulative) {
            this.month = month;
            this.from = from;
            this.to = to;
            this.interest = interest;
            this.cumulative = cumulative;
        }

        /** Tháng thứ mấy, bắt đầu từ 1. */
        public int getMonth() {
            return month;
        }

        @NonNull
        public LocalDate getFrom() {
            return from;
        }

        /** Ngày kết thúc tháng (cũng là ngày bắt đầu tháng kế tiếp; tháng cuối là ngày đáo hạn). */
        @NonNull
        public LocalDate getTo() {
            return to;
        }

        public long getInterest() {
            return interest;
        }

        public long getCumulative() {
            return cumulative;
        }

        /** Tháng này đã trọn vẹn tính tới {@code asOf} (đã tới hoặc qua ngày kết thúc tháng). */
        public boolean isElapsed(@NonNull LocalDate asOf) {
            return !asOf.isBefore(to);
        }
    }

    /** Bảng lãi các tháng 1 đến {@code termMonths}; rỗng nếu kỳ hạn không dương. */
    @NonNull
    public static List<Row> build(long principal, double annualRatePercent, @NonNull LocalDate start, int termMonths) {
        if (termMonths <= 0) {
            return Collections.emptyList();
        }
        List<Row> rows = new ArrayList<>(termMonths);
        long previousCumulative = 0;
        for (int month = 1; month <= termMonths; month++) {
            LocalDate from = start.plusMonths(month - 1L);
            LocalDate to = start.plusMonths(month);
            long days = SavingInterestRule.termDays(start, month);
            long cumulative = SavingInterestRule.interest(principal, annualRatePercent, days);
            rows.add(new Row(month, from, to, cumulative - previousCumulative, cumulative));
            previousCumulative = cumulative;
        }
        return rows;
    }
}
