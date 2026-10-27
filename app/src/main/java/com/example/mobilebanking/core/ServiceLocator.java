package com.example.mobilebanking.core;

import android.app.Application;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.core.security.DeviceId;
import com.example.mobilebanking.data.firebase.FirestoreDocRunner;
import com.example.mobilebanking.data.firebase.FirestoreOrderRepository;
import com.example.mobilebanking.data.firebase.FirestoreTransactionRepository;
import com.example.mobilebanking.data.firebase.FirestoreTransferLedger;
import com.example.mobilebanking.data.firebase.FirebaseAccountDirectoryRepository;
import com.example.mobilebanking.data.firebase.FirebaseAccountRepository;
import com.example.mobilebanking.data.firebase.FirebaseAuditLogRepository;
import com.example.mobilebanking.data.firebase.FirebaseBankRepository;
import com.example.mobilebanking.data.firebase.FirebaseBeneficiaryRepository;
import com.example.mobilebanking.data.firebase.FirebaseBranchRepository;
import com.example.mobilebanking.data.firebase.FirebaseInterestRateRepository;
import com.example.mobilebanking.data.firebase.FirebaseNotificationRepository;
import com.example.mobilebanking.data.firebase.FirebasePolicyRepository;
import com.example.mobilebanking.data.firebase.FirebaseAuthRepository;
import com.example.mobilebanking.data.firebase.FirebaseCredentialStore;
import com.example.mobilebanking.data.firebase.FirebaseCustomerRepository;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.AppChatDataProvider;
import com.example.mobilebanking.data.InMemoryCredentialStore;
import com.example.mobilebanking.data.InMemoryDeviceRepository;
import com.example.mobilebanking.data.KeystoreSecretVault;
import com.example.mobilebanking.data.PrefsSecretStore;
import com.example.mobilebanking.data.SmartOtpVerifier;
import com.example.mobilebanking.data.firebase.FirestoreAuthLockRepository;
import com.example.mobilebanking.domain.repository.AuthLockRepository;
import com.example.mobilebanking.domain.rules.LockoutPolicy;
import com.example.mobilebanking.domain.rules.PinHasher;
import com.example.mobilebanking.domain.security.SecretStore;
import com.example.mobilebanking.domain.security.SecretVault;
import com.example.mobilebanking.data.SecurityPreferences;
import com.example.mobilebanking.domain.model.Device;
import com.example.mobilebanking.domain.repository.DeviceRepository;
import com.example.mobilebanking.domain.repository.SecurityNotifier;
import com.example.mobilebanking.domain.security.CredentialStore;
import com.example.mobilebanking.domain.usecase.ChangePasswordUseCase;
import com.example.mobilebanking.domain.usecase.RemoveDeviceUseCase;
import com.example.mobilebanking.domain.usecase.SmartOtpManager;
import com.example.mobilebanking.domain.usecase.SelfEditProfileUseCase;
import com.example.mobilebanking.domain.usecase.UpdateLimitsUseCase;
import com.example.mobilebanking.domain.usecase.WithdrawUseCase;
import com.example.mobilebanking.domain.usecase.UpdateProfileUseCase;
import com.example.mobilebanking.data.DebugSettings;
import com.example.mobilebanking.data.MockBranchRepository;
import com.example.mobilebanking.data.OrsRoutingService;
import com.example.mobilebanking.data.UserLocationHolder;
import com.example.mobilebanking.domain.chatbot.ChatbotEngine;
import com.example.mobilebanking.domain.chatbot.NoopLlmClient;
import com.example.mobilebanking.domain.map.FallbackRoutingService;
import com.example.mobilebanking.domain.map.RoutingService;
import com.example.mobilebanking.domain.map.StraightLineRoutingService;
import com.example.mobilebanking.domain.repository.BranchRepository;
import com.example.mobilebanking.domain.stats.StatsUseCase;
import com.example.mobilebanking.domain.usecase.LoanRepaymentUseCase;
import com.example.mobilebanking.domain.usecase.RefreshProductsUseCase;
import com.example.mobilebanking.domain.usecase.SettleMaturedSavingUseCase;
import com.example.mobilebanking.feature.account.ProductActionViewModel;
import com.example.mobilebanking.feature.chatbot.ChatViewModel;
import com.example.mobilebanking.feature.history.HistoryViewModel;
import com.example.mobilebanking.feature.loan.LoanDetailViewModel;
import com.example.mobilebanking.feature.profile.PersonalInfoViewModel;
import com.example.mobilebanking.feature.saving.SavingDetailViewModel;
import com.example.mobilebanking.feature.settings.AddBeneficiaryViewModel;
import com.example.mobilebanking.feature.settings.BeneficiaryViewModel;
import com.example.mobilebanking.feature.settings.DevicesViewModel;
import com.example.mobilebanking.feature.profile.SelfEditViewModel;
import com.example.mobilebanking.feature.settings.SettingsActionViewModel;
import com.example.mobilebanking.feature.withdraw.WithdrawViewModel;
import com.example.mobilebanking.feature.settings.SmartOtpManageViewModel;
import com.example.mobilebanking.feature.settings.TransactionLimitViewModel;
import com.example.mobilebanking.feature.statement.StatementViewModel;
import com.example.mobilebanking.feature.stats.StatsViewModel;
import com.example.mobilebanking.feature.map.BranchMapViewModel;
import com.example.mobilebanking.feature.map.RouteViewModel;
import com.example.mobilebanking.data.LoginPreferences;
import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.data.MockAccountDirectoryRepository;
import com.example.mobilebanking.data.MockBillProvider;
import com.example.mobilebanking.data.MockCatalogProvider;
import com.example.mobilebanking.data.MockOrderRepository;
import com.example.mobilebanking.data.FallbackPaymentGateway;
import com.example.mobilebanking.data.MockPaymentGateway;
import com.example.mobilebanking.data.MockTopupProvider;
import com.example.mobilebanking.data.MockVnPayServer;
import com.example.mobilebanking.data.VnPaySandboxGateway;
import com.example.mobilebanking.data.MockAuditLogRepository;
import com.example.mobilebanking.data.MockCustomerRepository;
import com.example.mobilebanking.data.MockInterestRateRepository;
import com.example.mobilebanking.data.MockBankStore;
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
import com.example.mobilebanking.domain.payment.PaymentGateway;
import com.example.mobilebanking.domain.provider.UtilityProviders;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CatalogRepository;
import com.example.mobilebanking.domain.repository.OrderRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.BankRepository;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.security.OtpVerifier;
import com.example.mobilebanking.domain.usecase.CreateCustomerUseCase;
import com.example.mobilebanking.domain.usecase.GatewayDepositUseCase;
import com.example.mobilebanking.domain.usecase.PayUtilityUseCase;
import com.example.mobilebanking.domain.usecase.CreateLoanUseCase;
import com.example.mobilebanking.domain.usecase.OpenAccountUseCase;
import com.example.mobilebanking.domain.usecase.TransactionService;
import com.example.mobilebanking.domain.usecase.UpdateInterestRateUseCase;
import com.example.mobilebanking.feature.officer.OfficerViewModel;
import com.example.mobilebanking.feature.utilities.UtilitiesViewModel;
import com.example.mobilebanking.domain.usecase.TransferUseCase;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.NotificationRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.domain.repository.TransferLedger;

