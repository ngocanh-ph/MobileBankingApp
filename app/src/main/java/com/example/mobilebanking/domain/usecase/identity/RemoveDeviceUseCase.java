package com.example.mobilebanking.domain.usecase.identity;

import com.example.mobilebanking.domain.repository.identity.DeviceRepository;
import com.example.mobilebanking.domain.rules.identity.AuditTrail;
import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;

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
