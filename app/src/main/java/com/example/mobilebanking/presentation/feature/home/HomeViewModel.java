package com.example.mobilebanking.presentation.feature.home;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.NotificationRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.domain.usecase.account.RefreshProductsUseCase;

import java.util.ArrayList;
import java.util.List;

/** Dữ liệu màn Home: người dùng, tài khoản thanh toán chính, giao dịch gần đây và số thông báo chưa đọc. */
public class HomeViewModel extends ViewModel {

    private static final int RECENT_LIMIT = 3;

    private final User user;
    private final LiveData<Resource<List<Account>>> accounts;
    private final LiveData<Account> primaryAccount;
    private final LiveData<Resource<List<Transaction>>> recentTransactions;
    private final LiveData<Integer> unreadCount;

    public HomeViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accountRepository,
                         @NonNull TransactionRepository transactionRepository,
                         @NonNull NotificationRepository notificationRepository,
                         @NonNull RefreshProductsUseCase refreshProducts) {
        user = auth.getCurrentUser();
        if (user != null) {
            // Mở app: đáo hạn lười sổ tiết kiệm, đánh dấu kỳ nợ quá hạn và nhắc nợ (idempotent, chạy nền)
            final String uid = user.getId();
            // Lỗi ở luồng nền không được làm sập app: bỏ qua, lần mở app sau chạy lại
            new Thread(() -> {
                try {
                    refreshProducts.run(uid);
                } catch (RuntimeException e) {
                    android.util.Log.w("HomeViewModel", "Không làm mới được sổ tiết kiệm/khoản vay", e);
                }
            }, "refresh-products").start();
        }
        MutableLiveData<String> ownerUid = new MutableLiveData<>();
        if (user != null) {
            ownerUid.setValue(user.getId());
        }
        accounts = Transformations.switchMap(ownerUid, accountRepository::getAccounts);
        primaryAccount = Transformations.map(accounts, resource -> {
            if (resource.status != Resource.Status.SUCCESS || resource.data == null) {
                return null;
            }
            for (Account account : resource.data) {
                if (account.getType() == AccountType.CHECKING) {
                    return account;
                }
            }
            return null;
        });
        recentTransactions = Transformations.switchMap(primaryAccount, account -> account == null
                ? new MutableLiveData<>(Resource.success(new ArrayList<Transaction>()))
                : transactionRepository.getRecentTransactions(account.getNumber(), RECENT_LIMIT));
        LiveData<Resource<List<Notification>>> notifications =
                Transformations.switchMap(ownerUid, notificationRepository::getNotifications);
        unreadCount = Transformations.map(notifications, resource -> {
            int count = 0;
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                for (Notification notification : resource.data) {
                    if (!notification.isRead()) {
                        count++;
                    }
                }
            }
            return count;
        });
    }

    /** Người dùng đã đăng nhập; null nếu phiên đã mất (Fragment sẽ đưa về Login). */
    @Nullable
    public User getUser() {
        return user;
    }

    public LiveData<Resource<List<Account>>> getAccounts() {
        return accounts;
    }

    /** Tài khoản thanh toán đầu tiên của khách; null khi đang tải hoặc chưa có tài khoản. */
    public LiveData<Account> getPrimaryAccount() {
        return primaryAccount;
    }

    public LiveData<Resource<List<Transaction>>> getRecentTransactions() {
        return recentTransactions;
    }

    public LiveData<Integer> getUnreadCount() {
        return unreadCount;
    }
}
