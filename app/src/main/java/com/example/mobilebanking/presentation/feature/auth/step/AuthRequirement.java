package com.example.mobilebanking.presentation.feature.auth.step;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.BiometricRule;

import java.util.Set;

/** Phương thức xác thực phải dùng cho một giao dịch: chỉ Smart OTP hay thêm sinh trắc học (theo BiometricRule). */
public final class AuthRequirement {

    public final boolean biometric;
    @NonNull
    public final Set<BiometricRule.Reason> reasons;
    public final long perTxnThreshold;
    public final long dailyThreshold;
    /** Khách đã bật FaceID: giao dịch nhỏ xác nhận bằng khuôn mặt thay cho Smart OTP (vẫn có thể chọn Smart OTP). */
    public final boolean faceId;

    public AuthRequirement(@NonNull Set<BiometricRule.Reason> reasons, long perTxnThreshold, long dailyThreshold) {
        this(reasons, perTxnThreshold, dailyThreshold, false);
    }

    public AuthRequirement(@NonNull Set<BiometricRule.Reason> reasons, long perTxnThreshold, long dailyThreshold,
                           boolean faceId) {
        this.faceId = faceId;
        this.biometric = !reasons.isEmpty();
        this.reasons = reasons;
        this.perTxnThreshold = perTxnThreshold;
        this.dailyThreshold = dailyThreshold;
    }

    /** Bước đầu tiên là quét mặt: giao dịch lớn (bắt buộc) hoặc khách bật FaceID. */
    public boolean startsWithFace() {
        return biometric || faceId;
    }

    /** Chỉ quét mặt là đủ (không cần Smart OTP): FaceID bật và giao dịch không vượt ngưỡng sinh trắc. */
    public boolean faceSufficient() {
        return faceId && !biometric;
    }
}
