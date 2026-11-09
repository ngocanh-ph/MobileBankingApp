package com.example.mobilebanking.presentation.feature.auth.step;

import android.content.Context;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.domain.service.face.FaceAttempts;
import com.example.mobilebanking.presentation.common.util.Event;

/**
 * Hợp đồng giữa các màn xác thực dùng chung (khuôn mặt, Smart OTP) và luồng nghiệp vụ đang chạy (chuyển tiền, thanh
 * toán tiện ích): màn xác thực không biết gì về tiền, chỉ gọi các hàm này. Luồng nghiệp vụ tự quyết định làm gì khi
 * mã OTP đúng (thực hiện giao dịch) và báo kết quả qua {@link #getAuthResultEvents()}.
 */
public interface AuthStepHost {

    /** Kết quả nhập mã Smart OTP. */
    enum OtpOutcome {
        ACCEPTED, WRONG, TOO_MANY,
        /** Đang bị khóa tạm hoặc khóa tài khoản, hoặc Smart OTP chưa kích hoạt: không tính là một lần sai. */
        LOCKED
    }

    /** false khi mất trạng thái (tiến trình bị hệ thống hủy): màn xác thực quay về {@link #fallbackDestination()}. */
    boolean isReadyForAuthentication();

    /** Màn gốc của luồng để quay về khi {@link #isReadyForAuthentication()} là false. */
    @IdRes
    int fallbackDestination();

    /** Câu hiển thị trên màn Smart OTP ("Xác nhận chuyển 5.000.000 ₫ cho Minh Khoa."). */
    @NonNull
    CharSequence otpPrompt(@NonNull Context context);

    /** Gọi khi khuôn mặt vừa quét đã KHỚP hồ sơ kyc (màn khuôn mặt tự so khớp); ghi nhận để sang Smart OTP. */
    boolean completeFaceVerification();

    /** Bộ đếm lần quét mặt không khớp của giao dịch đang làm (riêng, không dùng chung với bộ đếm Smart OTP). */
    @NonNull
    FaceAttempts faceAttempts();

    /** Hết lượt quét mặt: luồng nghiệp vụ hủy giao dịch (kết quả thất bại qua {@link #getAuthResultEvents()}). */
    void onFaceExhausted();

    /**
     * Quét mặt khớp đã đủ để xác nhận (khách bật FaceID và giao dịch nhỏ): màn khuôn mặt cho chọn "Xác nhận" ngay hoặc
     * "Dùng Smart OTP". Mặc định false: luôn sang Smart OTP sau khi khớp.
     */
    default boolean isFaceSufficient() {
        return false;
    }

    /** Khách chọn xác nhận chỉ bằng khuôn mặt: luồng nghiệp vụ thực hiện giao dịch (authMethod FACE). */
    default void onFaceOnlyConfirmed() {
    }

    /** Mã giao dịch đang xác thực, để ghi audit FACE_VERIFY_FAILED; null nếu luồng không có mã. */
    @Nullable
    default String currentTransactionId() {
        return null;
    }

    int remainingOtpAttempts();

    /** Bộ đếm lần nhập của lượt xác thực hiện tại (còn bao nhiêu lần, bị khóa bao lâu). */
    @NonNull
    OtpAttempts otpAttempts();

    /**
     * Khách đã mở khóa Smart OTP bằng vân tay (khóa Keystore gắn sinh trắc học giải mã ra {@code secret}); coi như nhập đúng
     * PIN nếu secret hợp lệ và không đang bị khóa.
     */
    @NonNull
    OtpOutcome onBiometricUnlocked(@NonNull byte[] secret);

    /**
     * Kiểm tra mã Smart OTP. Đúng thì luồng nghiệp vụ thực hiện giao dịch (kết quả qua
     * {@link #getAuthResultEvents()}); sai quá số lần thì luồng ghi nhận thất bại.
     */
    @NonNull
    OtpOutcome onOtpEntered(@NonNull String code);

    /** true khi đang gửi giao dịch (khóa nút Back và bàn phím). */
    @NonNull
    LiveData<Boolean> getProcessing();

    /** Kết quả cuối, phát một lần để điều hướng: true là thành công, false là thất bại. */
    @NonNull
    LiveData<Event<Boolean>> getAuthResultEvents();
}
