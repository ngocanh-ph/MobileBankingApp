package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.model.KycRecord;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.KycRepository;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.domain.rules.RoleGuard;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cán bộ đăng ký lại khuôn mặt cho khách: ghi đè kyc/{uid} và ghi audit RE_ENROLL_FACE. Audit chỉ chứa modelVersion,
 * enrolledAt và lý do; KHÔNG chứa vector hay ảnh. Chỉ cán bộ; lý do bắt buộc.
 */
public final class ReEnrollFaceUseCase {

    public static final int MAX_REASON_LENGTH = 200;

    public enum Error { FORBIDDEN, NOT_FOUND, REASON_REQUIRED, REASON_TOO_LONG, INVALID_FACE, SERVICE_UNAVAILABLE }

    public static final class Result {
        @Nullable
        private final KycRecord record;
        @Nullable
        private final Error error;

        public Result(@Nullable KycRecord record, @Nullable Error error) {
            this.record = record;
            this.error = error;
        }

        public boolean isSuccess() {
            return record != null;
        }

        @Nullable
        public KycRecord getRecord() {
            return record;
        }

        @Nullable
        public Error getError() {
            return error;
        }
    }

    private final CustomerRepository customers;
    private final KycRepository kyc;
    private final AuditTrail audit;
    private final Clock clock;

    public ReEnrollFaceUseCase(@NonNull CustomerRepository customers, @NonNull KycRepository kyc,
                               @NonNull AuditLogRepository auditLog, @NonNull Clock clock) {
        this.customers = customers;
        this.kyc = kyc;
        this.audit = new AuditTrail(auditLog, clock);
        this.clock = clock;
    }

    /** Kiểm tra trước khi quét: cán bộ, khách tồn tại, lý do hợp lệ. Trả null nếu hợp lệ. */
    @Nullable
    public Error validate(@NonNull User officer, @NonNull String customerUid, @Nullable String reason) {
        if (!RoleGuard.canAccessOfficer(officer)) {
            return Error.FORBIDDEN;
        }
        if (customers.findByUid(customerUid) == null) {
            return Error.NOT_FOUND;
        }
        String clean = CustomerValidator.normalizeName(reason == null ? "" : reason);
        if (clean.isEmpty()) {
            return Error.REASON_REQUIRED;
        }
        return clean.length() > MAX_REASON_LENGTH ? Error.REASON_TOO_LONG : null;
    }

    /** Hồ sơ hiện tại để màn hiển thị "đã đăng ký ngày nào"; null nếu chưa có vector. */
    @Nullable
    public KycRecord current(@NonNull String customerUid) {
        try {
            KycRecord record = kyc.find(customerUid);
            return record != null && record.hasEmbedding() ? record : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Nullable
    private KycRecord findQuietly(@NonNull String customerUid) {
        try {
            return kyc.find(customerUid);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @NonNull
    public Result execute(@NonNull User officer, @NonNull String customerUid, @Nullable String reason,
                          @NonNull float[] embedding, @Nullable String faceJpegBase64, @NonNull String modelVersion) {
        Error invalid = validate(officer, customerUid, reason);
        if (invalid != null) {
            return new Result(null, invalid);
        }
        if (embedding.length == 0 || modelVersion.trim().isEmpty()) {
            return new Result(null, Error.INVALID_FACE);
        }
        String cleanReason = CustomerValidator.normalizeName(reason == null ? "" : reason);
        KycRecord previous = current(customerUid);
        Instant now = clock.instant();
        // Ghi lại cả hồ sơ nên phải mang theo ảnh CCCD đã lưu, nếu không đăng ký lại mặt sẽ làm mất ảnh giấy tờ
        KycRecord stored = findQuietly(customerUid);
        KycRecord saved = new KycRecord(customerUid, embedding, faceJpegBase64, modelVersion, officer.getId(), now,
                stored == null ? null : stored.getIdFrontBase64(), stored == null ? null : stored.getIdBackBase64());
        try {
            kyc.save(saved);
        } catch (RuntimeException e) {
            return new Result(null, Error.SERVICE_UNAVAILABLE);
        }
        Map<String, String> before = new LinkedHashMap<>();
        before.put("modelVersion", previous == null ? "" : previous.getModelVersion());
        before.put("enrolledAt", previous == null ? "" : previous.getEnrolledAt().toString());
        Map<String, String> after = new LinkedHashMap<>();
        after.put("modelVersion", modelVersion);
        after.put("enrolledAt", now.toString());
        after.put("reason", cleanReason);
        audit.record(officer.getId(), AuditAction.RE_ENROLL_FACE, customerUid, before, after);
        return new Result(saved, null);
    }
}
