package com.example.mobilebanking.ui.util;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.google.android.material.snackbar.Snackbar;

/**
 * Thông báo ngắn thống nhất toàn app: khung tím mờ chữ trắng (style {@code MAV.Snackbar} gắn ở theme). Thay cho
 * {@link Toast} của hệ thống vì Toast tùy biến giao diện không còn dùng được từ Android 11. Gắn vào nội dung của
 * Activity nên vẫn hiện được khi màn gọi vừa đóng (ví dụ lưu xong rồi quay lại).
 */
public final class MavToast {

    private MavToast() {
    }

    public static void show(@NonNull Context context, @StringRes int message) {
        show(context, context.getString(message));
    }

    public static void show(@NonNull Context context, @NonNull CharSequence message) {
        Activity activity = activityOf(context);
        View content = activity == null ? null : activity.findViewById(android.R.id.content);
        if (content == null) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            return;
        }
        Snackbar.make(content, message, Snackbar.LENGTH_LONG).show();
    }

    private static Activity activityOf(@NonNull Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return (Activity) current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return null;
    }
}
