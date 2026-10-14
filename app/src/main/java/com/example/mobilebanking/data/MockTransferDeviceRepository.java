package com.example.mobilebanking.data;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.repository.TransferDeviceRepository;

/**
 * Mock: mặc định coi thiết bị hiện tại là thiết bị đã dùng để chuyển tiền, nên sinh trắc học chỉ bắt buộc theo
 * số tiền và tổng trong ngày. Ở bản debug, công tắc "Giả lập thiết bị mới" (màn Cá nhân) bật thì trả true để thử
 * nhánh "thiết bị mới". Khi nối Firebase sẽ so deviceId của giao dịch thành công gần nhất với thiết bị hiện tại.
 */
public class MockTransferDeviceRepository implements TransferDeviceRepository {

    private final DebugSettings debugSettings;

    public MockTransferDeviceRepository(@NonNull DebugSettings debugSettings) {
        this.debugSettings = debugSettings;
    }

    @Override
    public boolean isNewDeviceForTransfer(@NonNull String userId) {
        return debugSettings.isSimulateNewDevice();
    }
}
