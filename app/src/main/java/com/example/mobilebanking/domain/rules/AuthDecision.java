package com.example.mobilebanking.domain.rules;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.customer.AuthMethod;

/**
 * Quyết định phương thức xác thực của một giao dịch của khách từ hai bước đã làm (Smart OTP, quét mặt) và việc
 * {@link BiometricRule} có bắt buộc sinh trắc hay không. Thuần Java, dùng chung cho mọi use case có tiền.
 * <ul>
 *   <li>Giao dịch lớn (needFace): bắt buộc cả Smart OTP lẫn quét mặt, ghi {@link AuthMethod#OTP_FACE}.</li>
 *   <li>Giao dịch nhỏ: Smart OTP (kèm mặt nếu khách đã quét) hoặc CHỈ quét mặt khi bật FaceID, ghi
 *       {@link AuthMethod#FACE}.</li>
 * </ul>
 * Thứ tự kiểm giữ như cũ: thiếu cả hai báo thiếu OTP; đã có OTP mà thiếu mặt khi bắt buộc báo thiếu mặt.
 */
public final class AuthDecision {

    /** Lý do chưa đủ điều kiện xác thực. */
    public enum Missing { OTP, FACE }

    @Nullable
    private final AuthMethod method;
    @Nullable
    private final Missing missing;

    private AuthDecision(@Nullable AuthMethod method, @Nullable Missing missing) {
        this.method = method;
        this.missing = missing;
    }

    @NonNull
    public static AuthDecision decide(boolean needFace, boolean otpVerified, boolean faceVerified) {
        if (needFace) {
            if (!otpVerified) {
                return new AuthDecision(null, Missing.OTP);
            }
            if (!faceVerified) {
                return new AuthDecision(null, Missing.FACE);
            }
            return new AuthDecision(AuthMethod.OTP_FACE, null);
        }
        if (otpVerified) {
            return new AuthDecision(faceVerified ? AuthMethod.OTP_FACE : AuthMethod.OTP, null);
        }
        if (faceVerified) {
            return new AuthDecision(AuthMethod.FACE, null);
        }
        return new AuthDecision(null, Missing.OTP);
    }

    public boolean isAuthenticated() {
        return method != null;
    }

    /** Phương thức đã dùng; null khi chưa đủ điều kiện. */
    @Nullable
    public AuthMethod getMethod() {
        return method;
    }

    /** Bước còn thiếu; null khi đã đủ. */
    @Nullable
    public Missing getMissing() {
        return missing;
    }

    /**
     * Phương thức để ghi vào giao dịch THẤT BẠI (chưa đủ xác thực): lấy theo những gì khách đã làm, mặc định OTP.
     */
    @NonNull
    public static AuthMethod forRecording(boolean needFace, boolean otpVerified, boolean faceVerified) {
        AuthDecision decision = decide(needFace, otpVerified, faceVerified);
        if (decision.method != null) {
            return decision.method;
        }
        return needFace || faceVerified ? AuthMethod.OTP_FACE : AuthMethod.OTP;
    }
}
