package com.example.mobilebanking.presentation.banking.history;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.rules.banking.TransactionHistory;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.banking.AccountRepository;
import com.example.mobilebanking.domain.repository.identity.AuthRepository;
import com.example.mobilebanking.domain.repository.banking.TransactionRepository;
import com.example.mobilebanking.domain.model.banking.StatsReport;
import com.example.mobilebanking.domain.usecase.banking.StatsUseCase;
import com.example.mobilebanking.domain.model.banking.AccountType;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Lịch sử giao dịch của mọi tài khoản của khách: lọc theo loại và khoảng thời gian, tìm kiếm, nhóm theo ngày. */
public class HistoryViewModel extends ViewModel {

    private final Clock clock;
    private final MutableLiveData<TransactionHistory.TypeFilter> type =
            new MutableLiveData<>(TransactionHistory.TypeFilter.ALL);
    private final MutableLiveData<TransactionHistory.RangeFilter> range =
            new MutableLiveData<>(TransactionHistory.RangeFilter.ALL);
    private final MutableLiveData<String> query = new MutableLiveData<>("");
    private final LiveData<Resource<List<Transaction>>> transactions;
    private final MediatorLiveData<List<HistoryItem>> items = new MediatorLiveData<>();
    private final LiveData<Set<String>> checking;
    private final StatsUseCase stats;
    private final MediatorLiveData<StatsReport> report = new MediatorLiveData<>();

    public HistoryViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                            @NonNull TransactionRepository transactionRepository, @NonNull Clock clock,
                            @NonNull StatsUseCase stats) {
        this.clock = clock;
        this.stats = stats;
        User user = auth.getCurrentUser();
        MutableLiveData<String> uid = new MutableLiveData<>(user == null ? "" : user.getId());
        LiveData<Set<String>> own = Transformations.map(Transformations.switchMap(uid, accounts::getAccounts),
                resource -> {
                    Set<String> numbers = new HashSet<>();
                    if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                        for (Account account : resource.data) {
                            numbers.add(account.getNumber());
                        }
                    }
                    return numbers;
                });
        // Thu chi chỉ tính từ tài khoản thanh toán
        LiveData<Resource<List<Account>>> accountList = Transformations.switchMap(uid, accounts::getAccounts);
        checking = Transformations.map(accountList, resource -> {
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
        transactions = Transformations.switchMap(own, transactionRepository::getTransactionsOf);
        report.addSource(transactions, r -> recomputeReport());
        report.addSource(checking, c -> recomputeReport());
        items.addSource(transactions, r -> recompute());
        items.addSource(type, t -> recompute());
        items.addSource(range, t -> recompute());
        items.addSource(query, t -> recompute());
    }

    private void recomputeReport() {
        Resource<List<Transaction>> resource = transactions.getValue();
        Set<String> own = checking.getValue();
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null || own == null) {
            return;
        }
        report.setValue(stats.report(own, resource.data, stats.period(StatsUseCase.PeriodOption.THIS_MONTH)));
    }

    /** Thu chi tháng này và xu hướng 6 tháng gần nhất. */
    @NonNull
    public LiveData<StatsReport> getReport() {
        return report;
    }

    private void recompute() {
        Resource<List<Transaction>> resource = transactions.getValue();
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null) {
            return;
        }
        LocalDate today = DateUtils.toLocalDate(clock.instant());
        List<Transaction> filtered = TransactionHistory.filter(resource.data, type.getValue(), range.getValue(),
                query.getValue() == null ? "" : query.getValue(), today);
        List<HistoryItem> result = new ArrayList<>();
        for (TransactionHistory.DayGroup group : TransactionHistory.groupByDay(filtered)) {
            result.add(HistoryItem.header(group.getDate()));
            for (Transaction transaction : group.getTransactions()) {
                result.add(HistoryItem.transaction(transaction));
            }
        }
        items.setValue(result);
    }

    @NonNull
    public LiveData<List<HistoryItem>> getItems() {
        return items;
    }

    @NonNull
    public TransactionHistory.TypeFilter getType() {
        TransactionHistory.TypeFilter value = type.getValue();
        return value == null ? TransactionHistory.TypeFilter.ALL : value;
    }

    @NonNull
    public TransactionHistory.RangeFilter getRange() {
        TransactionHistory.RangeFilter value = range.getValue();
        return value == null ? TransactionHistory.RangeFilter.ALL : value;
    }

    public void setType(@NonNull TransactionHistory.TypeFilter value) {
        if (value != type.getValue()) {
            type.setValue(value);
        }
    }

    public void setRange(@NonNull TransactionHistory.RangeFilter value) {
        if (value != range.getValue()) {
            range.setValue(value);
        }
    }

    public void setQuery(@NonNull String value) {
        if (!value.equals(query.getValue())) {
            query.setValue(value);
        }
    }

    @NonNull
    public LocalDate today() {
        return DateUtils.toLocalDate(clock.instant());
    }
}
