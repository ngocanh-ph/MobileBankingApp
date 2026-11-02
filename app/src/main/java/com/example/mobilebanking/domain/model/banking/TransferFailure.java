package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.identity.ValidationResult;

/** Lý do một giao dịch chuyển tiền thất bại. */
public enum TransferFailure {
    ACCOUNT_NOT_FOUND,
    ACCOUNT_NOT_ACTIVE,
    AMOUNT_INVALID,
    INSUFFICIENT_BALANCE,
    EXCEEDS_PER_TXN_LIMIT,
    EXCEEDS_DAILY_LIMIT,
    EXCEEDS_INTERBANK_LIMIT,
    SAME_ACCOUNT,
    RECIPIENT_NOT_FOUND,
    /** Tài khoản tiết kiệm hoặc khoản vay: không rút tiền mặt được (chỉ tài khoản thanh toán). */
    ACCOUNT_NOT_WITHDRAWABLE,
    /** Chưa xác nhận Smart OTP. */
    OTP_REQUIRED,
    /** BiometricRule yêu cầu xác thực khuôn mặt nhưng chưa có. */
    FACE_REQUIRED,
    /** Nhập sai mã Smart OTP quá số lần cho phép. */
    OTP_ATTEMPTS_EXCEEDED,
    /** Quét khuôn mặt không khớp hết số lần cho phép của giao dịch này. */
    FACE_VERIFY_FAILED,
    /** Hóa đơn, mặt hàng hoặc chuyến không tồn tại (tiện ích). */
    ITEM_NOT_FOUND,
    /** Hết hàng hoặc hết chỗ (tiện ích). */
    OUT_OF_STOCK,
    /** Hóa đơn đã được thanh toán trước đó (tiện ích). */
    ALREADY_PAID,
    /** Khoản vay không tồn tại hoặc không phải của khách (trả nợ). */
    LOAN_NOT_FOUND,
    /** Kỳ trả nợ không còn phải trả hoặc không phải kỳ chưa trả sớm nhất. */
    INSTALLMENT_NOT_PAYABLE,
    SYSTEM_ERROR,
    /**
     * Sổ cái không phản hồi (mất mạng, hết thời gian chờ): KHÔNG chắc giao dịch đã được ghi hay chưa, và không có dấu vết
     * FAILED nào được ghi. Thử lại phải dùng lại đúng txnId cũ (xem RetryableTxnId).
     */
    UNAVAILABLE;

    /** Đổi mã lỗi của TransferLimitRule sang lý do thất bại tương ứng. */
    @NonNull
    public static TransferFailure fromValidation(@NonNull ValidationResult.Code code) {
        switch (code) {
            case AMOUNT_NOT_POSITIVE:
                return AMOUNT_INVALID;
            case ACCOUNT_NOT_ACTIVE:
                return ACCOUNT_NOT_ACTIVE;
            case INSUFFICIENT_BALANCE:
                return INSUFFICIENT_BALANCE;
            case EXCEEDS_PER_TXN_LIMIT:
                return EXCEEDS_PER_TXN_LIMIT;
            case EXCEEDS_DAILY_LIMIT:
                return EXCEEDS_DAILY_LIMIT;
            case EXCEEDS_INTERBANK_LIMIT:
                return EXCEEDS_INTERBANK_LIMIT;
            case SAME_ACCOUNT:
                return SAME_ACCOUNT;
            default:
                throw new IllegalArgumentException("Không phải lỗi: " + code);
        }
    }
}
