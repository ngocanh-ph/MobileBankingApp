package com.example.mobilebanking.feature.settings;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Beneficiary;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;

import java.util.List;

/** Danh bạ người nhận đã lưu (cũng là danh bạ ở màn Chọn người nhận khi chuyển tiền): xem và xóa. */
public class BeneficiaryViewModel extends ViewModel {

    private final BeneficiaryRepository repository;
    private final String userId;
    private final LiveData<Resource<List<Beneficiary>>> list;

    public BeneficiaryViewModel(@NonNull AuthRepository auth, @NonNull BeneficiaryRepository repository) {
        this.repository = repository;
        User user = auth.getCurrentUser();
        this.userId = user == null ? "" : user.getId();
        this.list = repository.getBeneficiaries(userId);
    }

    @NonNull
    public LiveData<Resource<List<Beneficiary>>> getBeneficiaries() {
        return list;
    }

    @NonNull
    public LiveData<Resource<Boolean>> remove(@NonNull String id) {
        return repository.remove(userId, id);
    }
}
