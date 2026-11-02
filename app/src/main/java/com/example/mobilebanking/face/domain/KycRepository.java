package com.example.mobilebanking.face.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Hồ sơ khuôn mặt (kyc/{uid}). Hàm đồng bộ, gọi từ luồng nền. Chỉ cán bộ ghi được; khách chỉ đọc hồ sơ của chính mình
 * (Security Rules).
 */
public interface KycRepository {

    /** null khi chưa có bản ghi nào. */
    @Nullable
    KycRecord find(@NonNull String uid);

    /** Ghi đè toàn bộ hồ sơ của {@code record.getUid()}. */
    void save(@NonNull KycRecord record);
}
