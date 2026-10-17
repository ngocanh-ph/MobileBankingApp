package com.example.mobilebanking.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.rules.AccountNumberRule;

import java.time.LocalDate;

/**
 * Tài khoản của khách hàng. Bất biến. {@code balance} là số tiền chính của loại tài khoản:
 * số dư khả dụng (CHECKING), tiền gốc gửi (SAVING), dư nợ gốc còn lại (MORTGAGE). Tiền là long (VND).
 * Các trường lãi suất, ngày đáo hạn, kỳ trả nợ chỉ có ở loại tương ứng, loại khác để null.
 * Hạn mức mỗi giao dịch / mỗi ngày và số đã dùng trong ngày nằm ngay trong tài khoản (xem Architecture mục 4).
 */
public final class Account {

    /** Hạn mức mặc định khi tạo tài khoản (theo Product Definition: 500 triệu/giao dịch, 1 tỷ/ngày). */
    public static final long DEFAULT_PER_TXN_LIMIT = 500_000_000L;
    public static final long DEFAULT_DAILY_LIMIT = 1_000_000_000L;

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
    private final AccountStatus status;
    private final long perTxnLimit;
    private final long dailyLimit;
    private final long dailyUsed;
    private final LocalDate dailyDate;
    private final LoanTerms loanTerms;
    private final String repayAccount;

    private Account(@NonNull String number, @NonNull String ownerUid, @NonNull AccountType type,
                    @NonNull String name, long balance, @Nullable Double annualRatePercent,
                    @Nullable Integer termMonths, @Nullable LocalDate maturityDate,
                    @Nullable LocalDate nextDueDate, @Nullable Long nextDueAmount,
                    @NonNull AccountStatus status, long perTxnLimit, long dailyLimit, long dailyUsed,
                    @Nullable LocalDate dailyDate, @Nullable LoanTerms loanTerms,
                    @Nullable String repayAccount) {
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
        this.status = status;
        this.perTxnLimit = perTxnLimit;
        this.dailyLimit = dailyLimit;
        this.dailyUsed = dailyUsed;
        this.dailyDate = dailyDate;
        this.loanTerms = loanTerms;
        this.repayAccount = repayAccount;
    }

    /** Tài khoản thanh toán với hạn mức mặc định, đang hoạt động, chưa dùng hạn mức ngày nào. */
    public static Account checking(@NonNull String number, @NonNull String ownerUid,
                                   @NonNull String name, long balance) {
        return checking(number, ownerUid, name, balance, AccountStatus.ACTIVE,
                DEFAULT_PER_TXN_LIMIT, DEFAULT_DAILY_LIMIT, 0, null);
    }

    /**
     * Tài khoản thanh toán với trạng thái và hạn mức tùy chỉnh (Customer tự đặt, không vượt policy).
     * {@code dailyUsed} chỉ có hiệu lực nếu {@code dailyDate} là hôm nay.
     */
    public static Account checking(@NonNull String number, @NonNull String ownerUid, @NonNull String name,
                                   long balance, @NonNull AccountStatus status, long perTxnLimit,
                                   long dailyLimit, long dailyUsed, @Nullable LocalDate dailyDate) {
        return new Account(number, ownerUid, AccountType.CHECKING, name, balance, null, null, null, null, null,
                status, perTxnLimit, dailyLimit, dailyUsed, dailyDate, null, null);
    }

    public static Account saving(@NonNull String number, @NonNull String ownerUid, @NonNull String name,
                                 long principal, double annualRatePercent, int termMonths,
                                 @NonNull LocalDate maturityDate) {
        return new Account(number, ownerUid, AccountType.SAVING, name, principal,
                annualRatePercent, termMonths, maturityDate, null, null,
                AccountStatus.ACTIVE, DEFAULT_PER_TXN_LIMIT, DEFAULT_DAILY_LIMIT, 0, null, null, null);
    }

