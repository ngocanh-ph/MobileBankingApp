package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.firebase.FirestoreDocLiveData;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.repository.banking.PolicyRepository;
import com.google.firebase.firestore.FirebaseFirestore;

/** Chính sách hiện hành ở policy/main (B6): ngưỡng sinh trắc, hạn mức mặc định, bảng phí, lãi không kỳ hạn mặc định. */
public class FirebasePolicyRepository implements PolicyRepository {

    private final FirebaseFirestore db;

    public FirebasePolicyRepository(@NonNull FirebaseFirestore db) {
        this.db = db;
    }

    @NonNull
    @Override
    public LiveData<Resource<Policy>> getPolicy() {
        return new FirestoreDocLiveData<Policy>(
                db.collection(FirestoreMappers.POLICY).document(FirestoreMappers.POLICY_DOC),
                (id, data) -> data == null ? null : FirestoreMappers.policy(data),
                "Chưa có chính sách (policy/main). Hãy nạp dữ liệu mẫu.", null);
    }
}
