package com.example.mobilebanking.domain.repository.identity;

import androidx.annotation.NonNull;

/**
 * Kho mật khẩu đăng nhập (chỉ giữ băm có salt) và cờ "phải đổi mật khẩu" cho khách do cán bộ tạo (mật khẩu tạm).
 * Bản mock trong bộ nhớ; bản Firebase dùng Firebase Auth.
 */
public interface CredentialStore {

    boolean hasCredentials(@NonNull String userId);

    boolean verify(@NonNull String userId, @NonNull String password);

    /** Khách vừa nhận mật khẩu tạm: lần đăng nhập đầu BẮT BUỘC đổi mật khẩu trước khi vào Home. */
    boolean mustChangePassword(@NonNull String userId);

    void register(@NonNull String userId, @NonNull String password, boolean mustChange);

    /** Đặt mật khẩu mới và bỏ cờ phải đổi. */
    void setPassword(@NonNull String userId, @NonNull String newPassword);
}
