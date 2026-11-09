package com.example.mobilebanking.domain.usecase.account;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.port.SecurityNotifier;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.domain.rules.RoleGuard;
import com.example.mobilebanking.domain.service.audit.AuditTrail;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cán bộ quản lý từng tài khoản của khách theo yêu cầu tại quầy: khóa hoặc mở khóa tài khoản thanh toán (ACTIVE và
 * FROZEN), đóng bất kỳ loại tài khoản nào (CLOSED). Mọi thao tác bắt buộc có lý do, ghi audit và gửi cảnh báo cho khách.
 *
 * <p>Đóng tài khoản chỉ khi không còn tiền hay nợ: thanh toán phải có số dư 0, không phải tài khoản thanh toán cuối cùng
 * của khách và không đang là tài khoản trả nợ của một khoản vay còn hiệu lực; sổ tiết kiệm phải hết gốc (đã tất toán);
 * khoản vay phải hết dư nợ. Tiền không bao giờ bị thay đổi ở đây, nên không cần Smart OTP của khách.
 */
public final class ManageAccountUseCase {

    public static final int MAX_REASON_LENGTH = 200;

    public enum Error {
        FORBIDDEN, NOT_FOUND, REASON_REQUIRED, REASON_TOO_LONG,
        /** Chỉ tài khoản thanh toán mới khóa/mở khóa được. */
        WRONG_TYPE,
        ALREADY_FROZEN, NOT_FROZEN, ALREADY_CLOSED,
        /** Còn số dư (thanh toán) hoặc còn gốc (tiết kiệm). */
        HAS_BALANCE,
        /** Khoản vay còn dư nợ. */
        HAS_DEBT,
        /** Tài khoản thanh toán cuối cùng còn hiệu lực của khách. */
        SOLE_PAYMENT_ACCOUNT,
        /** Đang là tài khoản trả nợ của một khoản vay còn hiệu lực. */
        USED_FOR_LOAN_REPAYMENT
    }

    /** Kết quả: tài khoản sau thao tác hoặc lỗi. */
    public static final class Result {
        private final Account account;
        private final Error error;

        public Result(@Nullable Account account, @Nullable Error error) {
            this.account = account;
            this.error = error;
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
    }

    private final AccountRepository accounts;
    private final AuditTrail audit;
    private final SecurityNotifier notifier;

    public ManageAccountUseCase(@NonNull AccountRepository accounts, @NonNull AuditLogRepository auditLog,
                                @NonNull Clock clock, @NonNull SecurityNotifier notifier) {
        this.accounts = accounts;
        this.audit = new AuditTrail(auditLog, clock);
        this.notifier = notifier;
    }

    @NonNull
    public Result freeze(@NonNull User officer, @NonNull String accountNumber, @Nullable String reason) {
        Result pre = precheck(officer, accountNumber);
        if (pre.error != null) {
            return pre;
        }
        Account account = pre.account;
        if (account.getType() != AccountType.CHECKING) {
            return fail(Error.WRONG_TYPE);
        }
        if (account.getStatus() == AccountStatus.CLOSED) {
            return fail(Error.ALREADY_CLOSED);
        }
        if (account.getStatus() == AccountStatus.FROZEN) {
            return fail(Error.ALREADY_FROZEN);
        }
        return change(officer, account, AccountStatus.FROZEN, AuditAction.LOCK_ACCOUNT, reason,
                "Tài khoản đã bị khóa",
                "Cán bộ vừa khóa tài khoản thanh toán %s theo yêu cầu. Vui lòng đến quầy giao dịch để được hỗ trợ.");
    }

    @NonNull
    public Result unfreeze(@NonNull User officer, @NonNull String accountNumber, @Nullable String reason) {
        Result pre = precheck(officer, accountNumber);
        if (pre.error != null) {
            return pre;
        }
        Account account = pre.account;
        if (account.getType() != AccountType.CHECKING) {
            return fail(Error.WRONG_TYPE);
        }
        if (account.getStatus() == AccountStatus.CLOSED) {
            return fail(Error.ALREADY_CLOSED);
        }
        if (account.getStatus() != AccountStatus.FROZEN) {
            return fail(Error.NOT_FROZEN);
        }
        return change(officer, account, AccountStatus.ACTIVE, AuditAction.UNLOCK_ACCOUNT, reason,
                "Tài khoản đã được mở khóa",
                "Tài khoản thanh toán %s đã được cán bộ mở khóa. Bạn có thể giao dịch bình thường.");
    }

