package com.example.mobilebanking.feature.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Dữ liệu màn Hạn mức giao dịch: các tài khoản thanh toán của khách, tài khoản đang chọn và chính sách ngân hàng. */
public class TransactionLimitViewModel extends ViewModel {

    private final Clock clock;
    private final LiveData<List<Account>> checking;
    private final MutableLiveData<String> selectedNumber = new MutableLiveData<>();
    private final MediatorLiveData<Account> selected = new MediatorLiveData<>();
    private final LiveData<Resource<Policy>> policy;

    public TransactionLimitViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                                     @NonNull PolicyRepository policyRepository, @NonNull Clock clock) {
        this.clock = clock;
        User user = auth.getCurrentUser();
        MutableLiveData<String> uid = new MutableLiveData<>(user == null ? "" : user.getId());
        checking = Transformations.map(Transformations.switchMap(uid, accounts::getAccounts), resource -> {
            List<Account> list = new ArrayList<>();
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                for (Account account : resource.data) {
                    if (account.getType() == AccountType.CHECKING) {
                        list.add(account);
                    }
                }
            }
            return list;
        });
        policy = policyRepository.getPolicy();
        selected.addSource(checking, list -> recompute());
        selected.addSource(selectedNumber, n -> recompute());
    }

    private void recompute() {
        List<Account> list = checking.getValue();
        if (list == null || list.isEmpty()) {
            return;
        }
        String wanted = selectedNumber.getValue();
        Account chosen = list.get(0);
        for (Account account : list) {
            if (account.getNumber().equals(wanted)) {
                chosen = account;
            }
        }
        selected.setValue(chosen);
    }

    @NonNull
    public LiveData<List<Account>> getAccounts() {
        return checking;
    }

    @NonNull
    public LiveData<Account> getSelected() {
        return selected;
    }

    /** Chọn tài khoản theo số (bỏ qua nếu đã chọn đúng). */
    public void select(@Nullable String number) {
        if (number != null && !number.isEmpty() && !number.equals(selectedNumber.getValue())) {
            selectedNumber.setValue(number);
        }
    }

    @NonNull
    public LiveData<Resource<Policy>> getPolicy() {
        return policy;
    }

    @NonNull
    public LocalDate today() {
        return DateUtils.toLocalDate(clock.instant());
    }
}
