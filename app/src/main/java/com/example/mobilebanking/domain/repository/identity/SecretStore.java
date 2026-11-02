package com.example.mobilebanking.domain.repository.identity;

import com.example.mobilebanking.domain.rules.identity.LockoutPolicy;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;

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

    /**
     * Phần đồng bộ bền vững của bộ đếm: cờ "chưa gửi lên server" (sống qua tắt app để thử ghi lại khi có mạng), thời điểm
     * cán bộ mở khóa mà máy đã áp dụng, và thời điểm lần sai gần nhất của máy.
     */
    final class LockSync {
        private static final LockSync NONE = new LockSync(false, null, null);

        private final boolean dirty;
        private final Instant unlockSeen;
        private final Instant lastFailureAt;

        public LockSync(boolean dirty, @Nullable Instant unlockSeen, @Nullable Instant lastFailureAt) {
            this.dirty = dirty;
            this.unlockSeen = unlockSeen;
            this.lastFailureAt = lastFailureAt;
        }

        @NonNull
        public static LockSync none() {
            return NONE;
        }

        /** Bộ đếm cục bộ có thay đổi chưa gửi lên server. */
        public boolean isDirty() {
            return dirty;
        }

        /** Mốc unlockedAt lớn nhất của cán bộ mà máy đã áp dụng (null: chưa lần nào). */
        @Nullable
        public Instant getUnlockSeen() {
            return unlockSeen;
        }

        /** Thời điểm lần sai gần nhất ghi trên máy này (null: chưa có). */
        @Nullable
        public Instant getLastFailureAt() {
            return lastFailureAt;
        }

        @NonNull
        public LockSync withDirty(boolean value) {
            return new LockSync(value, unlockSeen, lastFailureAt);
        }

        @NonNull
        public LockSync withUnlockSeen(@Nullable Instant value) {
            return new LockSync(dirty, value, lastFailureAt);
        }

        @NonNull
        public LockSync withLastFailureAt(@Nullable Instant value) {
            return new LockSync(dirty, unlockSeen, value);
        }
    }

    @NonNull
    LockSync getLockSync(@NonNull String userId);

    void putLockSync(@NonNull String userId, @NonNull LockSync sync);
}
