package com.example.mobilebanking.presentation.feature.profile;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Ảnh đại diện lưu cục bộ theo người dùng (filesDir/avatars/&lt;uid&gt;.jpg), không đẩy lên server vì Firebase Storage
 * không thuộc gói Spark. Ảnh được cắt vuông và thu nhỏ về {@link #SIZE_PX} trước khi lưu.
 */
public final class AvatarStore {

    private static final int SIZE_PX = 512;
    private static final int JPEG_QUALITY = 88;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback<T> {
        void onResult(@Nullable T result);
    }

    private AvatarStore() {
    }

    /** Đọc ảnh đã lưu của người dùng; trả về null nếu chưa đổi ảnh. */
    public static void load(@NonNull Context context, @NonNull String uid, @NonNull Callback<Bitmap> callback) {
        Context app = context.getApplicationContext();
        IO.execute(() -> {
            File file = fileOf(app, uid);
            Bitmap bitmap = file.exists() ? BitmapFactory.decodeFile(file.getAbsolutePath()) : null;
            MAIN.post(() -> callback.onResult(bitmap));
        });
    }

    /** Lưu ảnh người dùng vừa chọn; callback nhận ảnh đã xử lý, hoặc null nếu không đọc được. */
    public static void save(@NonNull Context context, @NonNull String uid, @NonNull Uri source,
                            @NonNull Callback<Bitmap> callback) {
        Context app = context.getApplicationContext();
        IO.execute(() -> {
            Bitmap result = store(app, uid, source);
            MAIN.post(() -> callback.onResult(result));
        });
    }

    /** Xóa ảnh đã lưu để quay về ảnh mặc định. */
    public static void delete(@NonNull Context context, @NonNull String uid, @NonNull Runnable done) {
        Context app = context.getApplicationContext();
        IO.execute(() -> {
            File file = fileOf(app, uid);
            if (file.exists() && !file.delete()) {
                file.deleteOnExit();
            }
            MAIN.post(done);
        });
    }

    /**
     * Hiện ảnh đại diện đã lưu của người dùng vào {@code target} (cắt tròn); chưa có ảnh thì ảnh mặc định. An toàn khi
     * view đã bị hủy trước lúc đọc xong.
     */
    public static void bind(@NonNull Context context, @NonNull String uid,
                            @NonNull java.lang.ref.WeakReference<android.widget.ImageView> target) {
        Context app = context.getApplicationContext();
        load(app, uid, bitmap -> {
            android.widget.ImageView view = target.get();
            if (view == null) {
                return;
            }
            if (bitmap != null) {
                view.setImageDrawable(circle(app, bitmap));
            } else {
                view.setImageResource(com.example.mobilebanking.R.drawable.ic_avatar_default);
            }
        });
    }

    /** Ảnh đại diện cắt tròn để hiện ở Trang chủ, hồ sơ và hero cán bộ (ảnh lưu là hình vuông). */
    @NonNull
    public static android.graphics.drawable.Drawable circle(@NonNull Context context, @NonNull Bitmap bitmap) {
        androidx.core.graphics.drawable.RoundedBitmapDrawable drawable =
                androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(context.getResources(), bitmap);
        drawable.setCircular(true);
        return drawable;
    }

    @Nullable
    private static Bitmap store(@NonNull Context context, @NonNull String uid, @NonNull Uri source) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = context.getContentResolver().openInputStream(source)) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sampleSize(Math.min(bounds.outWidth, bounds.outHeight));
            Bitmap decoded;
            try (InputStream in = context.getContentResolver().openInputStream(source)) {
                decoded = BitmapFactory.decodeStream(in, null, options);
            }
            if (decoded == null) {
                return null;
            }
            int side = Math.min(decoded.getWidth(), decoded.getHeight());
            Bitmap square = Bitmap.createBitmap(decoded, (decoded.getWidth() - side) / 2,
                    (decoded.getHeight() - side) / 2, side, side);
            Bitmap result = Bitmap.createScaledBitmap(square, Math.min(side, SIZE_PX), Math.min(side, SIZE_PX), true);
            File file = fileOf(context, uid);
            File dir = file.getParentFile();
            if (dir != null && !dir.exists() && !dir.mkdirs()) {
                return null;
            }
            try (FileOutputStream out = new FileOutputStream(file)) {
                result.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
            }
            return result;
        } catch (Exception e) {
            return null;
        }
    }

    private static int sampleSize(int shortSide) {
        int sample = 1;
        while (shortSide / (sample * 2) >= SIZE_PX) {
            sample *= 2;
        }
        return sample;
    }

    @NonNull
    private static File fileOf(@NonNull Context context, @NonNull String uid) {
        return new File(new File(context.getFilesDir(), "avatars"), uid.replaceAll("[^A-Za-z0-9_-]", "_") + ".jpg");
    }
}
