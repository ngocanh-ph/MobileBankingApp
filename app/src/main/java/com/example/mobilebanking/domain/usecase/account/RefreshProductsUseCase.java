package com.example.mobilebanking.domain.usecase.account;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.usecase.loan.LoanRepaymentUseCase;


public final class RefreshProductsUseCase {

    private final SettleMaturedSavingUseCase settle;
    private final LoanRepaymentUseCase loans;

    public RefreshProductsUseCase(@NonNull SettleMaturedSavingUseCase settle, @NonNull LoanRepaymentUseCase loans) {
        this.settle = settle;
        this.loans = loans;
    }

    public void run(@NonNull String ownerUid) {
        try {
            settle.settleMatured(ownerUid);
            loans.refreshStatuses(ownerUid);
        } catch (LedgerUnavailableException e) {
            // Mất mạng: bỏ qua, lần mở app sau chạy lại (mọi bước đều idempotent)
        }
    }
}
