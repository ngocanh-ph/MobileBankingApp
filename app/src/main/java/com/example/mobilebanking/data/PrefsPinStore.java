package com.example.mobilebanking.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.core.security.DeviceId;
import com.example.mobilebanking.domain.security.PinStore;

/** PIN Smart OTP của thiết bị này trong SharedPreferences: chỉ giữ băm có salt, khóa theo người dùng và thiết bị. */
public class PrefsPinStore implements PinStore {

    private static final String PREFS = "mav_mock_auth";

    private final Context context;
    private final SharedPreferences prefs;

    public PrefsPinStore(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private String key(String userId) {
        return "pin_" + userId + "_" + DeviceId.get(context);
    }

    @Nullable
    @Override
    public String get(@NonNull String userId) {
        return prefs.getString(key(userId), null);
    }

    @Override
    public void put(@NonNull String userId, @NonNull String hash) {
        prefs.edit().putString(key(userId), hash).apply();
    }

    @Override
    public void clear(@NonNull String userId) {
        prefs.edit().remove(key(userId)).apply();
    }
}
