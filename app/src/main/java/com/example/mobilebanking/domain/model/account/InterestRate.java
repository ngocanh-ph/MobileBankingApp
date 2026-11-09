package com.example.mobilebanking.domain.model.account;

import androidx.annotation.NonNull;

import java.time.Instant;

/** Lãi suất tiết kiệm theo kỳ hạn (Security and Data Model, B6: interestRates). Cán bộ chỉnh được. */
public final class InterestRate {

    private final int termMonths;
    private final double annualRatePercent;
    private final String updatedBy;
    private final Instant updatedAt;

    public InterestRate(int termMonths, double annualRatePercent, @NonNull String updatedBy,
                        @NonNull Instant updatedAt) {
        this.termMonths = termMonths;
        this.annualRatePercent = annualRatePercent;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public int getTermMonths() {
        return termMonths;
    }

    public double getAnnualRatePercent() {
        return annualRatePercent;
    }

    @NonNull
    public String getUpdatedBy() {
        return updatedBy;
    }

    @NonNull
    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
