package com.example.mobilebanking.domain.model.service;

import androidx.annotation.NonNull;

/** Thông tin thụ hưởng đọc từ mã VietQR: mã BIN ngân hàng, số tài khoản, số tiền (0 nếu QR không ghi) và nội dung. */
public final class QrPayload {

    private final String bin;
    private final String accountNumber;
    private final long amount;
    private final String note;

    public QrPayload(@NonNull String bin, @NonNull String accountNumber, long amount, @NonNull String note) {
        this.bin = bin;
        this.accountNumber = accountNumber;
        this.amount = amount;
        this.note = note;
    }

    @NonNull
    public String getBin() {
        return bin;
    }

    @NonNull
    public String getAccountNumber() {
        return accountNumber;
    }

    /** Số tiền theo mã QR, 0 nếu mã không kèm số tiền (khách tự nhập). */
    public long getAmount() {
        return amount;
    }

    @NonNull
    public String getNote() {
        return note;
    }
}
