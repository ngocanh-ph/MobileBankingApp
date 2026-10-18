package com.example.mobilebanking.domain.security;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Kho PIN Smart OTP của thiết bị hiện tại: chỉ giữ băm có salt (xem SecretHasher), không bao giờ giữ PIN rõ. */
public interface PinStore {

    @Nullable
    String get(@NonNull String userId);

    void put(@NonNull String userId, @NonNull String hash);

    void clear(@NonNull String userId);
}
