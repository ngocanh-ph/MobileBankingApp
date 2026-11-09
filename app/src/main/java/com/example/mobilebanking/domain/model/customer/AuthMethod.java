package com.example.mobilebanking.domain.model.customer;

/** Phương thức xác thực đã dùng cho giao dịch (transactions.authMethod): Smart OTP, Smart OTP kèm khuôn mặt, chỉ khuôn mặt (FaceID, giao dịch nhỏ), hoặc cán bộ xác nhận tại quầy. */
public enum AuthMethod {
    OTP,
    OTP_FACE,
    /**
     * Chỉ quét khuôn mặt (FaceID bật), không nhập Smart OTP. Chỉ hợp lệ cho giao dịch nhỏ: không vượt ngưỡng sinh trắc
     * từng lần, không vượt ngưỡng ngày và không phải thiết bị mới (giao dịch lớn luôn cần Smart OTP kèm mặt).
     */
    FACE,
    /** KHÔNG còn được ghi cho giao dịch mới (vòng 2 pha B bỏ vân tay thay khuôn mặt); giữ để đọc lịch sử cũ. */
    OTP_FINGERPRINT,
    /** Giao dịch do cán bộ thực hiện tại quầy (nạp tiền ban đầu, giải ngân), không qua OTP của khách. */
    OFFICER,
    /** Nạp tiền qua cổng thanh toán (VNPay): xác thực bởi cổng, chữ ký kết quả được kiểm tra. */
    GATEWAY,
    /** Hệ thống tự thực hiện theo quy tắc đã chốt (đáo hạn tiết kiệm khi khách mở app), không cần OTP. */
    SYSTEM
}
