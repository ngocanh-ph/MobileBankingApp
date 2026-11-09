package com.example.mobilebanking.data.chatbot;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.data.map.UserLocationHolder;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.branch.LatLng;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.port.ChatDataProvider;
import com.example.mobilebanking.domain.port.RoutingService;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.BranchRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.domain.service.map.BranchDistance;
import com.example.mobilebanking.domain.service.map.BranchFinder;
import com.example.mobilebanking.domain.service.map.MapDefaults;
import com.example.mobilebanking.domain.service.map.WalkingNearest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Số liệu cho chatbot lấy từ chính repository của app. Dữ liệu chỉ được ghép thành câu trả lời hiển thị trên máy;
 * không có đường nào đưa dữ liệu này ra khỏi app.
 */
public class AppChatDataProvider implements ChatDataProvider {

    private final AuthRepository auth;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final InterestRateRepository rates;
    private final BranchRepository branches;
    private final UserLocationHolder location;
    private final RoutingService routing;

    public AppChatDataProvider(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                               @NonNull TransactionRepository transactions, @NonNull InterestRateRepository rates,
                               @NonNull BranchRepository branches, @NonNull UserLocationHolder location) {
        this(auth, accounts, transactions, rates, branches, location, null);
    }

    /** {@code routing} (nếu có) để chọn chi nhánh gần nhất theo đường đi bộ; null thì dùng đường chim bay. */
    public AppChatDataProvider(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                               @NonNull TransactionRepository transactions, @NonNull InterestRateRepository rates,
                               @NonNull BranchRepository branches, @NonNull UserLocationHolder location,
                               @Nullable RoutingService routing) {
        this.routing = routing;
        this.auth = auth;
        this.accounts = accounts;
        this.transactions = transactions;
        this.rates = rates;
        this.branches = branches;
        this.location = location;
    }

    @NonNull
    @Override
    public String userGivenName() {
        User user = auth.getCurrentUser();
        return user == null ? "" : user.getGivenName();
    }

    @NonNull
    @Override
    public List<Account> accounts() {
        User user = auth.getCurrentUser();
        return user == null ? Collections.<Account>emptyList() : accounts.findAccountsByOwner(user.getId());
    }

    @NonNull
    @Override
    public List<Transaction> recentTransactions(int limit) {
        Set<String> mine = new HashSet<>();
        for (Account account : accounts()) {
            mine.add(account.getNumber());
        }
        List<Transaction> result = new ArrayList<>();
        for (Transaction transaction : transactions.findTransactionsNow(mine)) {
            if (mine.contains(transaction.getAccountNumber())
                    && transaction.getStatus() == Transaction.Status.SUCCESS) {
                result.add(transaction);
            }
        }
        result.sort(Comparator.comparing(Transaction::getCreatedAt).reversed());
        return result.size() > limit ? new ArrayList<>(result.subList(0, limit)) : result;
    }

    @NonNull
    @Override
    public List<InterestRate> savingRates() {
        return rates.getRates();
    }

    @Nullable
    @Override
    public BranchDistance nearestBranch() {
        LatLng from = location.get();
        LatLng origin = from == null ? MapDefaults.DEFAULT_LOCATION : from;
        List<BranchDistance> sorted = BranchFinder.sortByDistance(branches.getBranchesNow(), origin);
        if (sorted.isEmpty()) {
            return null;
        }
        // Chatbot chạy ở luồng nền nên được phép chờ mạng; lỗi thì rơi về đường chim bay
        BranchDistance walking = routing == null ? null : WalkingNearest.find(sorted, origin, routing);
        return walking != null ? walking : sorted.get(0);
    }
}
