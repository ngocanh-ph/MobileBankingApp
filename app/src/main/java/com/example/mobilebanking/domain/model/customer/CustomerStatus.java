package com.example.mobilebanking.domain.model.customer;

/** Trạng thái hồ sơ khách hàng (Security and Data Model, B1): chờ eKYC hoặc đang hoạt động. */
public enum CustomerStatus {
    PENDING_KYC,
    ACTIVE,
    /** Bị khóa vì sai PIN/OTP quá ngưỡng; không đăng nhập và không giao dịch được cho tới khi cán bộ mở khóa. */
    LOCKED
}
