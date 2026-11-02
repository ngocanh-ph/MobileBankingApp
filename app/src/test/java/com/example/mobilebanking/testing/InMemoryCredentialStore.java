package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.identity.SecretHasher;
import com.example.mobilebanking.domain.repository.identity.CredentialStore;

import java.util.HashMap;
import java.util.Map;

/** Kho mật khẩu trong bộ nhớ (mock): chỉ giữ băm có salt và cờ phải đổi mật khẩu; mất khi tắt app. */
public class InMemoryCredentialStore implements CredentialStore {

    private static final class Entry {
        String hash;
        boolean mustChange;
    }

    private final Map<String, Entry> entries = new HashMap<>();

    @Override
    public synchronized boolean hasCredentials(@NonNull String userId) {
        return entries.containsKey(userId);
    }

    @Override
    public synchronized boolean verify(@NonNull String userId, @NonNull String password) {
        Entry entry = entries.get(userId);
        return entry != null && SecretHasher.matches(password, entry.hash);
    }

    @Override
    public synchronized boolean mustChangePassword(@NonNull String userId) {
        Entry entry = entries.get(userId);
        return entry != null && entry.mustChange;
    }

    @Override
    public synchronized void register(@NonNull String userId, @NonNull String password, boolean mustChange) {
        Entry entry = new Entry();
        entry.hash = SecretHasher.hash(password);
        entry.mustChange = mustChange;
        entries.put(userId, entry);
    }

    @Override
    public synchronized void setPassword(@NonNull String userId, @NonNull String newPassword) {
        register(userId, newPassword, false);
    }
}
