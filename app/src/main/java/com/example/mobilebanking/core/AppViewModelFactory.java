package com.example.mobilebanking.core;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.transfer.domain.AccountDirectoryRepository;
import com.example.mobilebanking.account.domain.AccountRepository;
import com.example.mobilebanking.transfer.domain.BankRepository;
import com.example.mobilebanking.transfer.domain.BeneficiaryRepository;
import com.example.mobilebanking.common.domain.PolicyRepository;
import com.example.mobilebanking.transfer.domain.TransferDeviceRepository;
import com.example.mobilebanking.auth.domain.OtpVerifier;
import com.example.mobilebanking.account.domain.RefreshProductsUseCase;
import com.example.mobilebanking.transfer.domain.TransferUseCase;
import com.example.mobilebanking.auth.domain.AuthRepository;
import com.example.mobilebanking.home.domain.NotificationRepository;
import com.example.mobilebanking.history.domain.TransactionRepository;
import com.example.mobilebanking.account.ui.AccountDetailViewModel;
import com.example.mobilebanking.account.ui.AccountListViewModel;
import com.example.mobilebanking.auth.ui.AuthViewModel;
import com.example.mobilebanking.home.ui.HomeViewModel;
import com.example.mobilebanking.profile.ui.ProfileViewModel;
import com.example.mobilebanking.transfer.ui.TransferViewModel;

import java.util.Map;
import java.util.function.Supplier;

/** Factory duy nhất cho mọi ViewModel của app (ServiceLocator cấp các repository). */
public class AppViewModelFactory implements ViewModelProvider.Factory {

    private final AuthRepository auth;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final NotificationRepository notifications;
    private final BeneficiaryRepository beneficiaries;
    private final BankRepository banks;
    private final AccountDirectoryRepository directory;
    private final PolicyRepository policy;
    private final TransferDeviceRepository devices;
    private final TransferUseCase transferUseCase;
    private final OtpVerifier otpVerifier;
    private final RefreshProductsUseCase refreshProducts;
    private final Map<Class<? extends ViewModel>, Supplier<? extends ViewModel>> suppliers;

    public AppViewModelFactory(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                               @NonNull TransactionRepository transactions,
                               @NonNull NotificationRepository notifications,
                               @NonNull BeneficiaryRepository beneficiaries, @NonNull BankRepository banks,
                               @NonNull AccountDirectoryRepository directory, @NonNull PolicyRepository policy,
                               @NonNull TransferDeviceRepository devices, @NonNull TransferUseCase transferUseCase,
                               @NonNull OtpVerifier otpVerifier, @NonNull RefreshProductsUseCase refreshProducts,
                               @NonNull Map<Class<? extends ViewModel>, Supplier<? extends ViewModel>> suppliers) {
        this.auth = auth;
        this.accounts = accounts;
        this.transactions = transactions;
        this.notifications = notifications;
        this.beneficiaries = beneficiaries;
        this.banks = banks;
        this.directory = directory;
        this.policy = policy;
        this.devices = devices;
        this.transferUseCase = transferUseCase;
        this.otpVerifier = otpVerifier;
        this.refreshProducts = refreshProducts;
        this.suppliers = suppliers;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(AuthViewModel.class)) {
            return (T) new AuthViewModel(auth);
        }
        if (modelClass.isAssignableFrom(HomeViewModel.class)) {
            return (T) new HomeViewModel(auth, accounts, transactions, notifications, refreshProducts);
        }
        if (modelClass.isAssignableFrom(AccountListViewModel.class)) {
            return (T) new AccountListViewModel(auth, accounts);
        }
        if (modelClass.isAssignableFrom(AccountDetailViewModel.class)) {
            return (T) new AccountDetailViewModel(accounts, transactions);
        }
        if (modelClass.isAssignableFrom(ProfileViewModel.class)) {
            return (T) new ProfileViewModel(auth);
        }
        if (modelClass.isAssignableFrom(TransferViewModel.class)) {
            return (T) new TransferViewModel(auth, accounts, beneficiaries, banks, directory, policy, devices,
                    transferUseCase, otpVerifier);
        }
        Supplier<? extends ViewModel> supplier = suppliers.get(modelClass);
        if (supplier != null) {
            return (T) supplier.get();
        }
        throw new IllegalArgumentException("ViewModel không được hỗ trợ: " + modelClass.getName());
    }
}
