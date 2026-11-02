package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.identity.DebugSettings;
import androidx.annotation.NonNull;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.domain.repository.banking.TransferFaultInjector;

/** Chỉ bản debug: bật "Giả lập lỗi giao dịch" (màn Cá nhân) thì giao dịch thất bại với lỗi hệ thống. Release luôn false. */
public class MockTransferFaultInjector implements TransferFaultInjector {

    private final DebugSettings debugSettings;

    public MockTransferFaultInjector(@NonNull DebugSettings debugSettings) {
        this.debugSettings = debugSettings;
    }

    @Override
    public boolean shouldFailTransfer() {
        return BuildConfig.DEBUG && debugSettings.isSimulateTransferError();
    }
}
