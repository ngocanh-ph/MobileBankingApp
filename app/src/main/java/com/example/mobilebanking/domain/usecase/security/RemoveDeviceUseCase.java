package com.example.mobilebanking.domain.usecase.security;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.DeviceRepository;
import com.example.mobilebanking.domain.service.audit.AuditTrail;

import java.time.Clock;
import java.util.Collections;

/** Đăng xuất một thiết bị khác khỏi tài khoản: thiết bị đó phải xác thực lại lần sau; không xóa được thiết bị hiện tại. */
public final class RemoveDeviceUseCase {

    private final DeviceRepository devices;
    private final AuditTrail audit;

    public RemoveDeviceUseCase(@NonNull DeviceRepository devices, @NonNull AuditLogRepository auditLog,
                               @NonNull Clock clock) {
        this.devices = devices;
        this.audit = new AuditTrail(auditLog, clock);
    }

    @NonNull
    public DeviceRepository.RemoveResult execute(@NonNull String userId, @NonNull String deviceId) {
        DeviceRepository.RemoveResult result = devices.remove(userId, deviceId);
        if (result == DeviceRepository.RemoveResult.REMOVED) {
            audit.record(userId, AuditAction.REMOVE_DEVICE, deviceId, Collections.singletonMap("trusted", "true"),
                    Collections.singletonMap("trusted", "false"));
        }
        return result;
    }
}
