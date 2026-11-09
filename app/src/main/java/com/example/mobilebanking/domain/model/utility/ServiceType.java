package com.example.mobilebanking.domain.model.utility;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.transaction.Transaction;

/**
 * Loại dịch vụ tiện ích (Security and Data Model, B5): điện, nước, nạp điện thoại, vé máy bay, vé phim, khách sạn,
 * đơn hàng thương mại điện tử. Mỗi loại ánh xạ sang loại giao dịch ghi vào lịch sử (BILL_PAYMENT, TOPUP hoặc CHECKOUT).
 */
public enum ServiceType {
    ELECTRICITY(Transaction.Type.BILL_PAYMENT),
    WATER(Transaction.Type.BILL_PAYMENT),
    PHONE_TOPUP(Transaction.Type.TOPUP),
    FLIGHT(Transaction.Type.CHECKOUT),
    MOVIE(Transaction.Type.CHECKOUT),
    HOTEL(Transaction.Type.CHECKOUT),
    ECOMMERCE(Transaction.Type.BILL_PAYMENT);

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

    /** Thanh toán đơn hàng sàn thương mại điện tử: nhập mã đơn, tra cứu rồi thanh toán (như hóa đơn). */
    public boolean isOrder() {
        return this == ECOMMERCE;
    }

    /** Có danh mục để chọn (vé máy bay, vé phim, khách sạn). */
    public boolean isCatalog() {
        return this == FLIGHT || this == MOVIE || this == HOTEL;
    }
}
