package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.firebase.FirebaseAsync;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import com.example.mobilebanking.data.firebase.FirestoreQueryLiveData;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.Beneficiary;
import com.example.mobilebanking.domain.model.banking.BeneficiaryBook;
import com.example.mobilebanking.domain.repository.banking.BeneficiaryRepository;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Danh bạ người nhận ở users/{uid}/beneficiaries/{id} (B1); quy tắc thêm, không trùng nằm ở {@link BeneficiaryBook}. */
public class FirebaseBeneficiaryRepository implements BeneficiaryRepository {

    private final FirebaseFirestore db;
    private final Clock clock;

    public FirebaseBeneficiaryRepository(@NonNull FirebaseFirestore db, @NonNull Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    @NonNull
    private CollectionReference collection(@NonNull String ownerUid) {
        return db.collection(FirestoreMappers.USERS).document(ownerUid).collection(FirestoreMappers.BENEFICIARIES);
    }

    @NonNull
    private static List<Beneficiary> parse(@NonNull QuerySnapshot snapshot) {
        List<Beneficiary> result = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            Beneficiary item = doc.getData() == null ? null : FirestoreMappers.beneficiary(doc.getId(), doc.getData());
            if (item != null) {
                result.add(item);
            }
        }
        return result;
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Beneficiary>>> getBeneficiaries(@NonNull String ownerUid) {
        FirestoreQueryLiveData<Beneficiary> source = new FirestoreQueryLiveData<>(collection(ownerUid),
                doc -> doc.getData() == null ? null : FirestoreMappers.beneficiary(doc.getId(), doc.getData()), null);
        return Transformations.map(source, resource -> FirestoreQueryLiveData.map(resource, items -> {
            List<Beneficiary> sorted = new ArrayList<>(items);
            Collections.sort(sorted, (a, b) -> b.getLastUsedAt().compareTo(a.getLastUsedAt()));
            return sorted;
        }));
    }

    @NonNull
    @Override
    public LiveData<Resource<Beneficiary>> add(@NonNull String ownerUid, @NonNull String bankCode,
                                               @NonNull String accountNumber, @NonNull String name,
                                               @NonNull String alias) {
        return FirebaseAsync.run(() -> {
            BeneficiaryBook book = new BeneficiaryBook(parse(FirebaseEnv.await(collection(ownerUid).get())));
            BeneficiaryBook.AddResult result = book.add(bankCode, accountNumber, name, alias, clock.instant());
            if (result == BeneficiaryBook.AddResult.DUPLICATE) {
                return Resource.error("Người nhận đã có trong danh bạ");
            }
            if (result == BeneficiaryBook.AddResult.INVALID) {
                return Resource.error("Thông tin người nhận không hợp lệ");
            }
            Beneficiary added = book.lastAdded();
            FirebaseEnv.await(collection(ownerUid).document(added.getId()).set(FirestoreMappers.beneficiaryDoc(
                    added.getBankCode(), added.getAccountNumber(), added.getName(), added.getAlias(),
                    added.getLastUsedAt())));
            return Resource.success(added);
        });
    }

    @NonNull
    @Override
    public LiveData<Resource<Boolean>> remove(@NonNull String ownerUid, @NonNull String beneficiaryId) {
        return FirebaseAsync.run(() -> {
            DocumentSnapshot doc = FirebaseEnv.await(collection(ownerUid).document(beneficiaryId).get());
            if (!doc.exists()) {
                return Resource.error("Không tìm thấy người nhận");
            }
            FirebaseEnv.await(collection(ownerUid).document(beneficiaryId).delete());
            return Resource.success(true);
        });
    }
}
