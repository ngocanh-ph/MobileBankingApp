package com.example.mobilebanking.domain.model.account;

import androidx.annotation.NonNull;

/** Kết quả tra cứu tên chủ tài khoản người nhận (accountDirectory). */
public final class AccountLookup {

    private final String bankCode;
    private final String accountNumber;
    private final String ownerName;

    public AccountLookup(@NonNull String bankCode, @NonNull String accountNumber, @NonNull String ownerName) {
        this.bankCode = bankCode;
        this.accountNumber = accountNumber;
        this.ownerName = ownerName;
    }

    @NonNull
    public String getBankCode() {
        return bankCode;
    }

    @NonNull
    public String getAccountNumber() {
        return accountNumber;
    }

    /** Tên chủ tài khoản viết hoa không dấu như ngân hàng thật: "NGUYEN VAN NAM". */
    @NonNull
    public String getOwnerName() {
        return ownerName;
    }
}
