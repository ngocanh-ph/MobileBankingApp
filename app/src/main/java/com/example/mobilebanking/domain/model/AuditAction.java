package com.example.mobilebanking.domain.model;

/** Thao tác nhạy cảm của cán bộ phải ghi audit log (Security and Data Model, B7). */
public enum AuditAction {
    CREATE_CUSTOMER,
    ENROLL_KYC,
    CREATE_ACCOUNT,
    CREATE_LOAN,
    DEPOSIT,
    UPDATE_INTEREST_RATE
}
