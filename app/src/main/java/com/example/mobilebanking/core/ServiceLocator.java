package com.example.mobilebanking.core;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.data.LoginPreferences;
import com.example.mobilebanking.data.MockAccountRepository;
import com.example.mobilebanking.data.MockAuthRepository;
import com.example.mobilebanking.data.MockNotificationRepository;
import com.example.mobilebanking.data.MockTransactionRepository;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.NotificationRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;

/**
 * Nơi duy nhất tạo và cấp phát các phụ thuộc (thay cho Hilt). Hiện dùng bản mock;
 * khi nối Firebase chỉ cần đổi lớp cài đặt AuthRepository ở đây.
 */
public final class ServiceLocator {

    private static Application application;
    private static AuthRepository authRepository;
    private static LoginPreferences loginPreferences;
    private static AccountRepository accountRepository;
    private static TransactionRepository transactionRepository;
    private static NotificationRepository notificationRepository;

    private ServiceLocator() {
    }

    public static void init(@NonNull Application app) {
        application = app;
    }

    @NonNull
    public static synchronized AuthRepository authRepository() {
        if (authRepository == null) {
            authRepository = new MockAuthRepository(application);
        }
        return authRepository;
    }

    /** Dùng cho test hoặc khi chuyển sang bản Firebase. */
    public static synchronized void overrideAuthRepository(@NonNull AuthRepository repository) {
        authRepository = repository;
    }

    @NonNull
    public static synchronized AccountRepository accountRepository() {
        if (accountRepository == null) {
            accountRepository = new MockAccountRepository();
        }
        return accountRepository;
    }

    @NonNull
    public static synchronized TransactionRepository transactionRepository() {
        if (transactionRepository == null) {
            transactionRepository = new MockTransactionRepository();
        }
        return transactionRepository;
    }

    @NonNull
    public static synchronized NotificationRepository notificationRepository() {
        if (notificationRepository == null) {
            notificationRepository = new MockNotificationRepository();
        }
        return notificationRepository;
    }

    @NonNull
    public static synchronized LoginPreferences loginPreferences() {
        if (loginPreferences == null) {
            loginPreferences = new LoginPreferences(application);
        }
        return loginPreferences;
    }

    /** Factory dùng chung cho mọi ViewModel. */
    @NonNull
    public static ViewModelProvider.Factory viewModelFactory() {
        return new AppViewModelFactory(authRepository(), accountRepository(), transactionRepository(),
                notificationRepository());
    }
}
