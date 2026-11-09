package com.example.mobilebanking.presentation.feature.officer.account;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.usecase.account.ManageAccountUseCase;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.Event;

import java.util.List;

/**
 * Quản lý tài khoản của một khách (Figma: Quản lý tài khoản · Thanh toán / Tiết kiệm / Tiền vay): danh sách sống từ
 * Firestore (đổi trạng thái là thẻ tự cập nhật) và các thao tác khóa, mở khóa, đóng chạy ở luồng nền.
 */
public class ManageAccountsViewModel extends ViewModel {

    public enum Action { LOCK, UNLOCK, CLOSE }

    /** Kết quả một thao tác để màn hiện thông báo. */
    public static final class Outcome {
        @NonNull
        public final Action action;
        @NonNull
        public final ManageAccountUseCase.Result result;

        Outcome(@NonNull Action action, @NonNull ManageAccountUseCase.Result result) {
            this.action = action;
            this.result = result;
        }
    }

    private final AuthRepository auth;
    private final AccountRepository accounts;
    private final ManageAccountUseCase useCase;
    private final MutableLiveData<Event<Outcome>> outcomes = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);

    public ManageAccountsViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                                   @NonNull ManageAccountUseCase useCase) {
        this.auth = auth;
        this.accounts = accounts;
        this.useCase = useCase;
    }

    @NonNull
    public LiveData<Resource<List<Account>>> accountsOf(@NonNull String ownerUid) {
        return accounts.getAccounts(ownerUid);
    }

    @NonNull
    public LiveData<Event<Outcome>> getOutcomes() {
        return outcomes;
    }

    @NonNull
    public LiveData<Boolean> getBusy() {
        return busy;
    }

    /** Lý do chưa đóng được tài khoản (null nếu đóng được), tính từ dữ liệu đang có trên máy. */
    @Nullable
    public ManageAccountUseCase.Error closeBlocker(@NonNull Account account) {
        return useCase.closeBlocker(account);
    }

    public void run(@NonNull Action action, @NonNull String accountNumber, @Nullable String reason) {
        User officer = auth.getCurrentUser();
        if (officer == null || Boolean.TRUE.equals(busy.getValue())) {
            return;
        }
        busy.setValue(true);
        Background.run(() -> {
            switch (action) {
                case LOCK:
                    return useCase.freeze(officer, accountNumber, reason);
                case UNLOCK:
                    return useCase.unfreeze(officer, accountNumber, reason);
                default:
                    return useCase.close(officer, accountNumber, reason);
            }
        }, result -> {
            busy.setValue(false);
            outcomes.setValue(new Event<>(new Outcome(action, result)));
        }, error -> {
            busy.setValue(false);
            outcomes.setValue(new Event<>(new Outcome(action, new ManageAccountUseCase.Result(null, null))));
        });
    }
}
