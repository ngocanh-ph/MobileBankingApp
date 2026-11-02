package com.example.mobilebanking.data.identity;

import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.identity.KycRecord;
import com.example.mobilebanking.domain.repository.identity.KycRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;

/**
 * kyc/{uid} (Security and Data Model B2). Đọc và ghi đồng bộ, chỉ gọi ở luồng nền. Rules: cán bộ ghi, khách chỉ đọc hồ
 * sơ của chính mình. Không giữ bộ nhớ đệm: vector sinh trắc không nằm lâu trong bộ nhớ app.
 */
public class FirebaseKycRepository implements KycRepository {

    private final FirebaseFirestore db;

    public FirebaseKycRepository(@NonNull FirebaseFirestore db) {
        this.db = db;
    }

    @Nullable
    @Override
    public KycRecord find(@NonNull String uid) {
        DocumentSnapshot doc = FirebaseEnv.await(db.collection(FirestoreMappers.KYC).document(uid).get());
        Map<String, Object> data = doc.getData();
        return data == null ? null : FirestoreMappers.kyc(uid, data);
    }

    @Override
    public void save(@NonNull KycRecord record) {
        FirebaseEnv.await(db.collection(FirestoreMappers.KYC).document(record.getUid())
                .set(FirestoreMappers.kycDoc(record)));
    }
}