/**
 * Nơi duy nhất tạo và cấp phát các phụ thuộc (thay cho Hilt). Cờ {@code USE_FIREBASE} (local.properties, qua
 * BuildConfig) chọn giữa MockXxxRepository (bộ nhớ, demo offline, unit test) và FirebaseXxxRepository (Firebase Spark).
 * Thiếu google-services.json thì tự quay về mock dù cờ bật.
 */
public final class ServiceLocator {

    private static Application application;
    private static Boolean useFirebase;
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
    private static TransferLedger ledger;
    private static SecretVault secretVault;
    private static SecretStore secretStore;
    private static AuthLockRepository authLockRepository;
    private static volatile Policy lockPolicySource = Policy.simulatedDefault();
    private static volatile boolean lockPolicyLoaded;
    private static FirestoreTransferLedger firestoreLedger;
    private static DebugSettings debugSettings;
    private static MockBankStore bankStore;
    private static TransferUseCase transferUseCase;
    private static TransactionService transactionService;
    private static OtpVerifier otpVerifier;
    private static CustomerRepository customerRepository;
    private static AuditLogRepository auditLogRepository;
    private static InterestRateRepository interestRateRepository;
    private static CreateCustomerUseCase createCustomerUseCase;
    private static OpenAccountUseCase openAccountUseCase;
    private static CreateLoanUseCase createLoanUseCase;
    private static UpdateInterestRateUseCase updateInterestRateUseCase;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static MockTopupProvider topupProvider;
    private static MockCatalogProvider catalogProvider;
    private static OrderRepository orderRepository;
    private static PayUtilityUseCase payUtilityUseCase;
    private static BranchRepository branchRepository;
    private static StatsUseCase statsUseCase;
    private static SettleMaturedSavingUseCase settleSavingUseCase;
    private static LoanRepaymentUseCase loanRepaymentUseCase;
    private static RefreshProductsUseCase refreshProductsUseCase;
    private static RoutingService routingService;
    private static UserLocationHolder userLocationHolder;
    private static FallbackPaymentGateway paymentGateway;
    private static GatewayDepositUseCase gatewayDepositUseCase;
    private static CredentialStore credentialStore;
    private static SmartOtpManager smartOtpManager;
    private static DeviceRepository deviceRepository;
    private static SecurityNotifier securityNotifier;
    private static SecurityPreferences securityPreferences;
    private static ChangePasswordUseCase changePasswordUseCase;
    private static UpdateLimitsUseCase updateLimitsUseCase;
    private static SelfEditProfileUseCase selfEditProfileUseCase;
    private static WithdrawUseCase withdrawUseCase;
    private static UpdateProfileUseCase updateProfileUseCase;
    private static com.example.mobilebanking.domain.usecase.UnlockCustomerUseCase unlockCustomerUseCase;
    private static com.example.mobilebanking.domain.usecase.LockCustomerUseCase lockCustomerUseCase;
    private static RemoveDeviceUseCase removeDeviceUseCase;

    private ServiceLocator() {
    }

    public static void init(@NonNull Application app) {
        application = app;
    }

    /** true khi chạy bằng Firebase: cờ USE_FIREBASE bật và Firebase đã được cấu hình (có google-services.json). */
    public static synchronized boolean useFirebase() {
        if (useFirebase == null) {
            useFirebase = BuildConfig.USE_FIREBASE && FirebaseEnv.isAvailable(application);
        }
        return useFirebase;
    }

