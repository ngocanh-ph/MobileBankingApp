package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.Device;

import java.util.List;

/**
 * Thiết bị đã đăng nhập của khách. Thiết bị hiện tại luôn đứng đầu và không xóa được; xóa thiết bị khác thì thiết bị
 * đó không còn được tin cậy nên lần đăng nhập sau phải xác thực lại bằng OTP.
 */
public interface DeviceRepository {

    enum RemoveResult { REMOVED, CURRENT_DEVICE, NOT_FOUND }

    /** Thiết bị hiện tại trước, rồi các thiết bị khác theo lần hoạt động gần nhất. */
    @NonNull
    List<Device> getDevices(@NonNull String userId);

    @NonNull
    RemoveResult remove(@NonNull String userId, @NonNull String deviceId);

    /** Thiết bị còn được tin cậy (không cần OTP khi đăng nhập). Thiết bị hiện tại do luồng đăng nhập quản lý. */
    boolean isTrusted(@NonNull String userId, @NonNull String deviceId);

    /** Ghi nhận một thiết bị đã xác thực OTP (tin cậy trở lại). */
    void trust(@NonNull String userId, @NonNull Device device);
}
