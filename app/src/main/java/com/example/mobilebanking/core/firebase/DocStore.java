package com.example.mobilebanking.core.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Map;

/**
 * Một phiên đọc/ghi document trong MỘT giao dịch cơ sở dữ liệu (ánh xạ lên {@code com.google.firebase.firestore.Transaction}).
 * Cùng quy ước của Firestore: mọi lần đọc phải xảy ra trước lần ghi đầu tiên; ghi chỉ có hiệu lực khi giao dịch
 * commit thành công. Đường dẫn dạng "accounts/3344345334", "users/uid/notifications/n1".
 */
public interface DocStore {

    /** Dữ liệu document, null nếu chưa tồn tại. */
    @Nullable
    Map<String, Object> get(@NonNull String path);

    /** Tạo hoặc ghi đè cả document. */
    void set(@NonNull String path, @NonNull Map<String, Object> data);

    /** Sửa một số trường của document đã tồn tại. */
    void update(@NonNull String path, @NonNull Map<String, Object> changes);
}
