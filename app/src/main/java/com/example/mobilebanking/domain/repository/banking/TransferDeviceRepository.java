package com.example.mobilebanking.domain.repository.banking;

import androidx.annotation.NonNull;

public interface TransferDeviceRepository {

    /**
     * true nếu đây là lần đầu chuyển tiền trên mobile banking hoặc trên thiết bị khác lần chuyển trước
     * (Product Definition mục 5), khi đó bắt buộc sinh trắc học.
     */
    boolean isNewDeviceForTransfer(@NonNull String userId);
}