    @NonNull
    public static synchronized AuthRepository authRepository() {
        if (authRepository == null) {
            if (useFirebase()) {
                authRepository = new FirebaseAuthRepository(application, FirebaseEnv.auth(), FirebaseEnv.db(),
                        (FirebaseCustomerRepository) customerRepository(), credentialStore(), smartOtpManager(),
                        securityPreferences(), deviceRepository(), securityNotifier(), auditLogRepository());
            } else {
                authRepository = new MockAuthRepository(application, (MockCustomerRepository) customerRepository(),
                        credentialStore(), smartOtpManager());
            }
        }
        return authRepository;
    }

    /** Mật khẩu đăng nhập và cờ phải đổi mật khẩu: Firebase Auth + users/{uid}, hoặc mock trong bộ nhớ. */
    @NonNull
    public static synchronized CredentialStore credentialStore() {
        if (credentialStore == null) {
            credentialStore = useFirebase()
                    ? new FirebaseCredentialStore(FirebaseEnv.auth(), FirebaseEnv.db())
                    : new InMemoryCredentialStore();
        }
        return credentialStore;
    }

    /** Smart OTP mức mock: PIN băm có salt trong SharedPreferences, đổi PIN, hủy kích hoạt. */
    @NonNull
    public static synchronized SmartOtpManager smartOtpManager() {
        if (smartOtpManager == null) {
            smartOtpManager = new SmartOtpManager(secretStore(), secretVault(), new PinHasher(),
                    authLockRepository(), ServiceLocator::lockoutPolicy, auditLogRepository(), Clock.systemUTC(),
                    SECURE_RANDOM);
        }
        return smartOtpManager;
    }

    /** Hộp khóa Keystore bọc secret Smart OTP và bộ đếm sai. */
    @NonNull
    public static synchronized SecretVault secretVault() {
        if (secretVault == null) {
            secretVault = new KeystoreSecretVault("mav_smart_otp_vault_v1");
        }
        return secretVault;
    }

    @NonNull
    public static synchronized SecretStore secretStore() {
        if (secretStore == null) {
            secretStore = new PrefsSecretStore(application, secretVault());
        }
        return secretStore;
    }

    /** Bản sao bộ đếm sai trên users/{uid} (Firebase) hoặc không đồng bộ gì (mock). */
    @NonNull
    public static synchronized AuthLockRepository authLockRepository() {
        if (authLockRepository == null) {
            authLockRepository = useFirebase() ? new FirestoreAuthLockRepository(FirebaseEnv.db())
                    : AuthLockRepository.NONE;
        }
        return authLockRepository;
    }

    /**
     * Ngưỡng khóa lấy từ policy/main (otpMaxAttempts, lockMinutes). Chưa tải được, hoặc giá trị không hợp lệ (0, âm, quá
     * lớn) thì dùng mặc định 5 lần / 15 phút; nguồn được ghi vào log MAV_LOCK.
     */
    @NonNull
    public static LockoutPolicy lockoutPolicy() {
        if (!lockPolicyLoaded) {
            return new LockoutPolicy(LockoutPolicy.DEFAULT_MAX_ATTEMPTS, LockoutPolicy.DEFAULT_LOCK_MINUTES,
                    LockoutPolicy.SOURCE_DEFAULT + " (policy/main chưa tải)");
        }
        Policy policy = lockPolicySource;
        return LockoutPolicy.fromPolicyValues(policy.getOtpMaxAttempts(), policy.getLockMinutes());
    }

