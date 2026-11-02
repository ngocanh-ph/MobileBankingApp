package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.firebase.FirebaseAsync;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.AccountLookup;
import com.example.mobilebanking.domain.repository.banking.AccountDirectoryRepository;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;

/**
 * Tra tên chủ tài khoản người nhận qua accountDirectory/{số} (B3b). Security Rules chỉ cho get theo số tài khoản, cấm
 * list nên không duyệt được danh sách tên (T14). Bản ghi của ngân hàng khác (VCB, TCB...) là danh bạ Napas mô phỏng do
 * seed nạp vào cùng collection; mã ngân hàng trong bản ghi phải khớp mã đang tra.
 */
public class FirebaseAccountDirectoryRepository implements AccountDirectoryRepository {

    private final FirebaseFirestore db;

    public FirebaseAccountDirectoryRepository(@NonNull FirebaseFirestore db) {
        this.db = db;
    }

    @NonNull
    @Override
    public LiveData<Resource<AccountLookup>> lookup(@NonNull String bankCode, @NonNull String accountNumber) {
        MutableLiveData<Resource<AccountLookup>> live = new MutableLiveData<>(Resource.loading());
        db.collection(FirestoreMappers.ACCOUNT_DIRECTORY).document(accountNumber).get()
                .addOnSuccessListener(doc -> {
                    Map<String, Object> data = doc.getData();
                    AccountLookup found = doc.exists() && data != null
                            ? FirestoreMappers.lookup(accountNumber, data) : null;
                    if (found != null && found.getBankCode().equals(bankCode)) {
                        live.setValue(Resource.success(found));
                    } else {
                        live.setValue(Resource.error(NOT_FOUND_MESSAGE));
                    }
                })
                .addOnFailureListener(e -> live.setValue(Resource.error(FirebaseAsync.MSG_NETWORK)));
        return live;
    }
}
