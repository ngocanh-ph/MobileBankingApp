package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Chạy công việc trong giao dịch cơ sở dữ liệu và đọc ngoài giao dịch. Bản thật là {@link FirestoreDocRunner}
 * ({@code runTransaction}); bản trong bộ nhớ dùng cho unit test để kiểm tra logic sổ cái mà không cần mạng.
 */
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

    /**
     * Chạy {@code work} trong một giao dịch. Giao dịch có thể bị chạy LẠI nhiều lần khi có tranh chấp với giao dịch
     * khác (optimistic concurrency), nên {@code work} không được có tác dụng phụ ngoài {@link DocStore}. Ngoại lệ
     * không phải hạ tầng ném từ {@code work} được trả nguyên vẹn; lỗi hạ tầng (mạng, hết thời gian, quá số lần thử lại)
     * là {@link com.example.mobilebanking.domain.repository.banking.LedgerUnavailableException}.
     */
    <T> T run(@NonNull Function<DocStore, T> work);

    /** Đọc một document ngoài giao dịch; null nếu chưa tồn tại. */
    @Nullable
    Map<String, Object> read(@NonNull String path);

    /** Đọc cả một collection ngoài giao dịch (truy vấn không dùng được trong giao dịch phía client). */
    @NonNull
    List<Entry> list(@NonNull String collectionPath);
}
