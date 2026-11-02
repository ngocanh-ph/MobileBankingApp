package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.banking.AccountNumberRule;

import java.util.Locale;

/** Người nhận đã chọn cho một lần chuyển tiền (từ danh bạ hoặc tài khoản mới đã tra cứu). Bất biến. */
public final class Recipient {

    private final String bankCode;
    private final String bankName;
    private final String accountNumber;
    private final String name;

    public Recipient(@NonNull String bankCode, @NonNull String bankName, @NonNull String accountNumber,
                     @NonNull String name) {
        this.bankCode = bankCode;
        this.bankName = bankName;
        this.accountNumber = accountNumber;
        this.name = name;
    }

    @NonNull
    public String getBankCode() {
        return bankCode;
    }

    @NonNull
    public String getBankName() {
        return bankName;
    }

    @NonNull
    public String getAccountNumber() {
        return accountNumber;
    }

    /** "3344 3453 34" (nhóm 4 chữ số). */
    @NonNull
    public String getFormattedNumber() {
        return AccountNumberRule.format(accountNumber);
    }

    @NonNull
    public String getName() {
        return name;
    }

    /** Chuyển nội bộ MAV (miễn phí, không giới hạn bởi trần liên ngân hàng). */
    public boolean isInternal() {
        return Bank.MAV_CODE.equals(bankCode);
    }

    /** Chữ cái đầu của từ cuối trong tên, làm avatar. */
    @NonNull
    public String getInitial() {
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            return "?";
        }
        int start = trimmed.lastIndexOf(' ') + 1;
        return trimmed.substring(start, start + 1).toUpperCase(Locale.ROOT);
    }
}
