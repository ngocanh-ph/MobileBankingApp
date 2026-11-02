package com.example.mobilebanking.domain.usecase.officer;

import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.officer.Customer;
import com.example.mobilebanking.domain.model.officer.CustomerStatus;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;
import com.example.mobilebanking.domain.repository.officer.CustomerRepository;
import com.example.mobilebanking.domain.rules.officer.CustomerValidator;
import com.example.mobilebanking.domain.rules.identity.AuditTrail;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.banking.SecurityNotifier;
import com.example.mobilebanking.domain.rules.identity.RoleGuard;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cán bộ khóa tài khoản khách theo yêu cầu (mất điện thoại, nghi bị lộ...): status ACTIVE sang LOCKED, ghi audit
 * LOCK_CUSTOMER (có lý do) và gửi SECURITY_ALERT cho khách. Khách bị khóa không đăng nhập được, và Smart OTP từ chối nên
 * không xác thực được giao dịch nào. Mở lại bằng {@link UnlockCustomerUseCase}.
 */
public final class LockCustomerUseCase {

    public enum Error { FORBIDDEN, NOT_FOUND, ALREADY_LOCKED, NOT_ACTIVE, REASON_REQUIRED, REASON_TOO_LONG }

    /** Kết quả: hồ sơ sau khi khóa hoặc lỗi. */
    public static final class Result {
        private final Customer customer;
        private final Error error;

        public Result(@Nullable Customer customer, @Nullable Error error) {
            this.customer = customer;
            this.error = error;
        }

        public boolean isSuccess() {
            return customer != null;
        }

        @Nullable
        public Customer getCustomer() {
            return customer;
        }

        @Nullable
        public Error getError() {
            return error;
        }
    }

    private final CustomerRepository customers;
    private final AuditTrail audit;
    private final SecurityNotifier notifier;

    public LockCustomerUseCase(@NonNull CustomerRepository customers, @NonNull AuditLogRepository auditLog,
                               @NonNull Clock clock, @NonNull SecurityNotifier notifier) {
        this.customers = customers;
        this.audit = new AuditTrail(auditLog, clock);
        this.notifier = notifier;
    }

    @NonNull
    public Result execute(@NonNull User officer, @NonNull String customerUid, @Nullable String reason) {
        if (!RoleGuard.canAccessOfficer(officer)) {
            return new Result(null, Error.FORBIDDEN);
        }
        Customer current = customers.findByUid(customerUid);
        if (current == null) {
            return new Result(null, Error.NOT_FOUND);
        }
        if (current.getStatus() == CustomerStatus.LOCKED) {
            return new Result(null, Error.ALREADY_LOCKED);
        }
        if (current.getStatus() != CustomerStatus.ACTIVE) {
            return new Result(null, Error.NOT_ACTIVE);
        }
        String cleanReason = CustomerValidator.normalizeName(reason == null ? "" : reason);
        if (cleanReason.isEmpty()) {
            return new Result(null, Error.REASON_REQUIRED);
        }
        if (cleanReason.length() > UnlockCustomerUseCase.MAX_REASON_LENGTH) {
            return new Result(null, Error.REASON_TOO_LONG);
        }
        if (!customers.lock(customerUid)) {
            return new Result(null, Error.NOT_FOUND);
        }
        Map<String, String> before = new LinkedHashMap<>();
        before.put("status", CustomerStatus.ACTIVE.name());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("status", CustomerStatus.LOCKED.name());
        after.put("reason", cleanReason);
        audit.record(officer.getId(), AuditAction.LOCK_CUSTOMER, customerUid, before, after);
        try {
            notifier.alert(customerUid, "Tài khoản đã bị khóa",
                    "Cán bộ vừa khóa tài khoản của bạn. Vui lòng đến quầy giao dịch để được hỗ trợ.");
        } catch (RuntimeException ignored) {
            // cảnh báo lỗi không làm hỏng việc đã khóa
        }
        return new Result(current.withStatus(CustomerStatus.LOCKED), null);
    }
}
