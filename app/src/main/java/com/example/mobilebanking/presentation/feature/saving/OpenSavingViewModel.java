package com.example.mobilebanking.presentation.feature.saving;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.rules.SavingInterestRule;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Màn "Mở sổ tiết kiệm" của khách: giữ tài khoản nguồn, số tiền và kỳ hạn đang chọn, cùng lãi suất và lãi dự kiến khi
 * đáo hạn (tính từ công thức, không lưu). Việc trừ tiền và tạo sổ nằm ở {@code OpenSavingUseCase} qua
 * ProductActionViewModel (dùng chung bước xác thực với tất toán).
 */
public class OpenSavingViewModel extends ViewModel {

    private final Clock clock;
    private final LiveData<Resource<List<Account>>> accounts;
    private final LiveData<List<InterestRate>> rates;
    private final MediatorLiveData<List<Account>> checkingAccounts = new MediatorLiveData<>();
    private final MutableLiveData<Account> source = new MutableLiveData<>();
    private final MutableLiveData<Integer> termMonths = new MutableLiveData<>();
    private long amount;

    public OpenSavingViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accountRepository,
                               @NonNull InterestRateRepository rateRepository, @NonNull Clock clock) {
        this.clock = clock;
        User user = auth.getCurrentUser();
        MutableLiveData<String> ownerUid = new MutableLiveData<>();
        if (user != null) {
            ownerUid.setValue(user.getId());
        }
        accounts = Transformations.switchMap(ownerUid, accountRepository::getAccounts);
        rates = rateRepository.ratesLive();
        checkingAccounts.addSource(accounts, resource -> {
            if (resource.status != Resource.Status.SUCCESS || resource.data == null) {
                return;
            }
            List<Account> checking = new ArrayList<>();
            for (Account account : resource.data) {
                if (account.getType() == AccountType.CHECKING && account.getStatus() == AccountStatus.ACTIVE) {
                    checking.add(account);
                }
            }
            checkingAccounts.setValue(checking);
            Account current = source.getValue();
            Account next = checking.isEmpty() ? null : checking.get(0);
            if (current != null) {
                // Giữ tài khoản đang chọn nhưng lấy số dư mới nhất
                for (Account account : checking) {
                    if (account.getNumber().equals(current.getNumber())) {
                        next = account;
                    }
                }
            }
            source.setValue(next);
        });
    }

    @NonNull
    public LiveData<List<Account>> getCheckingAccounts() {
        return checkingAccounts;
    }

    @NonNull
    public LiveData<Account> getSource() {
        return source;
    }

    public void setSource(@NonNull Account account) {
        source.setValue(account);
    }

    /** Các kỳ hạn khách được chọn (bỏ "không kỳ hạn"), sắp tăng dần. */
    @NonNull
    public LiveData<List<InterestRate>> getRates() {
        return rates;
    }

    @NonNull
    public LiveData<Integer> getTermMonths() {
        return termMonths;
    }

    public void setTermMonths(int months) {
        termMonths.setValue(months);
    }

    public long getAmount() {
        return amount;
    }

    public void setAmount(long value) {
        amount = value;
    }

    @Nullable
    public InterestRate selectedRate() {
        Integer months = termMonths.getValue();
        List<InterestRate> list = rates.getValue();
        if (months == null || list == null) {
            return null;
        }
        for (InterestRate rate : list) {
            if (rate.getTermMonths() == months) {
                return rate;
            }
        }
        return null;
    }

    /** Lãi dự kiến cả kỳ hạn nếu gửi hôm nay; 0 khi chưa chọn kỳ hạn hoặc chưa nhập số tiền. */
    public long expectedInterest() {
        InterestRate rate = selectedRate();
        if (rate == null || amount <= 0) {
            return 0;
        }
        return SavingInterestRule.interestForTerm(amount, rate.getAnnualRatePercent(),
                DateUtils.toLocalDate(clock.instant()), rate.getTermMonths());
    }

    /** Ngày đáo hạn nếu gửi hôm nay; null khi chưa chọn kỳ hạn. */
    @Nullable
    public java.time.LocalDate maturityDate() {
        Integer months = termMonths.getValue();
        return months == null ? null
                : SavingInterestRule.maturityDate(DateUtils.toLocalDate(clock.instant()), months);
    }

    /** Lỗi của số tiền đã nhập: 0 nghĩa là chưa nhập (không báo lỗi), null là hợp lệ. */
    public enum AmountError { NONE, BELOW_MIN, ABOVE_BALANCE }

    @NonNull
    public AmountError amountError() {
        Account account = source.getValue();
        if (amount <= 0) {
            return AmountError.NONE;
        }
        if (amount < SavingInterestRule.MIN_DEPOSIT) {
            return AmountError.BELOW_MIN;
        }
        if (account != null && amount > account.getBalance()) {
            return AmountError.ABOVE_BALANCE;
        }
        return AmountError.NONE;
    }

    public boolean canContinue() {
        return source.getValue() != null && selectedRate() != null && amount >= SavingInterestRule.MIN_DEPOSIT
                && amountError() == AmountError.NONE;
    }
}
