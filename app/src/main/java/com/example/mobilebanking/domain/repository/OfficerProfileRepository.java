package com.example.mobilebanking.domain.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.customer.OfficerProfile;
import com.example.mobilebanking.domain.model.system.AuditLog;

/** Hồ sơ của cán bộ đang đăng nhập. Hàm đồng bộ, gọi từ luồng nền. */
public interface OfficerProfileRepository {

    /** null khi không có hồ sơ cán bộ với uid này. */
    @Nullable
    OfficerProfile find(@NonNull String uid);

    /** Đổi email và địa chỉ cùng một lúc với audit log (một batch). false khi không có hồ sơ. */
    boolean updateContact(@NonNull String uid, @NonNull String email, @NonNull String address, @NonNull AuditLog audit);
}
