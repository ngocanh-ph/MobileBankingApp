package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.security.PinStore;

import java.util.HashMap;
import java.util.Map;

/** Kho PIN trong bộ nhớ, dùng cho test. */
public class InMemoryPinStore implements PinStore {

    private final Map<String, String> hashes = new HashMap<>();

    @Nullable
    @Override
    public synchronized String get(@NonNull String userId) {
        return hashes.get(userId);
    }

    @Override
    public synchronized void put(@NonNull String userId, @NonNull String hash) {
        hashes.put(userId, hash);
    }

    @Override
    public synchronized void clear(@NonNull String userId) {
        hashes.remove(userId);
    }
}