    @NonNull
    public Result close(@NonNull User officer, @NonNull String accountNumber, @Nullable String reason) {
        Result pre = precheck(officer, accountNumber);
        if (pre.error != null) {
            return pre;
        }
        Account account = pre.account;
        if (account.getStatus() == AccountStatus.CLOSED) {
            return fail(Error.ALREADY_CLOSED);
        }
        Error blocker = closeBlocker(account);
        if (blocker != null) {
            return fail(blocker);
        }
        return change(officer, account, AccountStatus.CLOSED, AuditAction.CLOSE_ACCOUNT, reason,
                "Tài khoản đã được đóng",
                "Tài khoản %s đã được đóng theo yêu cầu của bạn tại quầy.");
    }

    /**
     * Lý do chưa đóng được tài khoản này, null nếu đóng được. Màn quản lý dùng để tắt nút đóng và giải thích trước khi
     * cán bộ bấm; {@link #close} kiểm lại ở phía máy chủ.
     */
    @Nullable
    public Error closeBlocker(@NonNull Account account) {
        if (account.getStatus() == AccountStatus.CLOSED) {
            return Error.ALREADY_CLOSED;
        }
        switch (account.getType()) {
            case CHECKING:
                if (account.getBalance() != 0) {
                    return Error.HAS_BALANCE;
                }
                int otherLive = 0;
                for (Account other : accounts.findAccountsByOwner(account.getOwnerUid())) {
                    if (other.getNumber().equals(account.getNumber()) || other.getStatus() == AccountStatus.CLOSED) {
                        continue;
                    }
                    if (other.getType() == AccountType.CHECKING) {
                        otherLive++;
                    } else if (other.getType() == AccountType.MORTGAGE
                            && account.getNumber().equals(other.getRepayAccount())) {
                        return Error.USED_FOR_LOAN_REPAYMENT;
                    }
                }
                return otherLive == 0 ? Error.SOLE_PAYMENT_ACCOUNT : null;
            case SAVING:
                return account.getBalance() != 0 ? Error.HAS_BALANCE : null;
            default:
                return account.getBalance() != 0 ? Error.HAS_DEBT : null;
        }
    }

    // ---- nội bộ ----

    private Result precheck(@NonNull User officer, @NonNull String accountNumber) {
        if (!RoleGuard.canAccessOfficer(officer)) {
            return fail(Error.FORBIDDEN);
        }
        Account account = accounts.findAccountNow(accountNumber);
        return account == null ? fail(Error.NOT_FOUND) : new Result(account, null);
    }

    private Result change(@NonNull User officer, @NonNull Account account, @NonNull AccountStatus target,
                          @NonNull AuditAction action, @Nullable String reason, @NonNull String alertTitle,
                          @NonNull String alertBodyFormat) {
        String cleanReason = CustomerValidator.normalizeName(reason == null ? "" : reason);
        if (cleanReason.isEmpty()) {
            return fail(Error.REASON_REQUIRED);
        }
        if (cleanReason.length() > MAX_REASON_LENGTH) {
            return fail(Error.REASON_TOO_LONG);
        }
        if (!accounts.updateStatus(account.getNumber(), target)) {
            return fail(Error.NOT_FOUND);
        }
        Map<String, String> before = new LinkedHashMap<>();
        before.put("account", account.getNumber());
        before.put("status", account.getStatus().name());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("account", account.getNumber());
        after.put("status", target.name());
        after.put("reason", cleanReason);
        audit.record(officer.getId(), action, account.getOwnerUid(), before, after);
        try {
            notifier.alert(account.getOwnerUid(), alertTitle,
                    String.format(alertBodyFormat, account.getFormattedNumber()));
        } catch (RuntimeException ignored) {
            // cảnh báo lỗi không làm hỏng thao tác đã ghi
        }
        return new Result(account.withStatus(target), null);
    }

    private static Result fail(@NonNull Error error) {
        return new Result(null, error);
    }
}
