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
 * Cán bộ mở khóa khách bị khóa vì nhập sai PIN/OTP quá ngưỡng (#65): status LOCKED về ACTIVE, đặt lại bộ đếm sai, ghi
 * audit UNLOCK_CUSTOMER (có lý do) và gửi SECURITY_ALERT cho khách. Chỉ cán bộ; khách không tự mở khóa được.
 */
public final class UnlockCustomerUseCase {

    public static final int MAX_REASON_LENGTH = 200;

    public enum Error { FORBIDDEN, NOT_FOUND, NOT_LOCKED, REASON_REQUIRED, REASON_TOO_LONG }

    /** Kết quả: hồ sơ sau khi mở khóa hoặc lỗi. */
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

    public UnlockCustomerUseCase(@NonNull CustomerRepository customers, @NonNull AuditLogRepository auditLog,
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
        if (current.getStatus() != CustomerStatus.LOCKED) {
            return new Result(null, Error.NOT_LOCKED);
        }
        String cleanReason = CustomerValidator.normalizeName(reason == null ? "" : reason);
        if (cleanReason.isEmpty()) {
            return new Result(null, Error.REASON_REQUIRED);
        }
        if (cleanReason.length() > MAX_REASON_LENGTH) {
            return new Result(null, Error.REASON_TOO_LONG);
        }
        if (!customers.unlock(customerUid)) {
            return new Result(null, Error.NOT_FOUND);
        }
        Map<String, String> before = new LinkedHashMap<>();
        before.put("status", CustomerStatus.LOCKED.name());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("status", CustomerStatus.ACTIVE.name());
        after.put("reason", cleanReason);
        audit.record(officer.getId(), AuditAction.UNLOCK_CUSTOMER, customerUid, before, after);
        try {
            notifier.alert(customerUid, "Tài khoản đã được mở khóa",
                    "Cán bộ vừa mở khóa tài khoản của bạn. Nếu bạn không yêu cầu, hãy liên hệ quầy giao dịch ngay.");
        } catch (RuntimeException ignored) {
            // cảnh báo lỗi không làm hỏng việc đã mở khóa
        }
        return new Result(current.withStatus(CustomerStatus.ACTIVE), null);
    }
}
