package com.example.mobilebanking.transfer.domain;

/**
 * Điểm chèn lỗi để demo màn Thất bại: khi trả true, giao dịch kế tiếp thất bại với lỗi hệ thống và không trừ tiền.
 * Bản release luôn trả false.
 */
public interface TransferFaultInjector {

    boolean shouldFailTransfer();
}
