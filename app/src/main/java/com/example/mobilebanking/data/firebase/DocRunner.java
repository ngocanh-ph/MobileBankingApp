package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/* Chạy công việc trong giao dịch cơ sở dữ liệu và đọc ngoài giao dịch */
public interface DocRunner {

    /** Một document của một collection: id và dữ liệu. */
    final class Entry {
        public final String id;
        public final Map<String, Object> data;

        public Entry(@NonNull String id, @NonNull Map<String, Object> data) {
            this.id = id;
            this.data = data;
        }
    }


    <T> T run(@NonNull Function<DocStore, T> work);

    /** Đọc một document ngoài giao dịch; null nếu chưa tồn tại. */
    @Nullable
    Map<String, Object> read(@NonNull String path);

    /** Đọc cả một collection ngoài giao dịch (truy vấn không dùng được trong giao dịch phía client). */
    @NonNull
    List<Entry> list(@NonNull String collectionPath);
}
