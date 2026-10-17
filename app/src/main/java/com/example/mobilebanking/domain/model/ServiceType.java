package com.example.mobilebanking.domain.model;

import androidx.annotation.NonNull;

/**
 * Loại dịch vụ tiện ích (Security and Data Model, B5): điện, nước, nạp điện thoại, vé máy bay, vé phim, khách sạn,
 * mua sắm. Mỗi loại ánh xạ sang loại giao dịch ghi vào lịch sử (BILL_PAYMENT, TOPUP hoặc CHECKOUT).
 */
public enum ServiceType {
    ELECTRICITY(Transaction.Type.BILL_PAYMENT),
    WATER(Transaction.Type.BILL_PAYMENT),
    PHONE_TOPUP(Transaction.Type.TOPUP),
    FLIGHT(Transaction.Type.CHECKOUT),
    MOVIE(Transaction.Type.CHECKOUT),
    HOTEL(Transaction.Type.CHECKOUT),
    ECOMMERCE(Transaction.Type.CHECKOUT);

    private final Transaction.Type transactionType;

    ServiceType(@NonNull Transaction.Type transactionType) {
        this.transactionType = transactionType;
    }

    @NonNull
    public Transaction.Type getTransactionType() {
        return transactionType;
    }

    /** Hóa đơn điện, nước: tra mã khách hàng rồi thanh toán. */
    public boolean isBill() {
        return this == ELECTRICITY || this == WATER;
    }

    /** Có danh mục để chọn (vé máy bay, vé phim, khách sạn, mua sắm). */
    public boolean isCatalog() {
        return this == FLIGHT || this == MOVIE || this == HOTEL || this == ECOMMERCE;
    }
}
