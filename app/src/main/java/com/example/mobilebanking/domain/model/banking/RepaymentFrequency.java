package com.example.mobilebanking.domain.model.banking;

/** Kỳ trả nợ: hàng tháng (12 kỳ/năm) hoặc mỗi 2 tuần (26 kỳ/năm). */
public enum RepaymentFrequency {
    MONTHLY(12),
    BIWEEKLY(26);

    private final int periodsPerYear;

    RepaymentFrequency(int periodsPerYear) {
        this.periodsPerYear = periodsPerYear;
    }

    public int getPeriodsPerYear() {
        return periodsPerYear;
    }
}
