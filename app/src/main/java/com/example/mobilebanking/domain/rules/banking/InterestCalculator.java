package com.example.mobilebanking.domain.rules.banking;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Tính lãi tiết kiệm (Product Definition mục 7): lãi = tiền gửi x lãi suất năm x số ngày / 365, dùng java.time để đếm
 * ngày, tiền là long (VND), làm tròn HALF_UP về đồng. Gồm lãi trọn kỳ hạn, lãi ước tính mỗi tháng, lãi đã phát sinh đến
 * một ngày và lãi khi rút trước hạn (tính theo lãi suất không kỳ hạn của policy trên số ngày đã gửi thực tế).
 */
public final class InterestCalculator {

    private InterestCalculator() {
    }

    /** Lãi cho {@code days} ngày; 0 nếu tiền gửi, lãi suất hoặc số ngày không dương. */
    public static long interestForDays(long principal, double annualRatePercent, long days) {
        return SavingInterestRule.interest(principal, annualRatePercent, days);
    }

    /** Lãi trọn kỳ hạn: số ngày thực tế từ ngày gửi tới ngày đáo hạn (tháng dương lịch). */
    public static long interestAtMaturity(long principal, double annualRatePercent, @NonNull LocalDate start,
                                          int termMonths) {
        return SavingInterestRule.interestForTerm(principal, annualRatePercent, start, termMonths);
    }

    /** Lãi ước tính mỗi tháng = lãi trọn kỳ hạn chia số tháng, làm tròn HALF_UP. */
    public static long estimatedPerMonth(long principal, double annualRatePercent, @NonNull LocalDate start,
                                         int termMonths) {
        return SavingInterestRule.estimatedPerMonth(principal, annualRatePercent, start, termMonths);
    }

    /** Số ngày đã gửi tính tới {@code asOf}, kẹp trong [0, số ngày của kỳ hạn]. */
    public static long daysHeld(@NonNull LocalDate start, @NonNull LocalDate maturity, @NonNull LocalDate asOf) {
        LocalDate effective = asOf.isAfter(maturity) ? maturity : asOf;
        return Math.max(0, ChronoUnit.DAYS.between(start, effective));
    }

    /** Lãi đã phát sinh đến {@code asOf} theo lãi suất của sổ (không vượt lãi trọn kỳ hạn). */
    public static long accruedInterest(long principal, double annualRatePercent, @NonNull LocalDate start,
                                       @NonNull LocalDate maturity, @NonNull LocalDate asOf) {
        return interestForDays(principal, annualRatePercent, daysHeld(start, maturity, asOf));
    }

    /**
     * Lãi khi rút trước hạn: lãi suất KHÔNG kỳ hạn trên số ngày đã gửi thực tế tới {@code asOf}. Rút đúng hoặc sau ngày
     * đáo hạn thì tính theo lãi suất của sổ ({@link #accruedInterest}) vì sổ đã đủ kỳ hạn.
     */
    public static long earlyWithdrawalInterest(long principal, double demandRatePercent, double termRatePercent,
                                               @NonNull LocalDate start, @NonNull LocalDate maturity,
                                               @NonNull LocalDate asOf) {
        if (!asOf.isBefore(maturity)) {
            return accruedInterest(principal, termRatePercent, start, maturity, asOf);
        }
        return interestForDays(principal, demandRatePercent, daysHeld(start, maturity, asOf));
    }
}
