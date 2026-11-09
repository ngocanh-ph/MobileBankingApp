package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.customer.KycRecord;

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

    /**
     * Chỉ bật hoặc tắt cờ quyền đăng ký khuôn mặt của hồ sơ đã có, không động vào vector hay ảnh. Cán bộ gọi; hồ sơ chưa
     * có thì lỗi (dùng {@link #save} để tạo bản ghi mới).
     */
    void setEnrollmentOpen(@NonNull String uid, boolean open);
}
