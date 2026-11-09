package com.example.mobilebanking.domain.model.stats;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.transaction.Transaction;

/** Nhóm chi tiêu của màn Thống kê, suy ra từ loại giao dịch. */
public enum SpendingCategory {
    TRANSFER,
    BILL,
    TOPUP,
    SHOPPING,
    LOAN,
    OTHER;

    /** Nhóm của một giao dịch chi: chuyển tiền, hóa đơn, nạp điện thoại, mua sắm (vé, khách sạn, hàng), trả nợ, khác. */
    @NonNull
    public static SpendingCategory of(@NonNull Transaction.Type type) {
        switch (type) {
            case TRANSFER_INTERNAL:
            case TRANSFER_EXTERNAL:
                return TRANSFER;
            case BILL_PAYMENT:
                return BILL;
            case TOPUP:
                return TOPUP;
            case CHECKOUT:
                return SHOPPING;
            case LOAN_REPAYMENT:
                return LOAN;
            default:
                return OTHER;
        }
    }
}
