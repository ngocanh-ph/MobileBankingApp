package com.example.mobilebanking.domain.model.service;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.banking.TransferFailure;

/** Nhà cung cấp từ chối tra cứu hoặc fulfill. {@link Reason} cho biết vì sao để giao diện báo đúng câu. */
public final class ProviderException extends RuntimeException {

    public enum Reason {
        /** Mã khách hàng, mặt hàng hoặc chuyến không tồn tại. */
        NOT_FOUND,
        /** Tham số sai định dạng (số điện thoại, mệnh giá, số lượng...). */
        INVALID_REQUEST,
        /** Hóa đơn đã thanh toán. */
        ALREADY_PAID,
        /** Hết hàng hoặc không đủ chỗ. */
        OUT_OF_STOCK
    }

    private final Reason reason;

    public ProviderException(@NonNull Reason reason) {
        super(reason.name());
        this.reason = reason;
    }

    @NonNull
    public Reason getReason() {
        return reason;
    }

    /** Lý do thất bại tương ứng của giao dịch thanh toán. */
    @NonNull
    public TransferFailure toFailure() {
        switch (reason) {
            case NOT_FOUND:
                return TransferFailure.ITEM_NOT_FOUND;
            case ALREADY_PAID:
                return TransferFailure.ALREADY_PAID;
            case OUT_OF_STOCK:
                return TransferFailure.OUT_OF_STOCK;
            default:
                return TransferFailure.AMOUNT_INVALID;
        }
    }
}
