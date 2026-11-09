package com.example.mobilebanking.domain.usecase.account;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.usecase.loan.LoanRepaymentUseCase;

/**
 * Việc chạy khi khách mở app: đáo hạn lười các sổ tiết kiệm đã đến hạn, đánh dấu kỳ trả nợ quá hạn và tạo thông báo
 * nhắc nợ. Idempotent nên chạy nhiều lần (mở lại app, xoay màn hình) không gây tác dụng phụ lặp.
 */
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
