package com.example.mobilebanking.domain.model.banking;

/** Trạng thái tài khoản (Security and Data Model, B3). Chỉ ACTIVE mới được chuyển tiền đi. */
public enum AccountStatus {
    ACTIVE,
    FROZEN,
    CLOSED
}
