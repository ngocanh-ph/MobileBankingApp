package com.example.mobilebanking.domain.model;

/** Phương thức xác thực đã dùng cho giao dịch (transactions.authMethod): Smart OTP, Smart OTP kèm khuôn mặt, hoặc cán bộ xác nhận tại quầy. */
public enum AuthMethod {
    OTP,
    OTP_FACE,
    /** Giao dịch do cán bộ thực hiện tại quầy (nạp tiền ban đầu, giải ngân), không qua OTP của khách. */
    OFFICER,
    /** Nạp tiền qua cổng thanh toán (VNPay): xác thực bởi cổng, chữ ký kết quả được kiểm tra. */
    GATEWAY
}
