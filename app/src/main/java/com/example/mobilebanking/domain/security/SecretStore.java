package com.example.mobilebanking.domain.security;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.rules.LockoutPolicy;

import java.util.Arrays;

/**
 * Kho Smart OTP của thiết bị này theo từng người dùng: băm PIN, secret TOTP đã bọc bằng {@link SecretVault}, bản bọc thứ hai
 * của secret bằng khóa sinh trắc học (nếu khách bật mở khóa bằng vân tay) và bộ đếm sai. Chỉ chứa dữ liệu đã băm hoặc đã
 * mã hóa. Bản thật ở SharedPreferences; bản test trong bộ nhớ.
 */
public interface SecretStore {

    /** Thông tin kích hoạt Smart OTP của một người dùng trên thiết bị này. */
    final class Credential {
        private final String pinHash;
        private final byte[] sealedSecret;
        private final byte[] biometricBlob;
        private final byte[] biometricIv;

        public Credential(@NonNull String pinHash, @NonNull byte[] sealedSecret, @Nullable byte[] biometricBlob,
                          @Nullable byte[] biometricIv) {
            this.pinHash = pinHash;
            this.sealedSecret = sealedSecret.clone();
            this.biometricBlob = biometricBlob == null ? null : biometricBlob.clone();
            this.biometricIv = biometricIv == null ? null : biometricIv.clone();
        }

        @NonNull
        public String getPinHash() {
            return pinHash;
        }

        @NonNull
        public byte[] getSealedSecret() {
            return sealedSecret.clone();
        }

        @Nullable
        public byte[] getBiometricBlob() {
            return biometricBlob == null ? null : biometricBlob.clone();
        }

        @Nullable
        public byte[] getBiometricIv() {
            return biometricIv == null ? null : biometricIv.clone();
        }

        public boolean hasBiometric() {
            return biometricBlob != null && biometricIv != null;
        }

        @NonNull
        public Credential withPinHash(@NonNull String newHash) {
            return new Credential(newHash, sealedSecret, biometricBlob, biometricIv);
        }

        @NonNull
        public Credential withBiometric(@Nullable byte[] blob, @Nullable byte[] iv) {
            return new Credential(pinHash, sealedSecret, blob, iv);
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Credential)) {
                return false;
            }
            Credential other = (Credential) o;
            return pinHash.equals(other.pinHash) && Arrays.equals(sealedSecret, other.sealedSecret)
                    && Arrays.equals(biometricBlob, other.biometricBlob) && Arrays.equals(biometricIv, other.biometricIv);
        }

        @Override
        public int hashCode() {
            return pinHash.hashCode();
        }
    }

    @Nullable
    Credential get(@NonNull String userId);

    void put(@NonNull String userId, @NonNull Credential credential);

    /** Xóa thông tin kích hoạt (hủy kích hoạt). Bộ đếm sai KHÔNG bị xóa để hủy rồi kích hoạt lại không né được khóa. */
    void clear(@NonNull String userId);

    @NonNull
    LockoutPolicy.State getLockout(@NonNull String userId);

    void putLockout(@NonNull String userId, @NonNull LockoutPolicy.State state);
}
