package com.example.mobilebanking.data.firebase;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.data.local.DeviceId;
import com.example.mobilebanking.domain.model.customer.OfficerProfile;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.repository.OfficerProfileRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.WriteBatch;

import java.util.LinkedHashMap;
import java.util.Map;

/** Hồ sơ cán bộ trong users/{uid}. Đọc và ghi đồng bộ, chỉ gọi ở luồng nền. Rules: chủ tài khoản chỉ đổi email và address. */
public class FirebaseOfficerProfileRepository implements OfficerProfileRepository {

    private final Context context;
    private final FirebaseFirestore db;

    public FirebaseOfficerProfileRepository(@NonNull Context context, @NonNull FirebaseFirestore db) {
        this.context = context.getApplicationContext();
        this.db = db;
    }

    @Nullable
    @Override
    public OfficerProfile find(@NonNull String uid) {
        DocumentSnapshot doc = FirebaseEnv.await(db.collection(FirestoreMappers.USERS).document(uid).get());
        Map<String, Object> data = doc.getData();
        if (data == null || !"OFFICER".equals(data.get("role"))) {
            return null;
        }
        return new OfficerProfile(uid, text(data, "fullName"), text(data, "employeeCode"), text(data, "branch"),
                text(data, "phone"), text(data, "email"), text(data, "address"));
    }

    @Override
    public boolean updateContact(@NonNull String uid, @NonNull String email, @NonNull String address,
                                 @NonNull AuditLog audit) {
        Map<String, Object> changes = new LinkedHashMap<>();
        changes.put("email", email);
        changes.put("address", address);
        WriteBatch batch = db.batch();
        batch.update(db.collection(FirestoreMappers.USERS).document(uid), changes);
        batch.set(db.collection(FirestoreMappers.AUDIT_LOGS).document(audit.getId()),
                FirestoreMappers.auditDoc(audit, DeviceId.get(context)));
        try {
            FirebaseEnv.await(batch.commit());
        } catch (FirebaseDataException e) {
            if (e.getCause() instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) e.getCause()).getCode()
                    == FirebaseFirestoreException.Code.NOT_FOUND) {
                return false;
            }
            throw e;
        }
        return true;
    }

    @NonNull
    private static String text(@NonNull Map<String, Object> data, @NonNull String key) {
        Object value = data.get(key);
        return value instanceof String ? (String) value : "";
    }
}
