package com.example.mobilebanking.domain.usecase.identity;

import com.example.mobilebanking.domain.model.identity.KycRecord;
import com.example.mobilebanking.domain.repository.identity.KycRepository;
import com.example.mobilebanking.domain.rules.identity.FaceMatcher;
import com.example.mobilebanking.domain.rules.identity.AuditTrail;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;

import java.time.Clock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Xác thực khuôn mặt của khách cho giao dịch lớn: so vector vừa quét với kyc/{uid} và ghi audit khi hết lượt. KHÔNG nhận
 * và KHÔNG lưu ảnh lúc verify; vector chỉ sống trong bộ nhớ trong lúc so.
 */
public final class FaceVerifyUseCase {

    private final KycRepository kyc;
    private final AuditTrail audit;

    public FaceVerifyUseCase(@NonNull KycRepository kyc, @NonNull AuditLogRepository auditLog, @NonNull Clock clock) {
        this.kyc = kyc;
        this.audit = new AuditTrail(auditLog, clock);
    }

    /** Khách đã có hồ sơ khuôn mặt dùng được chưa (để hiện màn "Chưa đăng ký" trước khi bật camera). */
    public boolean isEnrolled(@NonNull String uid) {
        try {
            KycRecord record = kyc.find(uid);
            return record != null && record.hasEmbedding();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** So khớp; lỗi đọc hồ sơ (mất mạng) coi như không khớp, không bao giờ coi là khớp. */
    @NonNull
    public FaceMatcher.Outcome check(@NonNull String uid, @NonNull float[] probe, @NonNull String modelVersion,
                                     double threshold) {
        try {
            return FaceMatcher.match(kyc.find(uid), probe, modelVersion, threshold).outcome;
        } catch (RuntimeException e) {
            return FaceMatcher.Outcome.MISMATCH;
        }
    }

    /** Ghi FACE_VERIFY_FAILED khi hết lượt quét cho giao dịch {@code txnId}. */
    public void recordExhausted(@NonNull String uid, @Nullable String txnId, int attempts) {
        Map<String, String> after = new LinkedHashMap<>();
        after.put("txnId", txnId == null ? "" : txnId);
        after.put("attempts", Integer.toString(attempts));
        audit.record(uid, AuditAction.FACE_VERIFY_FAILED, uid, Collections.<String, String>emptyMap(), after);
    }
}
