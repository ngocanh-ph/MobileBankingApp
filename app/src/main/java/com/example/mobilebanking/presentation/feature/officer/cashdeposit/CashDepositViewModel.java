package com.example.mobilebanking.presentation.feature.officer.cashdeposit;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.usecase.transaction.CashDepositUseCase;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.Event;

import java.util.List;
import java.util.UUID;

/**
 * Nạp tiền mặt tại quầy (Figma: Nạp / rút tiền tại quầy, tab Nạp tiền). Mã giao dịch sinh một lần cho mỗi lần nạp và chỉ
 * đổi khi nạp thành công, nên bấm xác nhận hai lần do mạng chập chờn không cộng tiền hai lần.
 */
public class CashDepositViewModel extends ViewModel {

    private final AuthRepository auth;
    private final AccountRepository accounts;
    private final CashDepositUseCase useCase;
    private final MutableLiveData<Event<CashDepositUseCase.Result>> results = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> failures = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private String txnId = newTxnId();

    public CashDepositViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                                @NonNull CashDepositUseCase useCase) {
        this.auth = auth;
        this.accounts = accounts;
        this.useCase = useCase;
    }

    private static String newTxnId() {
        return "cash-" + UUID.randomUUID();
    }

    @NonNull
    public LiveData<Resource<List<Account>>> accountsOf(@NonNull String ownerUid) {
        return accounts.getAccounts(ownerUid);
    }

    @NonNull
    public LiveData<Event<CashDepositUseCase.Result>> getResults() {
        return results;
    }

    /** Lỗi hệ thống (mạng, quyền): không có kết quả nghiệp vụ để hiện. */
    @NonNull
    public LiveData<Event<Boolean>> getFailures() {
        return failures;
    }

    @NonNull
    public LiveData<Boolean> getBusy() {
        return busy;
    }

    public void deposit(@NonNull String accountNumber, long amount) {
        User officer = auth.getCurrentUser();
        if (officer == null || Boolean.TRUE.equals(busy.getValue())) {
            return;
        }
        busy.setValue(true);
        String id = txnId;
        Background.run(() -> useCase.execute(officer, id, accountNumber, amount), result -> {
            busy.setValue(false);
            if (result.isSuccess()) {
                txnId = newTxnId();
            }
            results.setValue(new Event<>(result));
        }, error -> {
            busy.setValue(false);
            failures.setValue(new Event<>(true));
        });
    }
}
