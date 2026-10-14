package com.example.mobilebanking.data;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.repository.TransferDeviceRepository;

/**
 * Mock: coi thiết bị hiện tại là thiết bị đã dùng để chuyển tiền (khách mock đã có giao dịch trước đó), nên
 * sinh trắc học chỉ bắt buộc theo số tiền và tổng trong ngày. Khi nối Firebase sẽ so deviceId của giao dịch
 * thành công gần nhất với thiết bị hiện tại (xem docs/BACKLOG.md).
 */
public class MockTransferDeviceRepository implements TransferDeviceRepository {

    @Override
    public boolean isNewDeviceForTransfer(@NonNull String userId) {
        return false;
    }
}
