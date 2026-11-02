package com.example.mobilebanking.data.service;

import com.example.mobilebanking.data.firebase.FirebaseDataException;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import com.example.mobilebanking.data.firebase.FirestoreQueryLiveData;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.service.Branch;
import com.example.mobilebanking.domain.repository.service.BranchRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * branches/{id} (B6). Bản đồ và chatbot đọc đồng bộ qua {@link #getBranchesNow()}: ở luồng nền thì tải mới, ở luồng
 * chính thì dùng danh sách đã tải (màn bản đồ quan sát {@link #getBranches()} trước nên danh sách luôn có sẵn).
 */
public class FirebaseBranchRepository implements BranchRepository {

    private static final String TAG = "FirebaseBranches";

    private final FirebaseFirestore db;
    private final List<Branch> cache = new CopyOnWriteArrayList<>();

    public FirebaseBranchRepository(@NonNull FirebaseFirestore db) {
        this.db = db;
    }

    private void remember(@NonNull List<Branch> branches) {
        List<Branch> sorted = new ArrayList<>(branches);
        Collections.sort(sorted, (a, b) -> a.getId().compareTo(b.getId()));
        cache.clear();
        cache.addAll(sorted);
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Branch>>> getBranches() {
        FirestoreQueryLiveData<Branch> source = new FirestoreQueryLiveData<>(
                db.collection(FirestoreMappers.BRANCHES),
                doc -> doc.getData() == null ? null : FirestoreMappers.branch(doc.getId(), doc.getData()),
                this::remember);
        return Transformations.map(source, resource -> FirestoreQueryLiveData.map(resource, branches -> {
            List<Branch> sorted = new ArrayList<>(branches);
            Collections.sort(sorted, (a, b) -> a.getId().compareTo(b.getId()));
            return sorted;
        }));
    }

    @NonNull
    @Override
    public List<Branch> getBranchesNow() {
        if (!FirebaseEnv.isMainThread()) {
            try {
                QuerySnapshot snapshot = FirebaseEnv.await(db.collection(FirestoreMappers.BRANCHES).get());
                List<Branch> fresh = new ArrayList<>();
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    Branch branch = doc.getData() == null ? null : FirestoreMappers.branch(doc.getId(), doc.getData());
                    if (branch != null) {
                        fresh.add(branch);
                    }
                }
                remember(fresh);
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được chi nhánh, dùng bộ nhớ đệm", e);
            }
        }
        return new ArrayList<>(cache);
    }
}
