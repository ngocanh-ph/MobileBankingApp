package com.example.mobilebanking.core;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.data.DebugSettings;
import com.example.mobilebanking.data.LoginPreferences;
import com.example.mobilebanking.data.MockAccountDirectoryRepository;
import com.example.mobilebanking.data.MockBankStore;
import com.example.mobilebanking.data.MockFaceVerifier;
import com.example.mobilebanking.data.MockOtpVerifier;
import com.example.mobilebanking.data.MockTransferFaultInjector;
import com.example.mobilebanking.data.MockAccountRepository;
import com.example.mobilebanking.data.MockBankRepository;
import com.example.mobilebanking.data.MockBeneficiaryRepository;
import com.example.mobilebanking.data.MockPolicyRepository;
import com.example.mobilebanking.data.MockTransferDeviceRepository;
import com.example.mobilebanking.data.MockAuthRepository;
import com.example.mobilebanking.data.MockNotificationRepository;
import com.example.mobilebanking.data.MockTransactionRepository;
import com.example.mobilebanking.domain.repository.AccountDirectoryRepository;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.BankRepository;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.security.FaceVerifier;
import com.example.mobilebanking.domain.security.OtpVerifier;
import com.example.mobilebanking.domain.usecase.TransactionService;
import com.example.mobilebanking.domain.usecase.TransferUseCase;
import java.time.Clock;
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
    private static BeneficiaryRepository beneficiaryRepository;
    private static BankRepository bankRepository;
    private static AccountDirectoryRepository accountDirectoryRepository;
    private static PolicyRepository policyRepository;
    private static TransferDeviceRepository transferDeviceRepository;
    private static DebugSettings debugSettings;
    private static MockBankStore bankStore;
    private static TransferUseCase transferUseCase;
    private static OtpVerifier otpVerifier;
    private static FaceVerifier faceVerifier;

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
            accountRepository = new MockAccountRepository(bankStore());
        }
        return accountRepository;
    }

    @NonNull
    public static synchronized TransactionRepository transactionRepository() {
        if (transactionRepository == null) {
            transactionRepository = new MockTransactionRepository(bankStore());
        }
        return transactionRepository;
    }

    @NonNull
    public static synchronized NotificationRepository notificationRepository() {
        if (notificationRepository == null) {
            notificationRepository = new MockNotificationRepository(bankStore());
        }
        return notificationRepository;
    }

    @NonNull
    public static synchronized BeneficiaryRepository beneficiaryRepository() {
        if (beneficiaryRepository == null) {
            beneficiaryRepository = new MockBeneficiaryRepository();
        }
        return beneficiaryRepository;
    }

    @NonNull
    public static synchronized BankRepository bankRepository() {
        if (bankRepository == null) {
            bankRepository = new MockBankRepository();
        }
        return bankRepository;
    }

    @NonNull
    public static synchronized AccountDirectoryRepository accountDirectoryRepository() {
        if (accountDirectoryRepository == null) {
            accountDirectoryRepository = new MockAccountDirectoryRepository();
        }
        return accountDirectoryRepository;
    }

    @NonNull
    public static synchronized PolicyRepository policyRepository() {
        if (policyRepository == null) {
            policyRepository = new MockPolicyRepository();
        }
        return policyRepository;
    }

    @NonNull
    public static synchronized TransferDeviceRepository transferDeviceRepository() {
        if (transferDeviceRepository == null) {
            transferDeviceRepository = new MockTransferDeviceRepository(debugSettings());
        }
        return transferDeviceRepository;
    }

    /** Kho dữ liệu mock dùng chung và cũng là sổ cái chuyển tiền; thay bằng Firestore khi nối Firebase. */
    @NonNull
    public static synchronized MockBankStore bankStore() {
        if (bankStore == null) {
            bankStore = new MockBankStore();
        }
        return bankStore;
    }

    @NonNull
    public static synchronized TransferUseCase transferUseCase() {
        if (transferUseCase == null) {
            Clock clock = Clock.systemUTC();
            TransactionService service = new TransactionService(bankStore(), clock,
                    new TransferLimitRule(Policy.simulatedDefault()));
            transferUseCase = new TransferUseCase(bankStore(), service, clock,
                    new MockTransferFaultInjector(debugSettings()));
        }
        return transferUseCase;
    }

    @NonNull
    public static synchronized OtpVerifier otpVerifier() {
        if (otpVerifier == null) {
            otpVerifier = new MockOtpVerifier();
        }
        return otpVerifier;
    }

    @NonNull
    public static synchronized FaceVerifier faceVerifier() {
        if (faceVerifier == null) {
            faceVerifier = new MockFaceVerifier();
        }
        return faceVerifier;
    }

    /** Cài đặt chỉ dùng khi phát triển (giả lập thiết bị mới, lỗi giao dịch...). */
    @NonNull
    public static synchronized DebugSettings debugSettings() {
        if (debugSettings == null) {
            debugSettings = new DebugSettings(application);
        }
        return debugSettings;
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
                notificationRepository(), beneficiaryRepository(), bankRepository(), accountDirectoryRepository(),
                policyRepository(), transferDeviceRepository(), transferUseCase(), otpVerifier(), faceVerifier());
    }
}
