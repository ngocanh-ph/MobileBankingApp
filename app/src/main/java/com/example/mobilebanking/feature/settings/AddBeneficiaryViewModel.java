package com.example.mobilebanking.feature.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.AccountLookup;
import com.example.mobilebanking.domain.model.Bank;
import com.example.mobilebanking.domain.model.Beneficiary;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AccountDirectoryRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.BankRepository;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;
import com.example.mobilebanking.domain.rules.AccountNumberRule;

import java.util.List;

/**
 * Thêm người nhận vào danh bạ: chọn ngân hàng, nhập số tài khoản, tự tra cứu tên chủ tài khoản bằng AccountDirectory
 * (như luồng chuyển tiền) rồi lưu kèm tên gợi nhớ. Chỉ lưu được khi đã tra ra tên.
 */
public class AddBeneficiaryViewModel extends ViewModel {

    /** Kết quả tra cứu hiển thị. */
    public static final class LookupState {
        public enum Status { IDLE, INVALID, LOADING, FOUND, NOT_FOUND }

        public final Status status;
        @Nullable
        public final String ownerName;

        LookupState(@NonNull Status status, @Nullable String ownerName) {
            this.status = status;
            this.ownerName = ownerName;
        }
    }

    private final BeneficiaryRepository beneficiaries;
    private final String userId;
    private final LiveData<Resource<List<Bank>>> banks;
    private final MutableLiveData<Bank> bank = new MutableLiveData<>();
    private final MutableLiveData<String> account = new MutableLiveData<>("");
    private final MediatorLiveData<String> key = new MediatorLiveData<>();
    private final LiveData<LookupState> lookup;

    public AddBeneficiaryViewModel(@NonNull AuthRepository auth, @NonNull BankRepository bankRepository,
                                   @NonNull AccountDirectoryRepository directory,
                                   @NonNull BeneficiaryRepository beneficiaries) {
        this.beneficiaries = beneficiaries;
        User user = auth.getCurrentUser();
        this.userId = user == null ? "" : user.getId();
        this.banks = bankRepository.getBanks();
        key.addSource(bank, b -> updateKey());
        key.addSource(account, a -> updateKey());
        lookup = Transformations.switchMap(key, k -> {
            Bank selected = bank.getValue();
            String number = account.getValue();
            if (selected == null || number == null || number.isEmpty()) {
                return new MutableLiveData<>(new LookupState(LookupState.Status.IDLE, null));
            }
            if (!isValid(selected, number)) {
                return new MutableLiveData<>(new LookupState(LookupState.Status.INVALID, null));
            }
            MediatorLiveData<LookupState> out = new MediatorLiveData<>();
            out.setValue(new LookupState(LookupState.Status.LOADING, null));
            out.addSource(directory.lookup(selected.getCode(), number), resource -> {
                if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                    out.setValue(new LookupState(LookupState.Status.FOUND, resource.data.getOwnerName()));
                } else if (resource.status == Resource.Status.ERROR) {
                    out.setValue(new LookupState(LookupState.Status.NOT_FOUND, null));
                }
            });
            return out;
        });
    }

    private void updateKey() {
        Bank selected = bank.getValue();
        key.setValue((selected == null ? "" : selected.getCode()) + ":" + account.getValue());
    }

    private static boolean isValid(@NonNull Bank bank, @NonNull String number) {
        return bank.isInternal() ? AccountNumberRule.isValidInternal(number) : AccountNumberRule.isValidExternal(number);
    }

    @NonNull
    public LiveData<Resource<List<Bank>>> getBanks() {
        return banks;
    }

    @NonNull
    public LiveData<Bank> getBank() {
        return bank;
    }

    /** Đặt ngân hàng mặc định (MAV Bank) khi danh sách vừa tải xong và chưa chọn gì. */
    public void ensureDefaultBank(@NonNull List<Bank> list) {
        if (bank.getValue() != null) {
            return;
        }
        for (Bank candidate : list) {
            if (candidate.isInternal()) {
                bank.setValue(candidate);
                return;
            }
        }
        if (!list.isEmpty()) {
            bank.setValue(list.get(0));
        }
    }

    public void setBank(@NonNull Bank value) {
        bank.setValue(value);
    }

    public void setAccount(@NonNull String digits) {
        if (!digits.equals(account.getValue())) {
            account.setValue(digits);
        }
    }

    @NonNull
    public LiveData<LookupState> getLookup() {
        return lookup;
    }

    /** Lưu vào danh bạ; chỉ gọi khi {@link #getLookup()} đang FOUND. */
    @NonNull
    public LiveData<Resource<Beneficiary>> save(@NonNull String alias) {
        Bank selected = bank.getValue();
        LookupState state = lookup.getValue();
        String number = account.getValue();
        if (selected == null || number == null || state == null || state.ownerName == null) {
            return new MutableLiveData<>(Resource.<Beneficiary>error(""));
        }
        return beneficiaries.add(userId, selected.getCode(), number, state.ownerName, alias);
    }
}
