package com.example.mobilebanking.data.identity;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.repository.identity.SecretVault;

import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Bọc dữ liệu bằng khóa AES-256-GCM nằm trong Android Keystore (T10): khóa sinh trong chip bảo mật, không xuất được, không
 * cần xác thực người dùng (đã có PIN băm chậm và khóa tạm ở lớp trên). Kết quả: IV 12 byte + bản mã kèm thẻ GCM, nên sửa
 * một bit là {@link #open} trả null. Khóa mất (gỡ cài đặt, xóa dữ liệu) thì dữ liệu cũ không giải mã được nữa.
 */
public final class KeystoreSecretVault implements SecretVault {

    private static final String TAG = "KeystoreVault";
    private static final String PROVIDER = "AndroidKeyStore";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final String alias;
    private final SecureRandom random = new SecureRandom();

    public KeystoreSecretVault(@NonNull String alias) {
        this.alias = alias;
    }

    @NonNull
    private synchronized SecretKey key() throws GeneralSecurityException {
        try {
            KeyStore keyStore = KeyStore.getInstance(PROVIDER);
            keyStore.load(null);
            if (keyStore.containsAlias(alias)) {
                return (SecretKey) keyStore.getKey(alias, null);
            }
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER);
            generator.init(new KeyGenParameterSpec.Builder(alias,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setRandomizedEncryptionRequired(false)
                    .build());
            return generator.generateKey();
        } catch (java.io.IOException e) {
            throw new GeneralSecurityException(e);
        }
    }

    @NonNull
    @Override
    public byte[] seal(@NonNull byte[] plain) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain);
            byte[] out = new byte[IV_BYTES + encrypted.length];
            System.arraycopy(iv, 0, out, 0, IV_BYTES);
            System.arraycopy(encrypted, 0, out, IV_BYTES, encrypted.length);
            return out;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Không bọc được dữ liệu bằng Android Keystore", e);
        }
    }

    @Nullable
    @Override
    public byte[] open(@NonNull byte[] sealed) {
        if (sealed.length <= IV_BYTES) {
            return null;
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, Arrays.copyOf(sealed, IV_BYTES)));
            return cipher.doFinal(sealed, IV_BYTES, sealed.length - IV_BYTES);
        } catch (GeneralSecurityException e) {
            Log.w(TAG, "Không mở được dữ liệu đã bọc (khóa mất hoặc dữ liệu bị sửa)");
            return null;
        }
    }
}
