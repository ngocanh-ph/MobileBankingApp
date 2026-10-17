package com.example.mobilebanking.core;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.domain.repository.AccountDirectoryRepository;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.BankRepository;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.security.FaceVerifier;
import com.example.mobilebanking.domain.security.OtpVerifier;
import com.example.mobilebanking.domain.usecase.TransferUseCase;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.NotificationRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.feature.account.AccountDetailViewModel;
import com.example.mobilebanking.feature.account.AccountListViewModel;
import com.example.mobilebanking.feature.auth.AuthViewModel;
import com.example.mobilebanking.feature.home.HomeViewModel;
import com.example.mobilebanking.feature.notification.NotificationViewModel;
import com.example.mobilebanking.feature.officer.OfficerViewModel;
import com.example.mobilebanking.feature.profile.ProfileViewModel;
import com.example.mobilebanking.feature.transfer.TransferViewModel;
import com.example.mobilebanking.feature.utilities.UtilitiesViewModel;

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
    private final FaceVerifier faceVerifier;
    private final Supplier<OfficerViewModel> officerViewModel;
    private final Supplier<UtilitiesViewModel> utilitiesViewModel;

    public AppViewModelFactory(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                               @NonNull TransactionRepository transactions,
                               @NonNull NotificationRepository notifications,
                               @NonNull BeneficiaryRepository beneficiaries, @NonNull BankRepository banks,
                               @NonNull AccountDirectoryRepository directory, @NonNull PolicyRepository policy,
                               @NonNull TransferDeviceRepository devices, @NonNull TransferUseCase transferUseCase,
                               @NonNull OtpVerifier otpVerifier, @NonNull FaceVerifier faceVerifier,
                               @NonNull Supplier<OfficerViewModel> officerViewModel,
                               @NonNull Supplier<UtilitiesViewModel> utilitiesViewModel) {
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
        this.faceVerifier = faceVerifier;
        this.officerViewModel = officerViewModel;
        this.utilitiesViewModel = utilitiesViewModel;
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
        if (modelClass.isAssignableFrom(TransferViewModel.class)) {
            return (T) new TransferViewModel(auth, accounts, beneficiaries, banks, directory, policy, devices,
                    transferUseCase, otpVerifier, faceVerifier);
        }
        if (modelClass.isAssignableFrom(OfficerViewModel.class)) {
            return (T) officerViewModel.get();
        }
        if (modelClass.isAssignableFrom(UtilitiesViewModel.class)) {
            return (T) utilitiesViewModel.get();
        }
        throw new IllegalArgumentException("ViewModel không được hỗ trợ: " + modelClass.getName());
    }
}
