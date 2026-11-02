package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;

/**
 * Thông tin riêng của sổ tiết kiệm (Security and Data Model, B3): ngày gửi, tài khoản thanh toán nhận tiền khi đáo hạn
 * (null thì dùng tài khoản thanh toán đầu tiên của chủ sổ), tiền gốc lúc gửi (giữ lại sau khi tất toán) và cờ đã tất toán.
 * Bất biến; tiền là long (VND).
 */
public final class SavingTerms {

    private final LocalDate startDate;
    private final String payoutAccount;
    private final long originalPrincipal;
    private final boolean settled;

    public SavingTerms(@NonNull LocalDate startDate, @Nullable String payoutAccount, long originalPrincipal,
                       boolean settled) {
        this.startDate = startDate;
        this.payoutAccount = payoutAccount;
        this.originalPrincipal = originalPrincipal;
        this.settled = settled;
    }

    @NonNull
    public LocalDate getStartDate() {
        return startDate;
    }

    @Nullable
    public String getPayoutAccount() {
        return payoutAccount;
    }

    public long getOriginalPrincipal() {
        return originalPrincipal;
    }

    public boolean isSettled() {
        return settled;
    }

    @NonNull
    public SavingTerms asSettled() {
        return new SavingTerms(startDate, payoutAccount, originalPrincipal, true);
    }
}
