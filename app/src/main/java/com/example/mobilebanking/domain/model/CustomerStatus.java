package com.example.mobilebanking.domain.model;

/** Trạng thái hồ sơ khách hàng (Security and Data Model, B1): chờ eKYC hoặc đang hoạt động. */
public enum CustomerStatus {
    PENDING_KYC,
    ACTIVE
}
