package com.example.mobilebanking.presentation.feature.account;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.branch.Branch;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.BranchRepository;

import java.util.List;

/** Chi tiết một tài khoản và chi nhánh nơi tài khoản được mở. Gọi load() một lần. */
public class AccountDetailViewModel extends ViewModel {

    private final MutableLiveData<String> accountNumber = new MutableLiveData<>();
    private final LiveData<Resource<Account>> account;
    private final LiveData<Resource<List<Branch>>> branches;
    private final MediatorLiveData<Branch> openedBranch = new MediatorLiveData<>();

    @Nullable
    private Account currentAccount;
    @Nullable
    private List<Branch> currentBranches;

    public AccountDetailViewModel(@NonNull AccountRepository accountRepository,
                                  @NonNull BranchRepository branchRepository) {
        account = Transformations.switchMap(accountNumber, accountRepository::getAccount);
        branches = branchRepository.getBranches();
        openedBranch.addSource(account, resource -> {
            currentAccount = resource == null ? null : resource.data;
            resolveOpenedBranch();
        });
        openedBranch.addSource(branches, resource -> {
            if (resource != null && resource.status == Resource.Status.SUCCESS) {
                currentBranches = resource.data;
            }
            resolveOpenedBranch();
        });
    }

    /** Bỏ qua nếu đã tải đúng tài khoản này (xoay màn hình không tải lại). */
    public void load(@NonNull String number) {
        if (!number.equals(accountNumber.getValue())) {
            accountNumber.setValue(number);
        }
    }

    public LiveData<Resource<Account>> getAccount() {
        return account;
    }

    /** Chi nhánh mở tài khoản; null nếu tài khoản chưa ghi chi nhánh hoặc không tìm thấy. */
    public LiveData<Branch> getOpenedBranch() {
        return openedBranch;
    }

    private void resolveOpenedBranch() {
        String branchId = currentAccount == null ? null : currentAccount.getOpenedBranchId();
        Branch found = null;
        if (branchId != null && currentBranches != null) {
            for (Branch branch : currentBranches) {
                if (branchId.equals(branch.getId())) {
                    found = branch;
                    break;
                }
            }
        }
        openedBranch.setValue(found);
    }
}
