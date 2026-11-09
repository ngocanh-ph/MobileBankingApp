package com.example.mobilebanking.domain.usecase.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.rules.RoleGuard;
import com.example.mobilebanking.domain.service.audit.AuditTrail;
import com.example.mobilebanking.domain.service.transaction.TransactionService;

import java.time.Clock;

/**
 * Cán bộ nạp tiền mặt vào tài khoản thanh toán của khách tại quầy: khách đưa tiền mặt và CCCD, cán bộ đối chiếu rồi nạp
 * ngay. Không cần Smart OTP của khách và không có hạn mức (tiền chỉ đi vào, không rút ra). Mỗi lần nạp là một giao dịch
 * DEPOSIT qua {@link TransactionService#deposit} (cộng tiền, ghi lịch sử, thông báo cho khách) kèm audit DEPOSIT.
 *
 * <p>{@code txnId} do màn gọi sinh một lần cho mỗi lần nhập: bấm gửi lại cùng mã không cộng tiền lần hai.
 */
public final class CashDepositUseCase {

    /** Chặn số tiền vô lý để tránh tràn số; không phải hạn mức nghiệp vụ (100 tỷ đồng). */
    public static final long SANITY_MAX_AMOUNT = 100_000_000_000L;
    public static final String DESCRIPTION = "Nạp tiền mặt tại quầy";

    public enum Error { FORBIDDEN, ACCOUNT_NOT_FOUND, WRONG_TYPE, ACCOUNT_NOT_ACTIVE, INVALID_AMOUNT, AMOUNT_TOO_LARGE }

    /** Kết quả: giao dịch và tài khoản sau khi nạp, hoặc lỗi. */
    public static final class Result {
        private final Transaction transaction;
        private final Account account;
        private final Error error;

        Result(@Nullable Transaction transaction, @Nullable Account account, @Nullable Error error) {
            this.transaction = transaction;
            this.account = account;
            this.error = error;
        }

        public boolean isSuccess() {
            return transaction != null;
        }

        @Nullable
        public Transaction getTransaction() {
            return transaction;
        }

        /** Tài khoản sau khi cộng tiền (số dư mới). */
        @Nullable
        public Account getAccount() {
            return account;
        }

        @Nullable
        public Error getError() {
            return error;
        }
    }

    private final AccountRepository accounts;
    private final TransactionService transactions;
    private final AuditTrail audit;

    public CashDepositUseCase(@NonNull AccountRepository accounts, @NonNull TransactionService transactions,
                              @NonNull AuditLogRepository auditLog, @NonNull Clock clock) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.audit = new AuditTrail(auditLog, clock);
    }

    @NonNull
    public Result execute(@NonNull User officer, @NonNull String txnId, @NonNull String accountNumber, long amount) {
        if (!RoleGuard.canAccessOfficer(officer)) {
            return fail(Error.FORBIDDEN);
        }
        if (amount <= 0) {
            return fail(Error.INVALID_AMOUNT);
        }
        if (amount > SANITY_MAX_AMOUNT) {
            return fail(Error.AMOUNT_TOO_LARGE);
        }
        Account account = accounts.findAccountNow(accountNumber);
        if (account == null) {
            return fail(Error.ACCOUNT_NOT_FOUND);
        }
        if (account.getType() != AccountType.CHECKING) {
            return fail(Error.WRONG_TYPE);
        }
        if (account.getStatus() != AccountStatus.ACTIVE) {
            return fail(Error.ACCOUNT_NOT_ACTIVE);
        }
        Transaction deposit;
        try {
            deposit = transactions.deposit(txnId, accountNumber, amount, DESCRIPTION, AuthMethod.OFFICER);
        } catch (IllegalStateException e) {
            return fail(Error.ACCOUNT_NOT_ACTIVE);
        }
        audit.recordDeposit(officer.getId(), deposit);
        return new Result(deposit, accounts.findAccountNow(accountNumber), null);
    }

    private static Result fail(@NonNull Error error) {
        return new Result(null, null, error);
    }
}
