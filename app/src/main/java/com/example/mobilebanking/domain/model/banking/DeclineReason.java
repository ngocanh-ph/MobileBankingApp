package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Lý do cổng từ chối khoản nạp, gom từ mã {@code vnp_ResponseCode} của VNPay để giao diện hiện thông báo tiếng Việt dễ
 * hiểu. Thuần Java, không phụ thuộc Android resource.
 */
public enum DeclineReason {
    SUSPICIOUS,
    NOT_REGISTERED,
    AUTH_FAILED,
    EXPIRED,
    ACCOUNT_LOCKED,
    WRONG_OTP,
    CANCELLED,
    INSUFFICIENT_FUNDS,
    LIMIT_EXCEEDED,
    BANK_MAINTENANCE,
    OTHER;

    /** Mã phản hồi VNPay sang lý do; mã lạ hoặc null là {@link #OTHER}. */
    @NonNull
    public static DeclineReason fromCode(@Nullable String code) {
        if (code == null) {
            return OTHER;
        }
        switch (code) {
            case "07":
                return SUSPICIOUS;
            case "09":
                return NOT_REGISTERED;
            case "10":
            case "79":
                return AUTH_FAILED;
            case "11":
                return EXPIRED;
            case "12":
                return ACCOUNT_LOCKED;
            case "13":
                return WRONG_OTP;
            case "24":
                return CANCELLED;
            case "51":
                return INSUFFICIENT_FUNDS;
            case "65":
                return LIMIT_EXCEEDED;
            case "75":
                return BANK_MAINTENANCE;
            default:
                return OTHER;
        }
    }
}
