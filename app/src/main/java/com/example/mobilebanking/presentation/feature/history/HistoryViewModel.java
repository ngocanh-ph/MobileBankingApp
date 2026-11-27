package com.example.mobilebanking.presentation.feature.history;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.stats.StatsReport;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.domain.service.history.TransactionHistory;
import com.example.mobilebanking.domain.usecase.stats.StatsUseCase;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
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
    /** Tháng đang xem: danh sách, hai thẻ thu chi và biểu đồ cùng theo tháng này (mặc định tháng hiện tại). */
    private final MutableLiveData<YearMonth> month;
    /** Chỉ xem giao dịch của một tài khoản (mở từ nút Lịch sử GD trên thẻ); rỗng là mọi tài khoản. */
    private final MutableLiveData<String> accountFilter = new MutableLiveData<>("");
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
        this.month = new MutableLiveData<>(YearMonth.from(DateUtils.toLocalDate(clock.instant())));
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
        items.addSource(month, t -> recompute());
        report.addSource(month, m -> recomputeReport());
        items.addSource(accountFilter, t -> {
            recompute();
            recomputeReport();
        });
    }

    private void recomputeReport() {
        Resource<List<Transaction>> resource = transactions.getValue();
        Set<String> own = checking.getValue();
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null || own == null) {
            return;
        }
        String only = accountFilter.getValue();
        Set<String> scope = own;
        if (only != null && !only.isEmpty()) {
            scope = new HashSet<>();
            if (own.contains(only)) {
                scope.add(only);
            }
        }
        report.setValue(stats.report(scope, onlyAccount(resource.data), stats.monthPeriod(getMonth())));
    }

    /** Thu chi của tháng đang chọn và xu hướng 6 tháng gần nhất. */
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
        List<Transaction> filtered = TransactionHistory.filter(onlyAccount(resource.data), type.getValue(), range.getValue(),
                query.getValue() == null ? "" : query.getValue(), today, getMonth());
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

    @NonNull
    public LiveData<YearMonth> getMonthLive() {
        return month;
    }

    @NonNull
    public YearMonth getMonth() {
        YearMonth value = month.getValue();
        return value == null ? currentMonth() : value;
    }

    @NonNull
    public YearMonth currentMonth() {
        return stats.currentMonth();
    }

    /** Chọn tháng xem; tháng chưa tới được kẹp về tháng hiện tại. */
    public void setMonth(@NonNull YearMonth value) {
        YearMonth target = value.isAfter(currentMonth()) ? currentMonth() : value;
        if (!target.equals(month.getValue())) {
            month.setValue(target);
        }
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

    /** Lọc theo một tài khoản; chuỗi rỗng bỏ lọc. */
    public void setAccount(@NonNull String accountNumber) {
        if (!accountNumber.equals(accountFilter.getValue())) {
            accountFilter.setValue(accountNumber);
        }
    }

    @NonNull
    private List<Transaction> onlyAccount(@NonNull List<Transaction> all) {
        String only = accountFilter.getValue();
        if (only == null || only.isEmpty()) {
            return all;
        }
        List<Transaction> result = new ArrayList<>();
        for (Transaction transaction : all) {
            if (only.equals(transaction.getAccountNumber())) {
                result.add(transaction);
            }
        }
        return result;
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
