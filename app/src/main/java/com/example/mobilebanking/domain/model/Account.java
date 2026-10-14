package com.example.mobilebanking.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.rules.AccountNumberRule;

import java.time.LocalDate;

/**
 * Tài khoản của khách hàng. Bất biến. {@code balance} là số tiền chính của loại tài khoản:
 * số dư khả dụng (CHECKING), tiền gốc gửi (SAVING), dư nợ gốc còn lại (MORTGAGE). Tiền là long (VND).
 * Các trường lãi suất, ngày đáo hạn, kỳ trả nợ chỉ có ở loại tương ứng, loại khác để null.
 */
public final class Account {

    private final String number;
    private final String ownerUid;
    private final AccountType type;
    private final String name;
    private final long balance;
    private final Double annualRatePercent;
    private final Integer termMonths;
    private final LocalDate maturityDate;
    private final LocalDate nextDueDate;
    private final Long nextDueAmount;

    private Account(@NonNull String number, @NonNull String ownerUid, @NonNull AccountType type,
                    @NonNull String name, long balance, @Nullable Double annualRatePercent,
                    @Nullable Integer termMonths, @Nullable LocalDate maturityDate,
                    @Nullable LocalDate nextDueDate, @Nullable Long nextDueAmount) {
        if (!AccountNumberRule.isValidInternal(number)) {
            throw new IllegalArgumentException("Số tài khoản nội bộ phải đúng 10 chữ số: " + number);
        }
        this.number = number;
        this.ownerUid = ownerUid;
        this.type = type;
        this.name = name;
        this.balance = balance;
        this.annualRatePercent = annualRatePercent;
        this.termMonths = termMonths;
        this.maturityDate = maturityDate;
        this.nextDueDate = nextDueDate;
        this.nextDueAmount = nextDueAmount;
    }

    public static Account checking(@NonNull String number, @NonNull String ownerUid,
                                   @NonNull String name, long balance) {
        return new Account(number, ownerUid, AccountType.CHECKING, name, balance, null, null, null, null, null);
    }

    public static Account saving(@NonNull String number, @NonNull String ownerUid, @NonNull String name,
                                 long principal, double annualRatePercent, int termMonths,
                                 @NonNull LocalDate maturityDate) {
        return new Account(number, ownerUid, AccountType.SAVING, name, principal,
                annualRatePercent, termMonths, maturityDate, null, null);
    }

    public static Account mortgage(@NonNull String number, @NonNull String ownerUid, @NonNull String name,
                                   long outstanding, double annualRatePercent,
                                   @NonNull LocalDate nextDueDate, long nextDueAmount) {
        return new Account(number, ownerUid, AccountType.MORTGAGE, name, outstanding,
                annualRatePercent, null, null, nextDueDate, nextDueAmount);
    }

    @NonNull
    public String getNumber() {
        return number;
    }

    /** Số tài khoản chia nhóm 4-4-2 để hiển thị: "3344 3453 34". */
    @NonNull
    public String getFormattedNumber() {
        return AccountNumberRule.format(number);
    }

    @NonNull
    public String getOwnerUid() {
        return ownerUid;
    }

    @NonNull
    public AccountType getType() {
        return type;
    }

    /** Tên gợi nhớ: "Thanh toán chính", "Tiết kiệm 6 tháng", "Vay thế chấp". */
    @NonNull
    public String getName() {
        return name;
    }

    public long getBalance() {
        return balance;
    }

    @Nullable
    public Double getAnnualRatePercent() {
        return annualRatePercent;
    }

    @Nullable
    public Integer getTermMonths() {
        return termMonths;
    }

    @Nullable
    public LocalDate getMaturityDate() {
        return maturityDate;
    }

    @Nullable
    public LocalDate getNextDueDate() {
        return nextDueDate;
    }

    @Nullable
    public Long getNextDueAmount() {
        return nextDueAmount;
    }
}
