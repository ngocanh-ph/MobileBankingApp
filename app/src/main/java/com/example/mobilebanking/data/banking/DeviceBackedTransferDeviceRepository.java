package com.example.mobilebanking.data.banking;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.repository.identity.DeviceRepository;
import com.example.mobilebanking.domain.repository.banking.TransferDeviceRepository;

import java.util.function.BooleanSupplier;

/**
 * "Thiết bị mới" khi giao dịch dựa trên thiết bị THẬT của khách (users/{uid}/devices): máy hiện tại chưa được tin cậy
 * (chưa xác thực, bị khách xóa ở máy khác, hoặc cán bộ thu hồi khi khách đổi số điện thoại) thì giao dịch lớn hay không
 * đều phải qua khuôn mặt. Hỏi {@link DeviceRepository#isTrustedNow} nên gọi được ở luồng chính; chưa biết thì coi là
 * thiết bị mới (thận trọng). Công tắc debug "Giả lập thiết bị mới" vẫn bật được ở bản debug để thử nhánh này.
 */
public class DeviceBackedTransferDeviceRepository implements TransferDeviceRepository {

    private final DeviceRepository devices;
    private final String currentDeviceId;
    private final BooleanSupplier simulateNewDevice;

    public DeviceBackedTransferDeviceRepository(@NonNull DeviceRepository devices, @NonNull String currentDeviceId,
                                                @NonNull BooleanSupplier simulateNewDevice) {
        this.devices = devices;
        this.currentDeviceId = currentDeviceId;
        this.simulateNewDevice = simulateNewDevice;
    }

    @Override
    public boolean isNewDeviceForTransfer(@NonNull String userId) {
        return simulateNewDevice.getAsBoolean() || !devices.isTrustedNow(userId, currentDeviceId);
    }
}