    public static Account mortgage(@NonNull String number, @NonNull String ownerUid, @NonNull String name,
                                   long outstanding, double annualRatePercent,
                                   @NonNull LocalDate nextDueDate, long nextDueAmount) {
        return new Account(number, ownerUid, AccountType.MORTGAGE, name, outstanding,
                annualRatePercent, null, null, nextDueDate, nextDueAmount,
                AccountStatus.ACTIVE, DEFAULT_PER_TXN_LIMIT, DEFAULT_DAILY_LIMIT, 0, null, null, null);
    }

    /**
     * Khoản vay thế chấp do cán bộ lập: dư nợ ban đầu = số tiền vay, kèm điều khoản, tài khoản thanh toán dùng để
     * trả nợ và kỳ trả đầu tiên (ngày, số tiền).
     */
    public static Account mortgage(@NonNull String number, @NonNull String ownerUid, @NonNull String name,
                                   @NonNull LoanTerms terms, @NonNull String repayAccount,
                                   @NonNull LocalDate nextDueDate, long nextDueAmount) {
        return new Account(number, ownerUid, AccountType.MORTGAGE, name, terms.getPrincipal(),
                terms.getAnnualRatePercent(), null, null, nextDueDate, nextDueAmount,
                AccountStatus.ACTIVE, DEFAULT_PER_TXN_LIMIT, DEFAULT_DAILY_LIMIT, 0, null, terms, repayAccount);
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

    @NonNull
    public AccountStatus getStatus() {
        return status;
    }

    /** Điều khoản vay (chỉ MORTGAGE do cán bộ lập); null với loại khác hoặc khoản vay mẫu. */
    @Nullable
    public LoanTerms getLoanTerms() {
        return loanTerms;
    }

    /** Số tài khoản thanh toán dùng để trả nợ (chỉ MORTGAGE do cán bộ lập). */
    @Nullable
    public String getRepayAccount() {
        return repayAccount;
    }

    /** Hạn mức tối đa cho một giao dịch. */
    public long getPerTxnLimit() {
        return perTxnLimit;
    }

    /** Hạn mức tối đa trong một ngày. */
    public long getDailyLimit() {
        return dailyLimit;
    }

    /** Số đã dùng trong {@link #getDailyDate()} (giá trị lưu trong tài khoản, chưa quy đổi theo hôm nay). */
    public long getDailyUsed() {
        return dailyUsed;
    }

    @Nullable
    public LocalDate getDailyDate() {
        return dailyDate;
    }

    /**
     * Tài khoản sau khi trừ tiền chuyển đi: số dư giảm {@code amount + fee}, hạn mức ngày dùng thêm {@code amount}
     * (phí không tính vào hạn mức ngày). Nếu {@code dailyDate} khác hôm nay thì hạn mức ngày đã dùng tự đặt lại về 0
     * trước khi cộng.
     */
    @NonNull
    public Account afterDebit(long amount, long fee, @NonNull LocalDate today) {
        return copy(Math.subtractExact(balance, Math.addExact(amount, fee)),
                Math.addExact(getEffectiveDailyUsed(today), amount), today);
    }

    /** Tài khoản sau khi nhận tiền: số dư tăng {@code amount}; hạn mức ngày không đổi. */
    @NonNull
    public Account afterCredit(long amount) {
        return copy(Math.addExact(balance, amount), dailyUsed, dailyDate);
    }

    private Account copy(long newBalance, long newDailyUsed, @Nullable LocalDate newDailyDate) {
        return new Account(number, ownerUid, type, name, newBalance, annualRatePercent, termMonths, maturityDate,
                nextDueDate, nextDueAmount, status, perTxnLimit, dailyLimit, newDailyUsed, newDailyDate, loanTerms,
                repayAccount);
    }

    /** Số đã dùng trong ngày {@code today}: tự đặt lại về 0 khi {@code dailyDate} khác hôm nay. */
    public long getEffectiveDailyUsed(@NonNull LocalDate today) {
        return today.equals(dailyDate) ? dailyUsed : 0;
    }

    /** Hạn mức ngày còn lại của ngày {@code today}, không bao giờ âm. */
    public long getDailyRemaining(@NonNull LocalDate today) {
        return Math.max(0, dailyLimit - getEffectiveDailyUsed(today));
    }
}
