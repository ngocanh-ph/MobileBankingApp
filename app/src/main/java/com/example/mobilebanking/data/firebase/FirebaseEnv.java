package com.example.mobilebanking.data.firebase;

import android.content.Context;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Điểm truy cập Firebase duy nhất của app; mọi lớp FirebaseXxxRepository lấy Auth và Firestore từ đây. */
public final class FirebaseEnv {

    private static final String TAG = "FirebaseEnv";
    private static final String SECONDARY_APP = "mav-secondary";
    private static final long AWAIT_SECONDS = 20;

    private FirebaseEnv() {
    }

    /** Firebase đã được cấu hình (có google-services.json lúc build) và khởi tạo xong. */
    public static boolean isAvailable(@NonNull Context context) {
        try {
            List<FirebaseApp> apps = FirebaseApp.getApps(context);
            if (!apps.isEmpty()) {
                return true;
            }
            return FirebaseApp.initializeApp(context) != null;
        } catch (RuntimeException e) {
            Log.w(TAG, "Firebase chưa được cấu hình, dùng dữ liệu mock", e);
            return false;
        }
    }

    @NonNull
    public static FirebaseAuth auth() {
        return FirebaseAuth.getInstance();
    }

    @NonNull
    public static FirebaseFirestore db() {
        return FirebaseFirestore.getInstance();
    }

    /**
     * Auth của FirebaseApp phụ: tạo user ở đây không đăng nhập đè lên phiên của cán bộ ở app chính. Mỗi lần dùng xong
     * phải gọi signOut() trên chính instance này.
     */
    @NonNull
    public static FirebaseAuth secondaryAuth(@NonNull Context context) {
        FirebaseApp secondary;
        try {
            secondary = FirebaseApp.getInstance(SECONDARY_APP);
        } catch (IllegalStateException notInitialized) {
            FirebaseOptions options = FirebaseApp.getInstance().getOptions();
            secondary = FirebaseApp.initializeApp(context.getApplicationContext(), options, SECONDARY_APP);
        }
        return FirebaseAuth.getInstance(secondary);
    }

    public static boolean isMainThread() {
        return Looper.getMainLooper() != null && Looper.myLooper() == Looper.getMainLooper();
    }

    /** Chờ một Task xong ở luồng nền (có giới hạn thời gian); ném {@link FirebaseDataException} nếu lỗi. */
    @NonNull
    public static <T> T await(@NonNull Task<T> task) {
        if (isMainThread()) {
            throw new IllegalStateException("Không được chờ Firebase ở luồng chính");
        }
        try {
            return Tasks.await(task, AWAIT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new FirebaseDataException(cause);
        } catch (TimeoutException e) {
            throw new FirebaseDataException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FirebaseDataException(e);
        }
    }
}
