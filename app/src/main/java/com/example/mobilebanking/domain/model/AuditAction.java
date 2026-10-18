package com.example.mobilebanking.domain.model;

/** Thao tác nhạy cảm của cán bộ phải ghi audit log (Security and Data Model, B7). */
public enum AuditAction {
    CREATE_CUSTOMER,
    ENROLL_KYC,
    CREATE_ACCOUNT,
    CREATE_LOAN,
    DEPOSIT,
    UPDATE_INTEREST_RATE,
    /** Thao tác của khách (Khối 8b): đổi mật khẩu (không bao giờ ghi mật khẩu), hạn mức, Smart OTP, thiết bị. */
    CHANGE_PASSWORD,
    UPDATE_LIMITS,
    /** Cán bộ sửa SĐT, email, địa chỉ của khách (kèm lý do). */
    EDIT_CUSTOMER,
    CHANGE_SMART_OTP_PIN,
    DEACTIVATE_SMART_OTP,
    REMOVE_DEVICE
}
