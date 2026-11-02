package com.example.mobilebanking.data.officer;

import com.example.mobilebanking.data.firebase.FirebaseDataException;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import com.example.mobilebanking.data.firebase.FirestoreQueryLiveData;
import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.data.identity.DeviceId;
import com.example.mobilebanking.domain.model.officer.AuditLog;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * auditLogs/{id} (B7): bất biến, Security Rules chỉ cho create. Ghi nền không chờ kết quả (Firestore xếp hàng khi mất
 * mạng) nên gọi được từ luồng chính. Chỉ cán bộ đọc được.
 */
public class FirebaseAuditLogRepository implements AuditLogRepository {

    private static final String TAG = "FirebaseAudit";

    private final Context context;
    private final FirebaseFirestore db;
    private final List<AuditLog> cache = new CopyOnWriteArrayList<>();

    public FirebaseAuditLogRepository(@NonNull Context context, @NonNull FirebaseFirestore db) {
        this.context = context.getApplicationContext();
        this.db = db;
    }

    @Override
    public void append(@NonNull AuditLog log) {
        db.collection(FirestoreMappers.AUDIT_LOGS).document(log.getId())
                .set(FirestoreMappers.auditDoc(log, DeviceId.get(context)))
                .addOnFailureListener(e -> Log.w(TAG, "Không ghi được audit log " + log.getAction(), e));
        cache.add(0, log);
    }

    @NonNull
    private Query newestFirst() {
        // Mỗi dòng tiền ghi thêm một audit log nên chỉ lấy phần mới nhất để màn cán bộ không đọc cả lịch sử
        return db.collection(FirestoreMappers.AUDIT_LOGS).orderBy("at", Query.Direction.DESCENDING).limit(300);
    }

    @NonNull
    @Override
    public List<AuditLog> getAll() {
        if (!FirebaseEnv.isMainThread()) {
            try {
                QuerySnapshot snapshot = FirebaseEnv.await(newestFirst().get());
                List<AuditLog> fresh = new ArrayList<>();
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    AuditLog log = doc.getData() == null ? null : FirestoreMappers.audit(doc.getId(), doc.getData());
                    if (log != null) {
                        fresh.add(log);
                    }
                }
                cache.clear();
                cache.addAll(fresh);
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được audit log, dùng bộ nhớ đệm", e);
            }
        }
        return new ArrayList<>(cache);
    }

    @NonNull
    @Override
    public LiveData<List<AuditLog>> logsLive() {
        FirestoreQueryLiveData<AuditLog> source = new FirestoreQueryLiveData<>(newestFirst(),
                doc -> doc.getData() == null ? null : FirestoreMappers.audit(doc.getId(), doc.getData()),
                logs -> {
                    cache.clear();
                    cache.addAll(logs);
                });
        return Transformations.map(source, resource -> resource.data == null
                ? Collections.<AuditLog>emptyList() : resource.data);
    }
}
