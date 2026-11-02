package com.example.mobilebanking.loan.domain;

/** Trạng thái con của khoản vay thế chấp (Security and Data Model, B3): đang trả đúng hạn, có kỳ quá hạn, đã trả hết. */
public enum LoanStatus {
    CURRENT,
    OVERDUE,
    PAID_OFF
}
