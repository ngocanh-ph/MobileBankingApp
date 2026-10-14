package com.example.mobilebanking.core;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.NotificationRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.feature.account.AccountDetailViewModel;
import com.example.mobilebanking.feature.account.AccountListViewModel;
import com.example.mobilebanking.feature.auth.AuthViewModel;
import com.example.mobilebanking.feature.home.HomeViewModel;
import com.example.mobilebanking.feature.notification.NotificationViewModel;
import com.example.mobilebanking.feature.profile.ProfileViewModel;

/** Factory duy nhất cho mọi ViewModel của app (ServiceLocator cấp các repository). */
public class AppViewModelFactory implements ViewModelProvider.Factory {

    private final AuthRepository auth;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final NotificationRepository notifications;

    public AppViewModelFactory(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                               @NonNull TransactionRepository transactions,
                               @NonNull NotificationRepository notifications) {
        this.auth = auth;
        this.accounts = accounts;
        this.transactions = transactions;
        this.notifications = notifications;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(AuthViewModel.class)) {
            return (T) new AuthViewModel(auth);
        }
        if (modelClass.isAssignableFrom(HomeViewModel.class)) {
            return (T) new HomeViewModel(auth, accounts, transactions, notifications);
        }
        if (modelClass.isAssignableFrom(AccountListViewModel.class)) {
            return (T) new AccountListViewModel(auth, accounts);
        }
        if (modelClass.isAssignableFrom(AccountDetailViewModel.class)) {
            return (T) new AccountDetailViewModel(accounts, transactions);
        }
        if (modelClass.isAssignableFrom(NotificationViewModel.class)) {
            return (T) new NotificationViewModel(auth, notifications);
        }
        if (modelClass.isAssignableFrom(ProfileViewModel.class)) {
            return (T) new ProfileViewModel(auth);
        }
        throw new IllegalArgumentException("ViewModel không được hỗ trợ: " + modelClass.getName());
    }
}
