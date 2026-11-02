package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Sao kê một tài khoản trong một kỳ: số dư đầu kỳ, số dư cuối kỳ, tổng thu, tổng chi và các dòng giao dịch (cũ trước).
 * Luôn có: số dư đầu + tổng thu - tổng chi = số dư cuối. Bất biến; tiền là long (VND).
 */
public final class Statement {

    /** Một dòng sao kê. {@code amount} luôn dương; chiều vào/ra ở {@code incoming}. */
    public static final class Line {
        private final Instant at;
        private final String description;
        private final long amount;
        private final boolean incoming;
        private final long balanceAfter;
        private final String refCode;

      public   Line(@NonNull Instant at, @NonNull String description, long amount, boolean incoming, long balanceAfter,
             @Nullable String refCode) {
            this.at = at;
            this.description = description;
            this.amount = amount;
            this.incoming = incoming;
            this.balanceAfter = balanceAfter;
            this.refCode = refCode;
        }

        @NonNull
        public Instant getAt() {
            return at;
        }

        @NonNull
        public String getDescription() {
            return description;
        }

        /** Số tiền của dòng (với dòng chi đã gồm phí). */
        public long getAmount() {
            return amount;
        }

        public boolean isIncoming() {
            return incoming;
        }

        /** Số dư tài khoản sau giao dịch này. */
        public long getBalanceAfter() {
            return balanceAfter;
        }

        @Nullable
        public String getRefCode() {
            return refCode;
        }
    }

    private final String accountNumber;
    private final LocalDate from;
    private final LocalDate to;
    private final long openingBalance;
    private final long closingBalance;
    private final long totalIncome;
    private final long totalExpense;
    private final List<Line> lines;

    public Statement(@NonNull String accountNumber, @NonNull LocalDate from, @NonNull LocalDate to, long openingBalance,
              long closingBalance, long totalIncome, long totalExpense, @NonNull List<Line> lines) {
        this.accountNumber = accountNumber;
        this.from = from;
        this.to = to;
        this.openingBalance = openingBalance;
        this.closingBalance = closingBalance;
        this.totalIncome = totalIncome;
        this.totalExpense = totalExpense;
        this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
    }

    @NonNull
    public String getAccountNumber() {
        return accountNumber;
    }

    /** Ngày đầu kỳ (gồm). */
    @NonNull
    public LocalDate getFrom() {
        return from;
    }

    /** Ngày cuối kỳ (gồm). */
    @NonNull
    public LocalDate getTo() {
        return to;
    }

    public long getOpeningBalance() {
        return openingBalance;
    }

    public long getClosingBalance() {
        return closingBalance;
    }

    public long getTotalIncome() {
        return totalIncome;
    }

    public long getTotalExpense() {
        return totalExpense;
    }

    @NonNull
    public List<Line> getLines() {
        return lines;
    }

    public int getTransactionCount() {
        return lines.size();
    }
}
