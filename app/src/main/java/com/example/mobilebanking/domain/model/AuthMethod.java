package com.example.mobilebanking.domain.model;

/** Phương thức xác thực đã dùng cho giao dịch (transactions.authMethod): Smart OTP, Smart OTP kèm khuôn mặt, hoặc cán bộ xác nhận tại quầy. */
public enum AuthMethod {
    OTP,
    OTP_FACE,
    /** Smart OTP kèm vân tay (BiometricPrompt thật) thay cho khuôn mặt khi BiometricRule yêu cầu sinh trắc. */
    OTP_FINGERPRINT,
    /** Giao dịch do cán bộ thực hiện tại quầy (nạp tiền ban đầu, giải ngân), không qua OTP của khách. */
    OFFICER,
    /** Nạp tiền qua cổng thanh toán (VNPay): xác thực bởi cổng, chữ ký kết quả được kiểm tra. */
    GATEWAY,
    /** Hệ thống tự thực hiện theo quy tắc đã chốt (đáo hạn tiết kiệm khi khách mở app), không cần OTP. */
    SYSTEM
}
