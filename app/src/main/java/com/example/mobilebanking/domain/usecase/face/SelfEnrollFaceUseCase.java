package com.example.mobilebanking.domain.usecase.face;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.KycRepository;
import com.example.mobilebanking.domain.service.audit.AuditTrail;

import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Khách tự đăng ký khuôn mặt trên điện thoại của mình (Figma V3). Lần đầu (chưa có khuôn mặt) khách quét được ngay,
 * không cần cán bộ duyệt. Đã có khuôn mặt thì chỉ quét lại được khi cán bộ mở quyền quét lại
 * ({@link KycRecord#isEnrollmentOpen()}), để người chỉ biết mật khẩu không ghi đè được khuôn mặt của chủ tài khoản; lưu xong
 * quyền đóng lại. Giữ nguyên ảnh
 * CCCD do cán bộ chụp. Audit SELF_ENROLL_FACE chỉ có modelVersion và enrolledAt, không có vector hay ảnh.
 */
public final class SelfEnrollFaceUseCase {

    /** Trạng thái đăng ký khuôn mặt của khách, quyết định màn hiển thị. */
    public enum Status {
        /** Chưa có hồ sơ kyc của khách (khách cũ): hướng dẫn đến quầy để cán bộ tạo hồ sơ. */
        NOT_ALLOWED,
        /** Khách được quét: lần đầu chưa có khuôn mặt, hoặc cán bộ đã mở quyền quét lại. */
        OPEN,
        /** Đã có khuôn mặt và quyền quét lại đang đóng. */
        ENROLLED,
        /** Không đọc được hồ sơ (mất mạng). */
        UNAVAILABLE
    }

    private final KycRepository kyc;
    private final AuditTrail audit;
    private final Clock clock;

    public SelfEnrollFaceUseCase(@NonNull KycRepository kyc, @NonNull AuditLogRepository auditLog,
                                 @NonNull Clock clock) {
        this.kyc = kyc;
        this.audit = new AuditTrail(auditLog, clock);
        this.clock = clock;
    }

    @NonNull
    public Status status(@NonNull String uid) {
        try {
            return statusOf(kyc.find(uid));
        } catch (RuntimeException e) {
            return Status.UNAVAILABLE;
        }
    }

    /**
     * Lưu khuôn mặt vừa quét. false khi quyền đang đóng, hồ sơ không có hoặc ghi lỗi (khách quét lại được nếu quyền còn mở).
     */
    public boolean enroll(@NonNull String uid, @NonNull FaceCapture face) {
        Instant now = clock.instant();
        try {
            KycRecord current = kyc.find(uid);
            if (current == null || !canScan(current)) {
                return false;
            }
            kyc.save(current.withSelfEnrolledFace(face.getEmbedding(), face.getFaceJpegBase64(),
                    face.getModelVersion(), now));
        } catch (RuntimeException e) {
            return false;
        }
        Map<String, String> after = new LinkedHashMap<>();
        after.put("modelVersion", face.getModelVersion());
        after.put("enrolledAt", now.toString());
        try {
            audit.record(uid, AuditAction.SELF_ENROLL_FACE, uid, Collections.<String, String>emptyMap(), after);
        } catch (RuntimeException e) {
            // Khuôn mặt đã lưu; thiếu một dòng audit không làm khách phải quét lại
        }
        return true;
    }

    /** Quét được khi chưa có khuôn mặt (lần đầu) hoặc cán bộ đã mở quyền quét lại. */
    private static boolean canScan(@NonNull KycRecord record) {
        return !record.hasEmbedding() || record.isEnrollmentOpen();
    }

    @NonNull
    static Status statusOf(KycRecord record) {
        if (record == null) {
            return Status.NOT_ALLOWED;
        }
        return canScan(record) ? Status.OPEN : Status.ENROLLED;
    }
}