    /** Nạp policy/main để lấy ngưỡng khóa; gọi sau khi đăng nhập (cần quyền đọc). An toàn khi gọi nhiều lần. */
    public static void refreshLockPolicy() {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            androidx.lifecycle.LiveData<com.example.mobilebanking.core.Resource<Policy>> source =
                    policyRepository().getPolicy();
            source.observeForever(new androidx.lifecycle.Observer<com.example.mobilebanking.core.Resource<Policy>>() {
                @Override
                public void onChanged(com.example.mobilebanking.core.Resource<Policy> resource) {
                    if (resource.status == com.example.mobilebanking.core.Resource.Status.SUCCESS
                            && resource.data != null) {
                        lockPolicySource = resource.data;
                        lockPolicyLoaded = true;
                        com.example.mobilebanking.core.MavLock.d("[policy] đã tải policy/main otpMaxAttempts="
                                + resource.data.getOtpMaxAttempts() + " lockMinutes=" + resource.data.getLockMinutes()
                                + " -> ngưỡng dùng: " + lockoutPolicy().getMaxAttempts() + " lần / "
                                + lockoutPolicy().getLockMinutes() + " phút, nguồn " + lockoutPolicy().getSource());
                    }
                    if (resource.status == com.example.mobilebanking.core.Resource.Status.ERROR) {
                        com.example.mobilebanking.core.MavLock.d("[policy] đọc policy/main LỖI: " + resource.message
                                + " -> dùng ngưỡng mặc định");
                    }
                    if (resource.status != com.example.mobilebanking.core.Resource.Status.LOADING) {
                        source.removeObserver(this);
                    }
                }
            });
        });
    }

    @NonNull
    public static synchronized DeviceRepository deviceRepository() {
        if (deviceRepository == null && useFirebase()) {
            deviceRepository = new com.example.mobilebanking.data.firebase.FirebaseDeviceRepository(FirebaseEnv.db(),
                    DeviceId.get(application), Clock.systemUTC());
        }
        if (deviceRepository == null) {
            InMemoryDeviceRepository memory = new InMemoryDeviceRepository(DeviceId.get(application),
                    android.os.Build.MODEL == null || android.os.Build.MODEL.isEmpty() ? "Thiết bị của bạn"
                            : android.os.Build.MODEL, "TP.HCM", Clock.systemUTC());
            memory.seed(MockAuthRepository.CUSTOMER_UID, new Device("dev-pixel7", "Google Pixel 7", "Hà Nội",
                    java.time.Instant.parse("2026-10-06T14:14:00Z"), false));
            memory.seed(MockAuthRepository.CUSTOMER_UID, new Device("dev-redmi12", "Xiaomi Redmi Note 12",
                    "Đà Nẵng", java.time.Instant.parse("2026-09-28T02:02:00Z"), false));
            deviceRepository = memory;
        }
        return deviceRepository;
    }

    /** Cảnh báo SECURITY_ALERT cho khách: ghi vào notifications của khách qua sổ cái. */
    @NonNull
    public static synchronized SecurityNotifier securityNotifier() {
        if (securityNotifier == null) {
            securityNotifier = (userId, title, body) -> {
                try {
                    java.time.Instant now = java.time.Instant.now();
                    ledger().addNotification(userId, new com.example.mobilebanking.domain.model.Notification(
                            "ntf-sec-" + java.util.UUID.randomUUID(),
                            com.example.mobilebanking.domain.model.Notification.Type.SECURITY_ALERT, title, body, now,
                            false, null));
                } catch (RuntimeException e) {
                    android.util.Log.w("SecurityNotifier", "Không gửi được cảnh báo", e);
                }
            };
        }
        return securityNotifier;
    }

    @NonNull
    public static synchronized SecurityPreferences securityPreferences() {
        if (securityPreferences == null) {
            securityPreferences = new SecurityPreferences(application);
        }
        return securityPreferences;
    }

    @NonNull
    public static synchronized ChangePasswordUseCase changePasswordUseCase() {
        if (changePasswordUseCase == null) {
            changePasswordUseCase = new ChangePasswordUseCase(credentialStore(), auditLogRepository(),
                    Clock.systemUTC());
        }
        return changePasswordUseCase;
    }

    @NonNull
    public static synchronized WithdrawUseCase withdrawUseCase() {
        if (withdrawUseCase == null) {
            withdrawUseCase = new WithdrawUseCase(ledger(), transactionService(), Clock.systemUTC());
        }
        return withdrawUseCase;
    }

    @NonNull
    public static synchronized SelfEditProfileUseCase selfEditProfileUseCase() {
        if (selfEditProfileUseCase == null) {
            selfEditProfileUseCase = new SelfEditProfileUseCase(customerRepository(), Clock.systemUTC(),
                    securityNotifier());
        }
        return selfEditProfileUseCase;
    }

    @NonNull
    public static synchronized UpdateLimitsUseCase updateLimitsUseCase() {
        if (updateLimitsUseCase == null) {
            updateLimitsUseCase = new UpdateLimitsUseCase(ledger(), auditLogRepository(), Clock.systemUTC());
        }
        return updateLimitsUseCase;
    }

    @NonNull
    public static synchronized com.example.mobilebanking.domain.usecase.UnlockCustomerUseCase unlockCustomerUseCase() {
        if (unlockCustomerUseCase == null) {
            unlockCustomerUseCase = new com.example.mobilebanking.domain.usecase.UnlockCustomerUseCase(
                    customerRepository(), auditLogRepository(), Clock.systemUTC(), securityNotifier());
        }
        return unlockCustomerUseCase;
    }

    @NonNull
    public static synchronized com.example.mobilebanking.domain.usecase.LockCustomerUseCase lockCustomerUseCase() {
        if (lockCustomerUseCase == null) {
            lockCustomerUseCase = new com.example.mobilebanking.domain.usecase.LockCustomerUseCase(
                    customerRepository(), auditLogRepository(), Clock.systemUTC(), securityNotifier());
        }
        return lockCustomerUseCase;
    }

    private static com.example.mobilebanking.domain.repository.KycRepository kycRepository;
    private static com.example.mobilebanking.domain.usecase.FaceVerifyUseCase faceVerifyUseCase;
    private static com.example.mobilebanking.domain.usecase.ReEnrollFaceUseCase reEnrollFaceUseCase;

    /** Hồ sơ khuôn mặt kyc/{uid}: Firestore khi USE_FIREBASE, ngược lại bản rỗng trong bộ nhớ. */
    @NonNull
    public static synchronized com.example.mobilebanking.domain.repository.KycRepository kycRepository() {
        if (kycRepository == null) {
            kycRepository = useFirebase()
                    ? new com.example.mobilebanking.data.firebase.FirebaseKycRepository(FirebaseEnv.db())
                    : new com.example.mobilebanking.data.MockKycRepository();
        }
        return kycRepository;
    }

    @NonNull
    public static synchronized com.example.mobilebanking.domain.usecase.FaceVerifyUseCase faceVerifyUseCase() {
        if (faceVerifyUseCase == null) {
            faceVerifyUseCase = new com.example.mobilebanking.domain.usecase.FaceVerifyUseCase(kycRepository(),
                    auditLogRepository(), Clock.systemUTC());
        }
        return faceVerifyUseCase;
    }

    @NonNull
    public static synchronized com.example.mobilebanking.domain.usecase.ReEnrollFaceUseCase reEnrollFaceUseCase() {
        if (reEnrollFaceUseCase == null) {
            reEnrollFaceUseCase = new com.example.mobilebanking.domain.usecase.ReEnrollFaceUseCase(
                    customerRepository(), kycRepository(), auditLogRepository(), Clock.systemUTC());
        }
        return reEnrollFaceUseCase;
    }

    @NonNull
    public static synchronized UpdateProfileUseCase updateProfileUseCase() {
        if (updateProfileUseCase == null) {
            updateProfileUseCase = new UpdateProfileUseCase(customerRepository(), auditLogRepository(),
                    Clock.systemUTC(), deviceRepository(), securityNotifier());
        }
        return updateProfileUseCase;
    }

    @NonNull
    public static synchronized RemoveDeviceUseCase removeDeviceUseCase() {
        if (removeDeviceUseCase == null) {
            removeDeviceUseCase = new RemoveDeviceUseCase(deviceRepository(), auditLogRepository(), Clock.systemUTC());
        }
        return removeDeviceUseCase;
    }

    @NonNull
    public static synchronized CustomerRepository customerRepository() {
        if (customerRepository == null) {
            customerRepository = useFirebase()
                    ? new FirebaseCustomerRepository(application, FirebaseEnv.db())
                    : new MockCustomerRepository(Clock.systemUTC(), auditLogRepository());
        }
        return customerRepository;
    }

    @NonNull
    public static synchronized AuditLogRepository auditLogRepository() {
        if (auditLogRepository == null) {
            auditLogRepository = useFirebase()
                    ? new FirebaseAuditLogRepository(application, FirebaseEnv.db())
                    : new MockAuditLogRepository(Clock.systemUTC());
        }
        return auditLogRepository;
    }

    @NonNull
    public static synchronized InterestRateRepository interestRateRepository() {
        if (interestRateRepository == null) {
            interestRateRepository = useFirebase()
                    ? new FirebaseInterestRateRepository(FirebaseEnv.db())
                    : new MockInterestRateRepository(Clock.systemUTC());
        }
        return interestRateRepository;
    }

    @NonNull
    public static synchronized CreateCustomerUseCase createCustomerUseCase() {
        if (createCustomerUseCase == null) {
            createCustomerUseCase = new CreateCustomerUseCase(customerRepository(), kycRepository(),
                    auditLogRepository(), Clock.systemUTC(), SECURE_RANDOM);
        }
        return createCustomerUseCase;
    }

    @NonNull
    public static synchronized OpenAccountUseCase openAccountUseCase() {
        if (openAccountUseCase == null) {
            openAccountUseCase = new OpenAccountUseCase(accountRepository(), customerRepository(),
                    interestRateRepository(), auditLogRepository(), transactionService(), Clock.systemUTC(),
                    SECURE_RANDOM);
        }
        return openAccountUseCase;
    }

    @NonNull
    public static synchronized CreateLoanUseCase createLoanUseCase() {
        if (createLoanUseCase == null) {
            createLoanUseCase = new CreateLoanUseCase(accountRepository(), customerRepository(),
                    auditLogRepository(), transactionService(), Clock.systemUTC(), SECURE_RANDOM);
        }
        return createLoanUseCase;
    }

    @NonNull
    public static synchronized UpdateInterestRateUseCase updateInterestRateUseCase() {
        if (updateInterestRateUseCase == null) {
            updateInterestRateUseCase = new UpdateInterestRateUseCase(interestRateRepository(),
                    auditLogRepository(), accountRepository(), ledger(), Clock.systemUTC());
        }
        return updateInterestRateUseCase;
    }

    /** Dùng cho test hoặc khi chuyển sang bản Firebase. */
    public static synchronized void overrideAuthRepository(@NonNull AuthRepository repository) {
        authRepository = repository;
    }

    @NonNull
    public static synchronized AccountRepository accountRepository() {
        if (accountRepository == null) {
            accountRepository = useFirebase()
                    ? new FirebaseAccountRepository(FirebaseEnv.db(), Clock.systemUTC())
                    : new MockAccountRepository(bankStore());
        }
        return accountRepository;
    }

    @NonNull
    public static synchronized TransactionRepository transactionRepository() {
        if (transactionRepository == null) {
            transactionRepository = useFirebase()
                    ? new FirestoreTransactionRepository(FirebaseEnv.db(), statsUseCase(), () -> {
                        User current = authRepository().getCurrentUser();
                        return current == null ? null : current.getId();
                    })
                    : new MockTransactionRepository(bankStore(), statsUseCase());
        }
        return transactionRepository;
    }

    @NonNull
    public static synchronized NotificationRepository notificationRepository() {
        if (notificationRepository == null) {
            notificationRepository = useFirebase()
                    ? new FirebaseNotificationRepository(FirebaseEnv.db())
                    : new MockNotificationRepository(bankStore());
        }
        return notificationRepository;
    }

    @NonNull
    public static synchronized BeneficiaryRepository beneficiaryRepository() {
        if (beneficiaryRepository == null) {
            beneficiaryRepository = useFirebase()
                    ? new FirebaseBeneficiaryRepository(FirebaseEnv.db(), Clock.systemUTC())
                    : new MockBeneficiaryRepository();
        }
        return beneficiaryRepository;
    }

    @NonNull
    public static synchronized BankRepository bankRepository() {
        if (bankRepository == null) {
            bankRepository = useFirebase()
                    ? new FirebaseBankRepository(FirebaseEnv.db())
                    : new MockBankRepository();
        }
        return bankRepository;
    }

    @NonNull
    public static synchronized AccountDirectoryRepository accountDirectoryRepository() {
        if (accountDirectoryRepository == null) {
            accountDirectoryRepository = useFirebase()
                    ? new FirebaseAccountDirectoryRepository(FirebaseEnv.db())
                    : new MockAccountDirectoryRepository();
        }
        return accountDirectoryRepository;
    }

    @NonNull
    public static synchronized PolicyRepository policyRepository() {
        if (policyRepository == null) {
            policyRepository = useFirebase()
                    ? new FirebasePolicyRepository(FirebaseEnv.db())
                    : new MockPolicyRepository();
        }
        return policyRepository;
    }

    @NonNull
    public static synchronized TransferDeviceRepository transferDeviceRepository() {
        if (transferDeviceRepository == null) {
            transferDeviceRepository = useFirebase()
                    ? new com.example.mobilebanking.data.DeviceBackedTransferDeviceRepository(deviceRepository(),
                            DeviceId.get(application), () -> debugSettings().isSimulateNewDevice())
                    : new MockTransferDeviceRepository(debugSettings());
        }
        return transferDeviceRepository;
    }

    /**
     * Sổ cái duy nhất cho mọi dòng tiền: Firestore (runTransaction) khi chạy bằng Firebase, hoặc kho mock trong bộ nhớ.
     * Mọi use case dòng tiền nhận sổ cái này nên không có đường ghi tiền nào khác.
     */
    @NonNull
    public static synchronized TransferLedger ledger() {
        if (ledger == null) {
            ledger = useFirebase() ? firestoreLedger() : bankStore();
        }
        return ledger;
    }

    @NonNull
    private static synchronized FirestoreTransferLedger firestoreLedger() {
        if (firestoreLedger == null) {
            firestoreLedger = new FirestoreTransferLedger(new FirestoreDocRunner(FirebaseEnv.db()),
                    Clock.systemUTC(), () -> authRepository().getCurrentUser(), () -> DeviceId.get(application));
        }
        return firestoreLedger;
    }

    /** Kho dữ liệu mock dùng chung và cũng là sổ cái chuyển tiền của chế độ mock. */
    @NonNull
    public static synchronized MockBankStore bankStore() {
        if (bankStore == null) {
            bankStore = new MockBankStore();
        }
        return bankStore;
    }

    @NonNull
    public static synchronized MockTopupProvider topupProvider() {
        if (topupProvider == null) {
            topupProvider = new MockTopupProvider();
        }
        return topupProvider;
    }

    /** Danh mục mock (vé máy bay, suất chiếu, khách sạn, sản phẩm): vừa là nhà cung cấp vừa là kho tồn. */
    @NonNull
    public static synchronized MockCatalogProvider catalogProvider() {
        if (catalogProvider == null) {
            catalogProvider = new MockCatalogProvider(Clock.systemUTC(), SECURE_RANDOM);
        }
        return catalogProvider;
    }

    @NonNull
    public static CatalogRepository catalogRepository() {
        return catalogProvider();
    }

    @NonNull
    public static synchronized OrderRepository orderRepository() {
        if (orderRepository == null) {
            orderRepository = useFirebase()
                    ? new FirestoreOrderRepository(firestoreLedger(), FirebaseEnv.db())
                    : new MockOrderRepository();
        }
        return orderRepository;
    }

    /** Thanh toán tiện ích đi qua đúng TransactionService dùng chung, không có đường tiền riêng. */
    @NonNull
    public static synchronized PayUtilityUseCase payUtilityUseCase() {
        if (payUtilityUseCase == null) {
            payUtilityUseCase = new PayUtilityUseCase(ledger(), transactionService(),
                    new UtilityProviders(new MockBillProvider(), topupProvider(), catalogProvider()),
                    orderRepository(), Clock.systemUTC());
        }
        return payUtilityUseCase;
    }

    /**
     * Cổng nạp tiền: VNPay sandbox thật khi USE_VNPAY_SANDBOX bật, có khóa và có mạng; ngược lại mock. Khóa đọc từ
     * local.properties qua BuildConfig (không hardcode, không ghi log).
     */
    @NonNull
    public static synchronized FallbackPaymentGateway paymentGateway() {
        if (paymentGateway == null) {
            paymentGateway = new FallbackPaymentGateway(
                    new VnPaySandboxGateway(BuildConfig.VNPAY_TMN_CODE, BuildConfig.VNPAY_HASH_SECRET,
                            Clock.systemUTC()),
                    new MockPaymentGateway(BuildConfig.VNPAY_TMN_CODE, BuildConfig.VNPAY_HASH_SECRET,
                            Clock.systemUTC()),
                    new MockVnPayServer(BuildConfig.VNPAY_TMN_CODE, BuildConfig.VNPAY_HASH_SECRET),
                    BuildConfig.USE_VNPAY_SANDBOX, ServiceLocator::isOnline);
        }
        return paymentGateway;
    }

    private static boolean isOnline() {
        ConnectivityManager cm = application.getSystemService(ConnectivityManager.class);
        if (cm == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    @NonNull
    public static synchronized GatewayDepositUseCase gatewayDepositUseCase() {
        if (gatewayDepositUseCase == null) {
            gatewayDepositUseCase = new GatewayDepositUseCase(paymentGateway(), transactionService(), ledger());
        }
        return gatewayDepositUseCase;
    }

    /** TransactionService duy nhất cho mọi dòng tiền: chuyển tiền, nạp ban đầu, giải ngân. */
    @NonNull
    public static synchronized TransactionService transactionService() {
        if (transactionService == null) {
            transactionService = new TransactionService(ledger(), Clock.systemUTC(),
                    new TransferLimitRule(Policy.simulatedDefault()));
        }
        return transactionService;
    }

    @NonNull
    public static synchronized TransferUseCase transferUseCase() {
        if (transferUseCase == null) {
            transferUseCase = new TransferUseCase(ledger(), transactionService(), Clock.systemUTC(),
                    new MockTransferFaultInjector(debugSettings()));
        }
        return transferUseCase;
    }

    @NonNull
    public static synchronized OtpVerifier otpVerifier() {
        if (otpVerifier == null) {
            otpVerifier = new SmartOtpVerifier(smartOtpManager(), () -> debugSettings().isAllowFixedOtp());
        }
        return otpVerifier;
    }

    private static com.example.mobilebanking.data.face.TfliteFaceEmbedder faceEmbedder;
    private static com.example.mobilebanking.data.face.FacePipeline facePipeline;

    /** Model TFLite nhận diện mặt; thiếu file trong assets thì {@code isAvailable()} là false. */
    @NonNull
    public static synchronized com.example.mobilebanking.data.face.TfliteFaceEmbedder faceEmbedder() {
        if (faceEmbedder == null) {
            faceEmbedder = new com.example.mobilebanking.data.face.TfliteFaceEmbedder(application);
        }
        return faceEmbedder;
    }

    /** Đường ống ảnh tĩnh (enroll, so khớp): ML Kit chế độ chính xác, căn chỉnh, TFLite. */
    @NonNull
    public static synchronized com.example.mobilebanking.data.face.FacePipeline facePipeline() {
        if (facePipeline == null) {
            facePipeline = new com.example.mobilebanking.data.face.FacePipeline(
                    new com.example.mobilebanking.data.face.MlKitFaceDetector(true), faceEmbedder());
        }
        return facePipeline;
    }

    /** Ngưỡng cosine từ policy/main.faceMatchThreshold; policy chưa tải thì dùng mặc định. */
    public static double faceMatchThreshold() {
        return lockPolicyLoaded
                ? lockPolicySource.getFaceMatchThreshold()
                : com.example.mobilebanking.domain.face.FaceMath.DEFAULT_MATCH_THRESHOLD;
    }

    /** Ngưỡng một lần cần sinh trắc từ policy/main (cho câu chữ ở màn khuôn mặt); chưa tải thì dùng mặc định. */
    public static long biometricPerTxnThreshold() {
        return lockPolicySource.getBiometricPerTxn();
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

    @NonNull
    public static synchronized StatsUseCase statsUseCase() {
        if (statsUseCase == null) {
            statsUseCase = new StatsUseCase(Clock.systemUTC());
        }
        return statsUseCase;
    }

    /** Đáo hạn lười và tất toán trước hạn sổ tiết kiệm: tiền đi qua TransactionService.credit. */
    @NonNull
    public static synchronized SettleMaturedSavingUseCase settleSavingUseCase() {
        if (settleSavingUseCase == null) {
            settleSavingUseCase = new SettleMaturedSavingUseCase(ledger(), accountRepository(),
                    transactionService(), interestRateRepository(), Clock.systemUTC());
        }
        return settleSavingUseCase;
    }

    /** Trả nợ khoản vay qua TransactionService.pay, kèm đánh dấu quá hạn và nhắc nợ khi mở app. */
    @NonNull
    public static synchronized LoanRepaymentUseCase loanRepaymentUseCase() {
        if (loanRepaymentUseCase == null) {
            loanRepaymentUseCase = new LoanRepaymentUseCase(ledger(), accountRepository(), transactionService(),
                    Clock.systemUTC());
        }
        return loanRepaymentUseCase;
    }

    @NonNull
    public static synchronized RefreshProductsUseCase refreshProductsUseCase() {
        if (refreshProductsUseCase == null) {
            refreshProductsUseCase = new RefreshProductsUseCase(settleSavingUseCase(), loanRepaymentUseCase());
        }
        return refreshProductsUseCase;
    }

    @NonNull
    public static synchronized BranchRepository branchRepository() {
        if (branchRepository == null) {
            branchRepository = useFirebase()
                    ? new FirebaseBranchRepository(FirebaseEnv.db())
                    : new MockBranchRepository();
        }
        return branchRepository;
    }

    /** Chỉ đường đi bộ: OpenRouteService (key từ local.properties), lỗi hoặc thiếu key thì ước tính đường thẳng. */
    @NonNull
    public static synchronized RoutingService routingService() {
        if (routingService == null) {
            routingService = new FallbackRoutingService(new OrsRoutingService(BuildConfig.ORS_API_KEY),
                    new StraightLineRoutingService());
        }
        return routingService;
    }

    /** Vị trí người dùng chỉ giữ trong bộ nhớ, dùng chung giữa bản đồ và chatbot. */
    @NonNull
    public static synchronized UserLocationHolder userLocationHolder() {
        if (userLocationHolder == null) {
            userLocationHolder = new UserLocationHolder();
        }
        return userLocationHolder;
    }

    /** Factory dùng chung cho mọi ViewModel. */
    @NonNull
    public static ViewModelProvider.Factory viewModelFactory() {
        Map<Class<? extends ViewModel>, Supplier<? extends ViewModel>> suppliers = new HashMap<>();
        suppliers.put(OfficerViewModel.class, () -> new OfficerViewModel(authRepository(), customerRepository(),
                accountRepository(), interestRateRepository(), auditLogRepository(), createCustomerUseCase(),
                openAccountUseCase(), createLoanUseCase(), updateProfileUseCase(), updateInterestRateUseCase(),
                unlockCustomerUseCase(), lockCustomerUseCase()));
        suppliers.put(UtilitiesViewModel.class, () -> new UtilitiesViewModel(authRepository(), accountRepository(),
                policyRepository(), transferDeviceRepository(), payUtilityUseCase(), gatewayDepositUseCase(),
                catalogRepository(), topupProvider(), otpVerifier(), paymentGateway()));
        suppliers.put(BranchMapViewModel.class,
                () -> new BranchMapViewModel(branchRepository(), userLocationHolder(), Clock.systemUTC(),
                        routingService()));
        suppliers.put(RouteViewModel.class, () -> new RouteViewModel(branchRepository(), routingService()));
        suppliers.put(ChatViewModel.class, () -> new ChatViewModel(new ChatbotEngine(new AppChatDataProvider(
                authRepository(), accountRepository(), transactionRepository(), interestRateRepository(), branchRepository(),
                userLocationHolder(), routingService()), new NoopLlmClient())));
        registerProductViewModels(suppliers);
        return new AppViewModelFactory(authRepository(), accountRepository(), transactionRepository(),
                notificationRepository(), beneficiaryRepository(), bankRepository(), accountDirectoryRepository(),
                policyRepository(), transferDeviceRepository(), transferUseCase(), otpVerifier(),
                refreshProductsUseCase(), suppliers);
    }

    private static void registerProductViewModels(Map<Class<? extends ViewModel>, Supplier<? extends ViewModel>> suppliers) {
        suppliers.put(StatsViewModel.class, () -> new StatsViewModel(authRepository(), accountRepository(),
                transactionRepository(), statsUseCase()));
        suppliers.put(SavingDetailViewModel.class,
                () -> new SavingDetailViewModel(accountRepository(), policyRepository(),
                        interestRateRepository()));
        suppliers.put(LoanDetailViewModel.class, () -> new LoanDetailViewModel(accountRepository()));
        suppliers.put(ProductActionViewModel.class, () -> new ProductActionViewModel(authRepository(),
                accountRepository(), policyRepository(), transferDeviceRepository(), loanRepaymentUseCase(),
                settleSavingUseCase(), otpVerifier()));
        suppliers.put(HistoryViewModel.class, () -> new HistoryViewModel(authRepository(), accountRepository(),
                transactionRepository(), Clock.systemUTC()));
        suppliers.put(PersonalInfoViewModel.class,
                () -> new PersonalInfoViewModel(authRepository(), customerRepository()));
        suppliers.put(WithdrawViewModel.class, () -> new WithdrawViewModel(authRepository(), accountRepository(),
                policyRepository(), transferDeviceRepository(), withdrawUseCase(), otpVerifier()));
        suppliers.put(SelfEditViewModel.class, () -> new SelfEditViewModel(authRepository(), customerRepository(),
                otpVerifier(), selfEditProfileUseCase()));
        suppliers.put(TransactionLimitViewModel.class, () -> new TransactionLimitViewModel(authRepository(),
                accountRepository(), policyRepository(), Clock.systemUTC()));
        suppliers.put(SettingsActionViewModel.class, () -> new SettingsActionViewModel(authRepository(),
                policyRepository(), otpVerifier(), updateLimitsUseCase()));
        suppliers.put(com.example.mobilebanking.feature.ekyc.EkycLabViewModel.class,
                () -> new com.example.mobilebanking.feature.ekyc.EkycLabViewModel(facePipeline(),
                        new com.example.mobilebanking.data.face.MlKitFaceDetector(false), faceMatchThreshold()));
        suppliers.put(com.example.mobilebanking.feature.officer.ReEnrollFaceViewModel.class,
                () -> new com.example.mobilebanking.feature.officer.ReEnrollFaceViewModel(authRepository(),
                        reEnrollFaceUseCase()));
        suppliers.put(com.example.mobilebanking.feature.officer.ReEnrollScanViewModel.class,
                () -> new com.example.mobilebanking.feature.officer.ReEnrollScanViewModel(facePipeline(),
                        new com.example.mobilebanking.data.face.MlKitFaceDetector(false)));
        suppliers.put(com.example.mobilebanking.feature.authstep.FaceVerifyViewModel.class,
                () -> new com.example.mobilebanking.feature.authstep.FaceVerifyViewModel(facePipeline(),
                        new com.example.mobilebanking.data.face.MlKitFaceDetector(false), faceVerifyUseCase(),
                        faceMatchThreshold()));
        suppliers.put(DevicesViewModel.class,
                () -> new DevicesViewModel(authRepository(), deviceRepository(), removeDeviceUseCase()));
        suppliers.put(SmartOtpManageViewModel.class, () -> new SmartOtpManageViewModel(authRepository(),
                smartOtpManager(), credentialStore(), securityPreferences(), deviceRepository()));
        suppliers.put(BeneficiaryViewModel.class,
                () -> new BeneficiaryViewModel(authRepository(), beneficiaryRepository()));
        suppliers.put(AddBeneficiaryViewModel.class, () -> new AddBeneficiaryViewModel(authRepository(),
                bankRepository(), accountDirectoryRepository(), beneficiaryRepository()));
        suppliers.put(StatementViewModel.class, () -> new StatementViewModel(authRepository(), accountRepository(),
                transactionRepository(), Clock.systemUTC()));
    }
}
