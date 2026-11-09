package com.example.mobilebanking.domain.usecase.customer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.customer.OfficerProfile;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.repository.OfficerProfileRepository;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.domain.rules.RoleGuard;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cán bộ tự sửa email và địa chỉ của mình (Figma: Hồ sơ của tôi). Họ tên, mã nhân viên, chi nhánh, số điện thoại do ngân
 * hàng quản lý nên không có tham số nào cho các trường đó. Mỗi lần sửa ghi audit OFFICER_SELF_EDIT (trước và sau) cùng một
 * batch với hồ sơ; Security Rules đối chiếu hai document.
 */
public final class OfficerSelfEditUseCase {

    public enum Error { FORBIDDEN, NOT_FOUND, INVALID_EMAIL, INVALID_ADDRESS, NO_CHANGE, SERVICE_UNAVAILABLE }

    /** Kết quả: hồ sơ mới hoặc lỗi. */
    public static final class Result {
        private final OfficerProfile profile;
        private final Error error;

        public Result(@Nullable OfficerProfile profile, @Nullable Error error) {
            this.profile = profile;
            this.error = error;
        }

        public boolean isSuccess() {
            return profile != null;
        }

        @Nullable
        public OfficerProfile getProfile() {
            return profile;
        }

        @Nullable
        public Error getError() {
            return error;
        }
    }

    private final OfficerProfileRepository profiles;
    private final Clock clock;

    public OfficerSelfEditUseCase(@NonNull OfficerProfileRepository profiles, @NonNull Clock clock) {
        this.profiles = profiles;
        this.clock = clock;
    }

    @NonNull
    public Result execute(@NonNull User officer, @Nullable String newEmail, @Nullable String newAddress) {
        if (!RoleGuard.canAccessOfficer(officer)) {
            return new Result(null, Error.FORBIDDEN);
        }
        String email = CustomerValidator.normalizeDigits(newEmail);
        if (email.isEmpty() || CustomerValidator.validateEmail(email) != null) {
            return new Result(null, Error.INVALID_EMAIL);
        }
        String address = CustomerValidator.normalizeName(newAddress);
        if (address.isEmpty() || CustomerValidator.validateAddress(address) != null) {
            return new Result(null, Error.INVALID_ADDRESS);
        }
        OfficerProfile current;
        try {
            current = profiles.find(officer.getId());
        } catch (RuntimeException e) {
            return new Result(null, Error.SERVICE_UNAVAILABLE);
        }
        if (current == null) {
            return new Result(null, Error.NOT_FOUND);
        }
        if (email.equals(current.getEmail()) && address.equals(current.getAddress())) {
            return new Result(null, Error.NO_CHANGE);
        }
        Map<String, String> before = new LinkedHashMap<>();
        before.put("email", current.getEmail());
        before.put("address", current.getAddress());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("email", email);
        after.put("address", address);
        AuditLog log = new AuditLog(SelfEditProfileUseCase.auditId(officer.getId(), before, after), officer.getId(),
                AuditAction.OFFICER_SELF_EDIT, officer.getId(), before, after, clock.instant());
        try {
            if (!profiles.updateContact(officer.getId(), email, address, log)) {
                return new Result(null, Error.NOT_FOUND);
            }
        } catch (RuntimeException e) {
            return new Result(null, Error.SERVICE_UNAVAILABLE);
        }
        return new Result(current.withContact(email, address), null);
    }
}
