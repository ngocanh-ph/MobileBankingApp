package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Bank;
import com.example.mobilebanking.domain.repository.BankRepository;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** banks/{mã ngân hàng} (B6): MAV Bank nội bộ đứng đầu, các ngân hàng liên ngân hàng mô phỏng xếp theo tên. */
public class FirebaseBankRepository implements BankRepository {

    private final FirebaseFirestore db;

    public FirebaseBankRepository(@NonNull FirebaseFirestore db) {
        this.db = db;
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Bank>>> getBanks() {
        FirestoreQueryLiveData<Bank> source = new FirestoreQueryLiveData<>(db.collection(FirestoreMappers.BANKS),
                doc -> doc.getData() == null ? null : FirestoreMappers.bank(doc.getId(), doc.getData()), null);
        return Transformations.map(source, resource -> FirestoreQueryLiveData.map(resource, banks -> {
            List<Bank> sorted = new ArrayList<>(banks);
            Collections.sort(sorted, (a, b) -> a.isInternal() != b.isInternal() ? (a.isInternal() ? -1 : 1)
                    : a.getName().compareToIgnoreCase(b.getName()));
            return sorted;
        }));
    }
}
