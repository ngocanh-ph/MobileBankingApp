package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.domain.rules.ValidationError;

import java.time.Clock;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Màn "Sửa thông tin khách" của cán bộ (đề bài: dữ liệu cá nhân chỉ Officer được sửa, khách chỉ đọc). Use case chỉ
 * đổi email và địa chỉ; mỗi thay đổi ghi audit log UPDATE_PROFILE với actor là cán bộ, target là khách. Hàm
 * {@link #execute} cố ý không nhận tham số nào khác, nên họ tên, CCCD, ngày sinh, số điện thoại không bị đụng tới.
 * Khách KHÔNG gọi use case này.
 */
public final class UpdateProfileUseCase {

    /** Các trường cán bộ được sửa qua use case này. */
    public enum EditableField { EMAIL, ADDRESS }

    public static final List<EditableField> EDITABLE_FIELDS =
            Collections.unmodifiableList(Arrays.asList(EditableField.EMAIL, EditableField.ADDRESS));

    public enum Error { NOT_FOUND, INVALID_EMAIL, INVALID_ADDRESS, NO_CHANGE }

    /** Kết quả: hồ sơ mới hoặc lỗi. */
    public static final class Result {
        private final Customer customer;
        private final Error error;
        private final ValidationError detail;

        Result(@Nullable Customer customer, @Nullable Error error, @Nullable ValidationError detail) {
            this.customer = customer;
            this.error = error;
            this.detail = detail;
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

        @Nullable
        public ValidationError getDetail() {
            return detail;
        }
    }

    private final CustomerRepository customers;
    private final AuditTrail audit;

    public UpdateProfileUseCase(@NonNull CustomerRepository customers, @NonNull AuditLogRepository auditLog,
                                @NonNull Clock clock) {
        this.customers = customers;
        this.audit = new AuditTrail(auditLog, clock);
    }

    @NonNull
    public Result execute(@NonNull String officerUid, @NonNull String customerUid, @Nullable String newEmail,
                          @Nullable String newAddress) {
        Customer current = customers.findByUid(customerUid);
        if (current == null) {
            return new Result(null, Error.NOT_FOUND, null);
        }
        ValidationError emailError = CustomerValidator.validateEmail(newEmail);
        if (emailError != null) {
            return new Result(null, Error.INVALID_EMAIL, emailError);
        }
        ValidationError addressError = CustomerValidator.validateAddress(newAddress);
        if (addressError != null) {
            return new Result(null, Error.INVALID_ADDRESS, addressError);
        }
        String email = newEmail == null ? "" : newEmail.trim();
        String address = CustomerValidator.normalizeName(newAddress == null ? "" : newAddress);
        if (email.equals(current.getEmail()) && address.equals(current.getAddress())) {
            return new Result(null, Error.NO_CHANGE, null);
        }
        if (!customers.updateContact(customerUid, email, address)) {
            return new Result(null, Error.NOT_FOUND, null);
        }
        Map<String, String> before = new LinkedHashMap<>();
        before.put("email", current.getEmail());
        before.put("address", current.getAddress());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("email", email);
        after.put("address", address);
        audit.record(officerUid, AuditAction.UPDATE_PROFILE, customerUid, before, after);
        return new Result(current.withContact(email, address), null, null);
    }
}
