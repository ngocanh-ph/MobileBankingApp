package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;

import java.time.LocalDate;

/**
 * Điều khoản khoản vay dùng để sinh lịch trả nợ. Bất biến; tiền là long (VND), lãi suất tính theo %/năm.
 * Số kỳ n = số năm x số kỳ mỗi năm của {@link RepaymentFrequency}.
 */
public final class LoanTerms {

    public static final int MAX_TERM_YEARS = 40;
    public static final double MAX_ANNUAL_RATE_PERCENT = 100;

    private final long principal;
    private final double annualRatePercent;
    private final int termYears;
    private final RepaymentMethod method;
    private final RepaymentFrequency frequency;
    private final LocalDate startDate;

    public LoanTerms(long principal, double annualRatePercent, int termYears, @NonNull RepaymentMethod method,
                     @NonNull RepaymentFrequency frequency, @NonNull LocalDate startDate) {
        if (principal <= 0) {
            throw new IllegalArgumentException("Số tiền vay phải lớn hơn 0");
        }
        if (Double.isNaN(annualRatePercent) || annualRatePercent < 0 || annualRatePercent > MAX_ANNUAL_RATE_PERCENT) {
            throw new IllegalArgumentException("Lãi suất không hợp lệ: " + annualRatePercent);
        }
        if (termYears <= 0 || termYears > MAX_TERM_YEARS) {
            throw new IllegalArgumentException("Kỳ hạn không hợp lệ: " + termYears);
        }
        this.principal = principal;
        this.annualRatePercent = annualRatePercent;
        this.termYears = termYears;
        this.method = method;
        this.frequency = frequency;
        this.startDate = startDate;
    }

    public long getPrincipal() {
        return principal;
    }

    public double getAnnualRatePercent() {
        return annualRatePercent;
    }

    public int getTermYears() {
        return termYears;
    }

    @NonNull
    public RepaymentMethod getMethod() {
        return method;
    }

    @NonNull
    public RepaymentFrequency getFrequency() {
        return frequency;
    }

    @NonNull
    public LocalDate getStartDate() {
        return startDate;
    }

    /** Tổng số kỳ trả nợ n. */
    public int getPeriodCount() {
        return termYears * frequency.getPeriodsPerYear();
    }

    /** Điều khoản giống hệt nhưng bắt đầu từ ngày khác (dùng khi giải ngân thật sau bước xem trước). */
    @NonNull
    public LoanTerms withStartDate(@NonNull LocalDate newStartDate) {
        return new LoanTerms(principal, annualRatePercent, termYears, method, frequency, newStartDate);
    }
}
