package com.example.mobilebanking.domain.repository.identity;

import com.example.mobilebanking.domain.model.identity.Device;
import androidx.annotation.NonNull;

import java.util.List;

/**
 * Thiết bị đã đăng nhập của khách (users/{uid}/devices/{deviceId}). Thiết bị hiện tại luôn đứng đầu và không xóa được;
 * xóa thiết bị khác (hoặc cán bộ thu hồi khi khách đổi số điện thoại) thì thiết bị đó không còn được tin cậy nên lần đăng
 * nhập sau phải xác thực sinh trắc học và tạo PIN Smart OTP lại. Bản Firestore chờ mạng nên chỉ gọi ở luồng nền.
 */
public interface DeviceRepository {

    enum RemoveResult { REMOVED, CURRENT_DEVICE, NOT_FOUND }

    /** Thiết bị hiện tại trước, rồi các thiết bị khác theo lần hoạt động gần nhất. */
    @NonNull
    List<Device> getDevices(@NonNull String userId);

    @NonNull
    RemoveResult remove(@NonNull String userId, @NonNull String deviceId);

    /** Thiết bị còn được tin cậy (không cần xác thực lại khi đăng nhập). */
    boolean isTrusted(@NonNull String userId, @NonNull String deviceId);

    /**
     * Như {@link #isTrusted} nhưng gọi được ở luồng chính (không chờ mạng): bản Firebase trả giá trị đã biết gần nhất
     * (nạp lúc đăng nhập, cập nhật khi đăng ký hoặc thu hồi) và coi là chưa tin cậy nếu chưa từng biết. Mặc định gọi
     * {@link #isTrusted} (bản bộ nhớ không chờ mạng).
     */
    default boolean isTrustedNow(@NonNull String userId, @NonNull String deviceId) {
        return isTrusted(userId, deviceId);
    }

    /** Ghi nhận một thiết bị đã xác thực (tin cậy trở lại). */
    void trust(@NonNull String userId, @NonNull Device device);

    /**
     * Đăng ký thiết bị hiện tại là tin cậy sau khi xác thực sinh trắc và kích hoạt Smart OTP trên máy này
     * (đánh dấu {@code smartOtpActivated}). Mặc định không làm gì (bản mock tự quản lý thiết bị).
     */
    default void register(@NonNull String userId, @NonNull String deviceId, @NonNull String deviceModel,
                          boolean smartOtpActivated) {
    }

    /** Cập nhật cờ Smart OTP của một thiết bị (hủy kích hoạt thì false). */
    default void setSmartOtpActivated(@NonNull String userId, @NonNull String deviceId, boolean activated) {
    }

    /** Ghi lần hoạt động gần nhất của thiết bị (đăng nhập thành công). */
    default void touch(@NonNull String userId, @NonNull String deviceId) {
    }

    /** Thu hồi tin cậy mọi thiết bị của khách (đổi số điện thoại): lần sau mọi thiết bị phải xác thực lại. */
    default void revokeAllTrust(@NonNull String userId) {
    }
}
