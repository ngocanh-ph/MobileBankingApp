package com.example.mobilebanking.data.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.customer.KycRecord;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Dữ liệu cho "Đăng nhập bằng khuôn mặt" (một tài khoản mỗi máy): tên đăng nhập, mật khẩu và vector khuôn mặt, tất cả bọc
 * AES-GCM trong Android Keystore (khóa không xuất được). Vector để so khớp ngay trên máy khi chưa có phiên Firebase;
 * mật khẩu để tạo phiên sau khi mặt khớp. Chỉ ghi sau một lần đăng nhập bằng mật khẩu thành công.
 * shortcut: mật khẩu/khuôn mặt đổi ở nơi khác thì dữ liệu cũ, đăng nhập lại bằng mật khẩu để làm mới.
 */
public final class FaceLoginStore {

    private static final String PREFS = "mav_face_login";
    private static final String KEY_BLOB = "blob";

    /** Dữ liệu đã giải mã. */
    public static final class Saved {
        @NonNull
        public final String loginId;
        @NonNull
        public final String password;
        @NonNull
        public final KycRecord record;

        Saved(@NonNull String loginId, @NonNull String password, @NonNull KycRecord record) {
            this.loginId = loginId;
            this.password = password;
            this.record = record;
        }
    }

    private final SharedPreferences prefs;
    private final KeystoreSecretVault vault = new KeystoreSecretVault("mav_face_login_key");

    public FaceLoginStore(@NonNull Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean exists() {
        return prefs.contains(KEY_BLOB);
    }

    public void clear() {
        prefs.edit().remove(KEY_BLOB).apply();
    }

    public void save(@NonNull String loginId, @NonNull String password, @NonNull String uid,
                     @NonNull float[] embedding, @NonNull String modelVersion) {
        try {
            JSONArray vector = new JSONArray();
            for (float v : embedding) {
                vector.put((double) v);
            }
            JSONObject json = new JSONObject().put("id", loginId).put("pw", password).put("uid", uid)
                    .put("model", modelVersion).put("vec", vector);
            byte[] sealed = vault.seal(json.toString().getBytes(StandardCharsets.UTF_8));
            prefs.edit().putString(KEY_BLOB, Base64.encodeToString(sealed, Base64.NO_WRAP)).apply();
        } catch (JSONException | IllegalStateException e) {
            clear();
        }
    }

    /** null khi chưa có hoặc không giải mã được (khóa mất, dữ liệu bị sửa); trường hợp sau thì xóa luôn. */
    @Nullable
    public Saved load() {
        String blob = prefs.getString(KEY_BLOB, null);
        if (blob == null) {
            return null;
        }
        try {
            byte[] plain = vault.open(Base64.decode(blob, Base64.NO_WRAP));
            if (plain == null) {
                clear();
                return null;
            }
            JSONObject json = new JSONObject(new String(plain, StandardCharsets.UTF_8));
            JSONArray vector = json.getJSONArray("vec");
            float[] embedding = new float[vector.length()];
            for (int i = 0; i < embedding.length; i++) {
                embedding[i] = (float) vector.getDouble(i);
            }
            KycRecord record = new KycRecord(json.getString("uid"), embedding, null, json.getString("model"),
                    "device", Instant.now());
            return new Saved(json.getString("id"), json.getString("pw"), record);
        } catch (JSONException | IllegalArgumentException e) {
            clear();
            return null;
        }
    }
}
