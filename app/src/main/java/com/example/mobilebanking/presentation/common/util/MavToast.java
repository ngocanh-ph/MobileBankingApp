package com.example.mobilebanking.presentation.common.util;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.coordinatorlayout.widget.CoordinatorLayout;

import com.example.mobilebanking.R;
import com.google.android.material.snackbar.BaseTransientBottomBar;
import com.google.android.material.snackbar.Snackbar;

/**
 * Thông báo ngắn thống nhất toàn app: khung tím mờ chữ trắng (style {@code MAV.Snackbar} gắn ở theme). Thay cho
 * {@link Toast} của hệ thống vì Toast tùy biến giao diện không còn dùng được từ Android 11. Gắn vào nội dung của
 * Activity nên vẫn hiện được khi màn gọi vừa đóng (ví dụ lưu xong rồi quay lại).
 *
 * <p>Mọi thông báo trong app tạo qua {@link #make}: khung co theo độ dài nội dung, căn giữa phía dưới, và luôn nằm trên
 * thanh điều hướng khi thanh này đang hiện (không đè lên nó). Màn không có thanh nav thì nằm sát đáy như thường.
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
        make(content, message, Snackbar.LENGTH_LONG).show();
    }

    @NonNull
    public static Snackbar make(@NonNull View view, @StringRes int message, int duration) {
        return make(view, view.getResources().getText(message), duration);
    }

    /** Tạo thông báo đã căn chỉnh: co theo nội dung, nằm trên thanh nav đang hiện. Gọi {@code show()} như Snackbar. */
    @NonNull
    public static Snackbar make(@NonNull View view, @NonNull CharSequence message, int duration) {
        Snackbar snackbar = Snackbar.make(view, message, duration);
        wrapContentAtBottom(snackbar);
        anchorAboveNav(snackbar, view);
        return snackbar;
    }

    /** Khung vừa với nội dung (không kéo hết bề ngang), căn giữa sát đáy. */
    private static void wrapContentAtBottom(@NonNull Snackbar snackbar) {
        View bar = snackbar.getView();
        ViewGroup.LayoutParams params = bar.getLayoutParams();
        if (params instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) params;
            lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        } else if (params instanceof CoordinatorLayout.LayoutParams) {
            CoordinatorLayout.LayoutParams lp = (CoordinatorLayout.LayoutParams) params;
            lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        }
        bar.setLayoutParams(params);
    }

    /**
     * Neo vào thanh nav khi nó đang hiện. Thanh nav có thể hiện sau khi thông báo được tạo (vừa lưu xong rồi quay về
     * tab), nên theo dõi thay đổi bố cục của nó trong lúc thông báo còn hiện.
     */
    private static void anchorAboveNav(@NonNull Snackbar snackbar, @NonNull View view) {
        Activity activity = activityOf(view.getContext());
        View nav = activity == null ? null : activity.findViewById(R.id.bottomNav);
        if (nav == null) {
            return;
        }
        snackbar.setAnchorView(nav.getVisibility() == View.VISIBLE ? nav : null);
        View.OnLayoutChangeListener follow = (v, l, t, r, b, ol, ot, or, ob) ->
                snackbar.setAnchorView(v.getVisibility() == View.VISIBLE ? v : null);
        nav.addOnLayoutChangeListener(follow);
        snackbar.addCallback(new BaseTransientBottomBar.BaseCallback<Snackbar>() {
            @Override
            public void onDismissed(Snackbar transientBottomBar, int event) {
                nav.removeOnLayoutChangeListener(follow);
            }
        });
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
