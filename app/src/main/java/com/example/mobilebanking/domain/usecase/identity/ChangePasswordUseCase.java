package com.example.mobilebanking.domain.usecase.identity;

import com.example.mobilebanking.domain.repository.identity.CredentialStore;
import com.example.mobilebanking.domain.rules.identity.PasswordPolicy;
import com.example.mobilebanking.domain.rules.identity.AuditTrail;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;

import java.time.Clock;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Đổi mật khẩu: kiểm tra mật khẩu hiện tại, mật khẩu mới đạt {@link PasswordPolicy} và khác mật khẩu cũ rồi lưu băm có
 * salt và bỏ cờ "phải đổi". Cũng là bước BẮT BUỘC ở lần đăng nhập đầu của khách do cán bộ tạo (mật khẩu tạm đóng vai
 * mật khẩu hiện tại). Ghi audit log CHANGE_PASSWORD, tuyệt đối không ghi nội dung mật khẩu.
 */
public final class ChangePasswordUseCase {

    public enum Error { UNKNOWN_USER, WRONG_OLD_PASSWORD, WEAK_PASSWORD, SAME_AS_OLD }

    /** Kết quả: thành công (error null) hoặc lỗi kèm các điều kiện mật khẩu chưa đạt. */
    public static final class Result {
        private final Error error;
        private final Set<PasswordPolicy.Rule> unmet;

        Result(@Nullable Error error, @NonNull Set<PasswordPolicy.Rule> unmet) {
            this.error = error;
            this.unmet = unmet;
        }

        public boolean isSuccess() {
            return error == null;
        }

        @Nullable
        public Error getError() {
            return error;
        }

        @NonNull
        public Set<PasswordPolicy.Rule> getUnmet() {
            return unmet;
        }
    }

    private final CredentialStore credentials;
    private final AuditTrail audit;

    public ChangePasswordUseCase(@NonNull CredentialStore credentials, @NonNull AuditLogRepository auditLog,
                                 @NonNull Clock clock) {
        this.credentials = credentials;
        this.audit = new AuditTrail(auditLog, clock);
    }

    /** Khách có đang bị buộc đổi mật khẩu (mật khẩu tạm) không. */
    public boolean mustChange(@NonNull String userId) {
        return credentials.mustChangePassword(userId);
    }

    @NonNull
    public Result execute(@NonNull String userId, @NonNull String oldPassword, @NonNull String newPassword) {
        if (!credentials.hasCredentials(userId)) {
            return new Result(Error.UNKNOWN_USER, Collections.<PasswordPolicy.Rule>emptySet());
        }
        if (!credentials.verify(userId, oldPassword)) {
            return new Result(Error.WRONG_OLD_PASSWORD, Collections.<PasswordPolicy.Rule>emptySet());
        }
        Set<PasswordPolicy.Rule> unmet = PasswordPolicy.unmet(newPassword, oldPassword);
        if (!unmet.isEmpty()) {
            boolean onlySame = unmet.equals(EnumSet.of(PasswordPolicy.Rule.DIFFERENT_FROM_OLD));
            return new Result(onlySame ? Error.SAME_AS_OLD : Error.WEAK_PASSWORD, unmet);
        }
        boolean forced = credentials.mustChangePassword(userId);
        credentials.setPassword(userId, newPassword);
        Map<String, String> before = new LinkedHashMap<>();
        before.put("mustChangePassword", Boolean.toString(forced));
        Map<String, String> after = new LinkedHashMap<>();
        after.put("mustChangePassword", "false");
        audit.record(userId, AuditAction.CHANGE_PASSWORD, userId, before, after);
        return new Result(null, Collections.<PasswordPolicy.Rule>emptySet());
    }
}
