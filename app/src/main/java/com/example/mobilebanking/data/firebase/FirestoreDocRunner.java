package com.example.mobilebanking.data.firebase;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * {@link DocRunner} trên Firestore thật. {@link #run} dùng {@code runTransaction}: Firestore tự thử lại (tối đa 5 lần) khi
 * một document đã đọc bị giao dịch khác sửa trước khi commit, nên hai thiết bị cùng trừ một tài khoản không bao giờ
 * cùng thắng với số dư cũ (xem docs, mục "Vì sao runTransaction bảo đảm số dư").
 *
 * <p>Chạy {@code work} ở luồng nền của Firestore, không phải luồng gọi; người gọi chờ kết quả bằng Tasks.await nên không
 * được gọi từ luồng chính.
 */
public final class FirestoreDocRunner implements DocRunner {

    /** Gói lỗi Firestore (kiểu checked) để đi qua {@link Function}; được ném lại nguyên dạng ở ranh giới giao dịch. */
    private static final class TxFailure extends RuntimeException {
        final FirebaseFirestoreException firestoreCause;

        TxFailure(FirebaseFirestoreException cause) {
            super(cause);
            this.firestoreCause = cause;
        }
    }

    private final class TxStore implements DocStore {
        private final Transaction transaction;

        TxStore(Transaction transaction) {
            this.transaction = transaction;
        }

        @Nullable
        @Override
        public Map<String, Object> get(@NonNull String path) {
            try {
                DocumentSnapshot snapshot = transaction.get(db.document(path));
                return snapshot.exists() ? snapshot.getData() : null;
            } catch (FirebaseFirestoreException e) {
                throw new TxFailure(e);
            }
        }

        @Override
        public void set(@NonNull String path, @NonNull Map<String, Object> data) {
            transaction.set(db.document(path), data);
        }

        @Override
        public void update(@NonNull String path, @NonNull Map<String, Object> changes) {
            transaction.update(db.document(path), changes);
        }
    }

    private static final String TAG = "MavLedger";

    private final FirebaseFirestore db;

    /**
     * Gói lỗi Firestore thành "sổ cái không khả dụng" nhưng GHI LOG nguyên nhân (mã lỗi Firestore như PERMISSION_DENIED,
     * UNAVAILABLE, FAILED_PRECONDITION) để chẩn đoán; màn hình chỉ báo chung "Lỗi hệ thống". Không ghi dữ liệu người dùng.
     */
    private static LedgerUnavailableException unavailable(@NonNull String operation, @NonNull FirebaseDataException e) {
        Throwable cause = e.getCause() == null ? e : e.getCause();
        String code = cause instanceof FirebaseFirestoreException
                ? ((FirebaseFirestoreException) cause).getCode().name() : cause.getClass().getSimpleName();
        Log.w(TAG, "Sổ cái không khả dụng khi " + operation + ": " + code + " - " + cause.getMessage());
        return new LedgerUnavailableException(e);
    }

    public FirestoreDocRunner(@NonNull FirebaseFirestore db) {
        this.db = db;
    }

    @Override
    public <T> T run(@NonNull Function<DocStore, T> work) {
        Task<T> task = db.runTransaction(transaction -> {
            try {
                return work.apply(new TxStore(transaction));
            } catch (TxFailure failure) {
                // Trả lại FirebaseFirestoreException gốc để Firestore biết có nên thử lại (ví dụ ABORTED)
                throw failure.firestoreCause;
            }
        });
        try {
            return FirebaseEnv.await(task);
        } catch (FirebaseDataException e) {
            RuntimeException business = businessCause(e);
            if (business != null) {
                throw business;
            }
            throw unavailable("chạy giao dịch", e);
        }
    }

    /** Ngoại lệ do chính {@code work} ném (lỗi nghiệp vụ), khác với lỗi của Firestore (kiểu checked). */
    @Nullable
    private static RuntimeException businessCause(@NonNull Throwable error) {
        for (Throwable t = error.getCause(); t != null; t = t.getCause()) {
            if (t instanceof RuntimeException && !(t instanceof FirebaseDataException)) {
                return (RuntimeException) t;
            }
        }
        return null;
    }

    @Nullable
    @Override
    public Map<String, Object> read(@NonNull String path) {
        try {
            DocumentSnapshot snapshot = FirebaseEnv.await(db.document(path).get());
            return snapshot.exists() ? snapshot.getData() : null;
        } catch (FirebaseDataException e) {
            throw unavailable("đọc " + path, e);
        }
    }

    @NonNull
    @Override
    public List<Entry> list(@NonNull String collectionPath) {
        try {
            QuerySnapshot snapshot = FirebaseEnv.await(db.collection(collectionPath).get());
            List<Entry> entries = new ArrayList<>();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                Map<String, Object> data = doc.getData();
                if (data != null) {
                    entries.add(new Entry(doc.getId(), data));
                }
            }
            return entries;
        } catch (FirebaseDataException e) {
            throw unavailable("liệt kê " + collectionPath, e);
        }
    }
}
