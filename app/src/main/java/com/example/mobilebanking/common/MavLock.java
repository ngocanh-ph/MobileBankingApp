package com.example.mobilebanking.common;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.BuildConfig;

import java.util.function.Consumer;


public final class MavLock {

    public static final String TAG = "MAV_LOCK";

    private static final ThreadLocal<String> SCREEN = new ThreadLocal<>();
    private static volatile Consumer<String> sink;

    private MavLock() {
    }

    public static void screen(@Nullable String name) {
        SCREEN.set(name);
    }

    @NonNull
    public static String currentScreen() {
        String name = SCREEN.get();
        return name == null ? "?" : name;
    }

    public static void d(@NonNull String message) {
        Consumer<String> target = sink;
        if (target != null) {
            target.accept(message);
        }
        if (!BuildConfig.DEBUG) {
            return;
        }
        try {
            Log.d(TAG, message);
        } catch (RuntimeException ignored) {
        }
    }


    public static void setSink(@Nullable Consumer<String> newSink) {
        sink = newSink;
    }
}
