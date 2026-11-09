package com.example.mobilebanking.domain.model.account;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.util.Locale;

/**
 * Người nhận trong danh bạ (users/{uid}/beneficiaries/{id}). Tên là tên chủ tài khoản đã xác minh lúc lưu.
 * {@code lastUsedAt} dùng để xếp mục "Gần đây".
 */
public final class Beneficiary {

    private final String id;
    private final String bankCode;
    private final String accountNumber;
    private final String name;
    private final Instant lastUsedAt;
    private final String alias;

    public Beneficiary(@NonNull String id, @NonNull String bankCode, @NonNull String accountNumber,
                       @NonNull String name, @NonNull Instant lastUsedAt) {
        this(id, bankCode, accountNumber, name, lastUsedAt, "");
    }

    /** {@code alias} là tên gợi nhớ do khách đặt (không bắt buộc, "" nếu không có). */
    public Beneficiary(@NonNull String id, @NonNull String bankCode, @NonNull String accountNumber,
                       @NonNull String name, @NonNull Instant lastUsedAt, @NonNull String alias) {
        this.alias = alias.trim();
        this.id = id;
        this.bankCode = bankCode;
        this.accountNumber = accountNumber;
        this.name = name;
        this.lastUsedAt = lastUsedAt;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getBankCode() {
        return bankCode;
    }

    @NonNull
    public String getAccountNumber() {
        return accountNumber;
    }

    @NonNull
    public String getName() {
        return name;
    }

    /** Tên gợi nhớ, "" nếu không đặt. */
    @NonNull
    public String getAlias() {
        return alias;
    }

    /** Tên hiển thị: tên gợi nhớ nếu có, không thì tên chủ tài khoản. */
    @NonNull
    public String getLabel() {
        return alias.isEmpty() ? name : alias;
    }

    @NonNull
    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    /** Chữ cái đầu của tên gọi (từ cuối) làm avatar: "Trần Minh Khoa" thành "K". */
    @NonNull
    public String getInitial() {
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            return "?";
        }
        return trimmed.substring(trimmed.lastIndexOf(' ') + 1, trimmed.lastIndexOf(' ') + 2)
                .toUpperCase(Locale.ROOT);
    }

    /** Tên gọi ngắn (từ cuối của tên): "Trần Minh Khoa" thành "Khoa". */
    @NonNull
    public String getShortName() {
        String trimmed = name.trim();
        return trimmed.substring(trimmed.lastIndexOf(' ') + 1);
    }

    /** Hai người nhận trùng nhau khi cùng ngân hàng và số tài khoản. */
    public boolean isSameAccount(@NonNull String otherBankCode, @NonNull String otherAccountNumber) {
        return bankCode.equals(otherBankCode) && accountNumber.equals(otherAccountNumber);
    }
}
