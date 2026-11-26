package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.customer.KycRecord;

/**
 * Hồ sơ khuôn mặt (kyc/{uid}). Hàm đồng bộ, gọi từ luồng nền. Cán bộ tạo hồ sơ và ghi ảnh CCCD; khách đọc hồ sơ của chính
 * mình và tự ghi khuôn mặt của mình (Security Rules).
 */
public interface KycRepository {

    /** null khi chưa có bản ghi nào. */
    @Nullable
    KycRecord find(@NonNull String uid);

    /** Ghi đè toàn bộ hồ sơ của {@code record.getUid()}. */
    void save(@NonNull KycRecord record);
}
