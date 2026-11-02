package com.example.mobilebanking.domain.usecase.identity;

import com.example.mobilebanking.domain.rules.identity.AuditTrail;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountType;
import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;
import com.example.mobilebanking.domain.repository.banking.LedgerUnavailableException;
import com.example.mobilebanking.domain.repository.banking.TransferLedger;
import com.example.mobilebanking.domain.rules.banking.LimitPolicy;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Khách đặt hạn mức mỗi giao dịch và mỗi ngày cho một tài khoản thanh toán của mình. Cần Smart OTP (thiếu thì từ chối,
 * không đổi gì); hạn mức phải đạt {@link LimitPolicy}. Có hiệu lực ngay vì {@code TransferLimitRule} đọc hạn mức từ
 * chính tài khoản. Ghi audit log UPDATE_LIMITS.
 */
public final class UpdateLimitsUseCase {

    public enum Error { OTP_REQUIRED, NOT_FOUND, NOT_CHECKING_ACCOUNT, INVALID_LIMIT, SERVICE_UNAVAILABLE }

    /** Kết quả: tài khoản đã cập nhật, hoặc lỗi (kèm lỗi hạn mức cụ thể khi INVALID_LIMIT). */
    public static final class Result {
        private final Account account;
        private final Error error;
        private final LimitPolicy.Error limitError;

        Result(@Nullable Account account, @Nullable Error error, @Nullable LimitPolicy.Error limitError) {
            this.account = account;
            this.error = error;
            this.limitError = limitError;
        }

        public boolean isSuccess() {
            return account != null;
        }

        @Nullable
        public Account getAccount() {
            return account;
        }

        @Nullable
        public Error getError() {
            return error;
        }

        @Nullable
        public LimitPolicy.Error getLimitError() {
            return limitError;
        }
    }

    private final TransferLedger ledger;
    private final AuditTrail audit;

    public UpdateLimitsUseCase(@NonNull TransferLedger ledger, @NonNull AuditLogRepository auditLog,
                               @NonNull Clock clock) {
        this.ledger = ledger;
        this.audit = new AuditTrail(auditLog, clock);
    }

    @NonNull
    public Result execute(@NonNull String ownerUid, @NonNull String accountNumber, long perTxnLimit, long dailyLimit,
                          @NonNull Policy policy, boolean otpVerified) {
        if (!otpVerified) {
            return new Result(null, Error.OTP_REQUIRED, null);
        }
        try {
            return apply(ownerUid, accountNumber, perTxnLimit, dailyLimit, policy);
        } catch (LedgerUnavailableException e) {
            return new Result(null, Error.SERVICE_UNAVAILABLE, null);
        }
    }

    private Result apply(String ownerUid, String accountNumber, long perTxnLimit, long dailyLimit, Policy policy) {
        return ledger.atomically(() -> {
            Account account = ledger.findAccount(accountNumber);
            if (account == null || !account.getOwnerUid().equals(ownerUid)) {
                return new Result(null, Error.NOT_FOUND, null);
            }
            if (account.getType() != AccountType.CHECKING) {
                return new Result(null, Error.NOT_CHECKING_ACCOUNT, null);
            }
            LimitPolicy.Error invalid = LimitPolicy.validate(perTxnLimit, dailyLimit, policy);
            if (invalid != null) {
                return new Result(null, Error.INVALID_LIMIT, invalid);
            }
            Account updated = account.withLimits(perTxnLimit, dailyLimit);
            ledger.saveAccount(updated);
            Map<String, String> before = new LinkedHashMap<>();
            before.put("perTxnLimit", Long.toString(account.getPerTxnLimit()));
            before.put("dailyLimit", Long.toString(account.getDailyLimit()));
            Map<String, String> after = new LinkedHashMap<>();
            after.put("perTxnLimit", Long.toString(perTxnLimit));
            after.put("dailyLimit", Long.toString(dailyLimit));
            audit.record(ownerUid, AuditAction.UPDATE_LIMITS, accountNumber, before, after);
            return new Result(updated, null, null);
        });
    }
}
