package com.example.mobilebanking.feature.stats;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.domain.stats.StatsReport;
import com.example.mobilebanking.domain.stats.StatsUseCase;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Dữ liệu màn Thống kê: thu chi tính từ giao dịch thật của mọi tài khoản thanh toán của khách, theo kỳ đang chọn. */
public class StatsViewModel extends ViewModel {

    private final StatsUseCase stats;
    private final MutableLiveData<StatsUseCase.PeriodOption> option =
            new MutableLiveData<>(StatsUseCase.PeriodOption.THIS_MONTH);
    private final LiveData<Set<String>> ownAccounts;
    private final LiveData<Resource<List<Transaction>>> transactions;
    private final MediatorLiveData<StatsReport> report = new MediatorLiveData<>();

    public StatsViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                          @NonNull TransactionRepository transactionRepository, @NonNull StatsUseCase stats) {
        this.stats = stats;
        User user = auth.getCurrentUser();
        MutableLiveData<String> uid = new MutableLiveData<>(user == null ? "" : user.getId());
        ownAccounts = Transformations.map(Transformations.switchMap(uid, accounts::getAccounts), resource -> {
            Set<String> numbers = new HashSet<>();
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                for (Account account : resource.data) {
                    if (account.getType() == AccountType.CHECKING) {
                        numbers.add(account.getNumber());
                    }
                }
            }
            return numbers;
        });
        transactions = Transformations.switchMap(ownAccounts, transactionRepository::getTransactionsOf);
        report.addSource(transactions, r -> recompute());
        report.addSource(option, o -> recompute());
    }

    private void recompute() {
        Resource<List<Transaction>> resource = transactions.getValue();
        Set<String> own = ownAccounts.getValue();
        StatsUseCase.PeriodOption selected = option.getValue();
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null || own == null
                || selected == null) {
            return;
        }
        report.setValue(stats.report(own, resource.data, stats.period(selected)));
    }

    @NonNull
    public LiveData<StatsReport> getReport() {
        return report;
    }

    @NonNull
    public StatsUseCase.PeriodOption getOption() {
        StatsUseCase.PeriodOption value = option.getValue();
        return value == null ? StatsUseCase.PeriodOption.THIS_MONTH : value;
    }

    public void setOption(@NonNull StatsUseCase.PeriodOption value) {
        if (value != option.getValue()) {
            option.setValue(value);
        }
    }

    /** Số tháng hiện tại (1 đến 12), để đặt nhãn chip "Tháng 10". */
    public int thisMonthNumber() {
        return stats.currentMonth().getMonthValue();
    }

    public int lastMonthNumber() {
        return stats.currentMonth().minusMonths(1).getMonthValue();
    }

    /** Số của quý trước, để đặt nhãn "Quý 3". */
    public int lastQuarterNumber() {
        return stats.lastQuarterNumber();
    }
}
