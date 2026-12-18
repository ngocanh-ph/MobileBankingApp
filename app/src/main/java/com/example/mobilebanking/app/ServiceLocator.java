package com.example.mobilebanking.app;

import android.app.Application;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.common.MavLock;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.data.chatbot.AppChatDataProvider;
import com.example.mobilebanking.data.chatbot.GeminiLlmClient;
import com.example.mobilebanking.data.chatbot.NoopLlmClient;
import com.example.mobilebanking.domain.port.LlmIntentClient;
import com.example.mobilebanking.data.firebase.FirebaseAccountDirectoryRepository;
import com.example.mobilebanking.data.firebase.FirebaseAccountRepository;
import com.example.mobilebanking.data.firebase.FirebaseAuditLogRepository;
import com.example.mobilebanking.data.firebase.FirebaseAuthRepository;
import com.example.mobilebanking.data.firebase.FirebaseBankRepository;
import com.example.mobilebanking.data.firebase.FirebaseBeneficiaryRepository;
import com.example.mobilebanking.data.firebase.FirebaseBranchRepository;
import com.example.mobilebanking.data.firebase.FirebaseCredentialStore;
import com.example.mobilebanking.data.firebase.FirebaseCustomerRepository;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirebaseInterestRateRepository;
import com.example.mobilebanking.data.firebase.FirebaseNotificationRepository;
import com.example.mobilebanking.data.firebase.FirebasePolicyRepository;
import com.example.mobilebanking.data.firebase.FirestoreAuthLockRepository;
import com.example.mobilebanking.data.firebase.FirestoreDocRunner;
import com.example.mobilebanking.data.firebase.FirestoreOrderRepository;
import com.example.mobilebanking.data.firebase.FirestoreTransactionRepository;
import com.example.mobilebanking.data.firebase.FirestoreTransferLedger;
import com.example.mobilebanking.data.local.AppSignature;
import com.example.mobilebanking.data.local.DebugSettings;
import com.example.mobilebanking.data.local.DeviceId;
import com.example.mobilebanking.data.local.KeystoreSecretVault;
import com.example.mobilebanking.data.local.LoginPreferences;
import com.example.mobilebanking.data.local.PrefsSecretStore;
import com.example.mobilebanking.data.local.SecurityPreferences;
import com.example.mobilebanking.data.local.SmartOtpVerifier;
import com.example.mobilebanking.data.map.FallbackRoutingService;
import com.example.mobilebanking.data.map.GoogleRoutesService;
import com.example.mobilebanking.data.map.StraightLineRoutingService;
import com.example.mobilebanking.data.map.UserLocationHolder;
import com.example.mobilebanking.data.mock.MockBillProvider;
import com.example.mobilebanking.data.mock.MockCatalogProvider;
import com.example.mobilebanking.data.mock.MockPaymentGateway;
import com.example.mobilebanking.data.mock.MockTopupProvider;
import com.example.mobilebanking.data.mock.MockTransferFaultInjector;
import com.example.mobilebanking.data.payment.FallbackPaymentGateway;
import com.example.mobilebanking.data.payment.MockVnPayServer;
import com.example.mobilebanking.data.payment.VnPaySandboxGateway;
import com.example.mobilebanking.domain.model.customer.Device;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.port.CredentialStore;
import com.example.mobilebanking.domain.port.OtpVerifier;
import com.example.mobilebanking.domain.port.PaymentGateway;
import com.example.mobilebanking.domain.port.RoutingService;
import com.example.mobilebanking.domain.port.SecretStore;
import com.example.mobilebanking.domain.port.SecretVault;
import com.example.mobilebanking.domain.port.SecurityNotifier;
import com.example.mobilebanking.domain.port.UtilityProviders;
import com.example.mobilebanking.domain.repository.AccountDirectoryRepository;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.AuthLockRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.BankRepository;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;
import com.example.mobilebanking.domain.repository.BranchRepository;
import com.example.mobilebanking.domain.repository.CatalogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.DeviceRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.repository.NotificationRepository;
import com.example.mobilebanking.domain.repository.OrderRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.repository.TransferLedger;
import com.example.mobilebanking.domain.rules.LockoutPolicy;
import com.example.mobilebanking.domain.rules.PinHasher;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.service.chatbot.ChatbotEngine;
import com.example.mobilebanking.domain.service.transaction.TransactionService;
import com.example.mobilebanking.domain.usecase.account.OpenAccountUseCase;
import com.example.mobilebanking.domain.usecase.account.OpenSavingUseCase;
import com.example.mobilebanking.domain.usecase.account.RefreshProductsUseCase;
import com.example.mobilebanking.domain.usecase.account.SettleMaturedSavingUseCase;
import com.example.mobilebanking.domain.usecase.account.UpdateInterestRateUseCase;
import com.example.mobilebanking.domain.usecase.account.UpdateLimitsUseCase;
import com.example.mobilebanking.domain.usecase.customer.CreateCustomerUseCase;
import com.example.mobilebanking.domain.usecase.customer.SelfEditProfileUseCase;
import com.example.mobilebanking.domain.usecase.customer.UpdateProfileUseCase;
import com.example.mobilebanking.domain.usecase.loan.CreateLoanUseCase;
import com.example.mobilebanking.domain.usecase.loan.LoanRepaymentUseCase;
import com.example.mobilebanking.domain.usecase.security.ChangePasswordUseCase;
import com.example.mobilebanking.domain.usecase.security.RemoveDeviceUseCase;
import com.example.mobilebanking.domain.usecase.security.SmartOtpManager;
import com.example.mobilebanking.domain.usecase.stats.StatsUseCase;
import com.example.mobilebanking.domain.usecase.transaction.GatewayDepositUseCase;
import com.example.mobilebanking.domain.usecase.transaction.PayUtilityUseCase;
import com.example.mobilebanking.domain.usecase.transaction.TransferUseCase;
import com.example.mobilebanking.presentation.feature.account.ProductActionViewModel;
import com.example.mobilebanking.presentation.feature.chatbot.ChatViewModel;
import com.example.mobilebanking.presentation.feature.history.HistoryViewModel;
import com.example.mobilebanking.presentation.feature.loan.LoanDetailViewModel;
import com.example.mobilebanking.presentation.feature.map.BranchMapViewModel;
import com.example.mobilebanking.presentation.feature.map.RouteViewModel;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;
import com.example.mobilebanking.presentation.feature.profile.SelfEditViewModel;
import com.example.mobilebanking.presentation.feature.saving.SavingDetailViewModel;
import com.example.mobilebanking.presentation.feature.utilities.UtilitiesViewModel;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;


public final class ServiceLocator {

    private static Application application;
    private static AuthRepository authRepository;
    private static LoginPreferences loginPreferences;
    private static com.example.mobilebanking.domain.rules.LoginAttemptPolicy loginAttemptPolicy;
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
    private static TransferUseCase transferUseCase;
    private static TransactionService transactionService;
    private static OtpVerifier otpVerifier;
    private static CustomerRepository customerRepository;
    private static AuditLogRepository auditLogRepository;
    private static InterestRateRepository interestRateRepository;
    private static CreateCustomerUseCase createCustomerUseCase;
    private static OpenAccountUseCase openAccountUseCase;
    private static OpenSavingUseCase openSavingUseCase;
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
    private static UpdateProfileUseCase updateProfileUseCase;
    private static com.example.mobilebanking.domain.usecase.customer.UnlockCustomerUseCase unlockCustomerUseCase;
    private static com.example.mobilebanking.domain.usecase.customer.LockCustomerUseCase lockCustomerUseCase;
    private static RemoveDeviceUseCase removeDeviceUseCase;
    private static com.example.mobilebanking.domain.usecase.account.ManageAccountUseCase manageAccountUseCase;
    private static com.example.mobilebanking.domain.usecase.transaction.CashDepositUseCase cashDepositUseCase;

    private ServiceLocator() {
    }

    public static void init(@NonNull Application app) {
        application = app;
    }

    @NonNull
    public static synchronized AuthRepository authRepository() {
        if (authRepository == null) {
            authRepository = new FirebaseAuthRepository(application, FirebaseEnv.auth(), FirebaseEnv.db(),
                    (FirebaseCustomerRepository) customerRepository(), credentialStore(), smartOtpManager(),
                    securityPreferences(), deviceRepository(), securityNotifier(), auditLogRepository());
        }
        return authRepository;
    }

    /** Mật khẩu đăng nhập và cờ phải đổi mật khẩu: Firebase Auth + users/{uid}, hoặc mock trong bộ nhớ. */
    @NonNull
    public static synchronized CredentialStore credentialStore() {
        if (credentialStore == null) {
            credentialStore = new FirebaseCredentialStore(FirebaseEnv.auth(), FirebaseEnv.db());
        }
        return credentialStore;
    }

    @NonNull
    public static synchronized SmartOtpManager smartOtpManager() {
        if (smartOtpManager == null) {
            smartOtpManager = new SmartOtpManager(secretStore(), secretVault(), new PinHasher(),
                    authLockRepository(), ServiceLocator::lockoutPolicy, auditLogRepository(), Clock.systemUTC(),
                    SECURE_RANDOM);
        }
        return smartOtpManager;
    }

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


    @NonNull
    public static synchronized AuthLockRepository authLockRepository() {
        if (authLockRepository == null) {
            authLockRepository = new FirestoreAuthLockRepository(FirebaseEnv.db());
        }
        return authLockRepository;
    }


    @NonNull
    public static LockoutPolicy lockoutPolicy() {
        if (!lockPolicyLoaded) {
            return new LockoutPolicy(LockoutPolicy.DEFAULT_MAX_ATTEMPTS, LockoutPolicy.DEFAULT_LOCK_MINUTES,
                    LockoutPolicy.SOURCE_DEFAULT + " (policy/main chưa tải)");
        }
        Policy policy = lockPolicySource;
        return LockoutPolicy.fromPolicyValues(policy.getOtpMaxAttempts(), policy.getLockMinutes());
    }


    public static void refreshLockPolicy() {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            androidx.lifecycle.LiveData<com.example.mobilebanking.common.Resource<Policy>> source =
                    policyRepository().getPolicy();
            source.observeForever(new androidx.lifecycle.Observer<com.example.mobilebanking.common.Resource<Policy>>() {
                @Override
                public void onChanged(com.example.mobilebanking.common.Resource<Policy> resource) {
                    if (resource.status == com.example.mobilebanking.common.Resource.Status.SUCCESS
                            && resource.data != null) {
                        lockPolicySource = resource.data;
                        lockPolicyLoaded = true;
                        com.example.mobilebanking.common.MavLock.d("[policy] đã tải policy/main otpMaxAttempts="
                                + resource.data.getOtpMaxAttempts() + " lockMinutes=" + resource.data.getLockMinutes()
                                + " -> ngưỡng dùng: " + lockoutPolicy().getMaxAttempts() + " lần / "
                                + lockoutPolicy().getLockMinutes() + " phút, nguồn " + lockoutPolicy().getSource());
                    }
                    if (resource.status == com.example.mobilebanking.common.Resource.Status.ERROR) {
                        com.example.mobilebanking.common.MavLock.d("[policy] đọc policy/main LỖI: " + resource.message
                                + " -> dùng ngưỡng mặc định");
                    }
                    if (resource.status != com.example.mobilebanking.common.Resource.Status.LOADING) {
                        source.removeObserver(this);
                    }
                }
            });
        });
    }

    @NonNull
    public static synchronized DeviceRepository deviceRepository() {
        if (deviceRepository == null) {
            deviceRepository = new com.example.mobilebanking.data.firebase.FirebaseDeviceRepository(FirebaseEnv.db(),
                    DeviceId.get(application), Clock.systemUTC());
        }
        return deviceRepository;
    }


    @NonNull
    public static synchronized SecurityNotifier securityNotifier() {
        if (securityNotifier == null) {
            securityNotifier = (userId, title, body) -> {
                try {
                    java.time.Instant now = java.time.Instant.now();
                    ledger().addNotification(userId, new com.example.mobilebanking.domain.model.system.Notification(
                            "ntf-sec-" + java.util.UUID.randomUUID(),
                            com.example.mobilebanking.domain.model.system.Notification.Type.SECURITY_ALERT, title, body, now,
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

    private static com.example.mobilebanking.domain.repository.OfficerProfileRepository officerProfileRepository;
    private static com.example.mobilebanking.domain.usecase.customer.OfficerSelfEditUseCase officerSelfEditUseCase;

    /** Hồ sơ cán bộ */
    @NonNull
    public static synchronized com.example.mobilebanking.domain.repository.OfficerProfileRepository
            officerProfileRepository() {
        if (officerProfileRepository == null) {
            officerProfileRepository = new com.example.mobilebanking.data.firebase.FirebaseOfficerProfileRepository(
                    application, FirebaseEnv.db());
        }
        return officerProfileRepository;
    }

    /** Cán bộ tự sửa email và địa chỉ của mình. */
    @NonNull
    public static synchronized com.example.mobilebanking.domain.usecase.customer.OfficerSelfEditUseCase officerSelfEditUseCase() {
        if (officerSelfEditUseCase == null) {
            officerSelfEditUseCase = new com.example.mobilebanking.domain.usecase.customer.OfficerSelfEditUseCase(
                    officerProfileRepository(), Clock.systemUTC());
        }
        return officerSelfEditUseCase;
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
    public static synchronized com.example.mobilebanking.domain.usecase.customer.UnlockCustomerUseCase unlockCustomerUseCase() {
        if (unlockCustomerUseCase == null) {
            unlockCustomerUseCase = new com.example.mobilebanking.domain.usecase.customer.UnlockCustomerUseCase(
                    customerRepository(), auditLogRepository(), Clock.systemUTC(), securityNotifier());
        }
        return unlockCustomerUseCase;
    }

    @NonNull
    public static synchronized com.example.mobilebanking.domain.usecase.customer.LockCustomerUseCase lockCustomerUseCase() {
        if (lockCustomerUseCase == null) {
            lockCustomerUseCase = new com.example.mobilebanking.domain.usecase.customer.LockCustomerUseCase(
                    customerRepository(), auditLogRepository(), Clock.systemUTC(), securityNotifier());
        }
        return lockCustomerUseCase;
    }

    public static synchronized com.example.mobilebanking.domain.usecase.account.ManageAccountUseCase manageAccountUseCase() {
        if (manageAccountUseCase == null) {
            manageAccountUseCase = new com.example.mobilebanking.domain.usecase.account.ManageAccountUseCase(
                    accountRepository(), auditLogRepository(), Clock.systemUTC(), securityNotifier());
        }
        return manageAccountUseCase;
    }

    public static synchronized com.example.mobilebanking.domain.usecase.transaction.CashDepositUseCase cashDepositUseCase() {
        if (cashDepositUseCase == null) {
            cashDepositUseCase = new com.example.mobilebanking.domain.usecase.transaction.CashDepositUseCase(
                    accountRepository(), transactionService(), auditLogRepository(), Clock.systemUTC());
        }
        return cashDepositUseCase;
    }

    private static com.example.mobilebanking.domain.repository.KycRepository kycRepository;
    private static com.example.mobilebanking.domain.usecase.face.FaceVerifyUseCase faceVerifyUseCase;

    /** Hồ sơ khuôn mặt kyc */
    @NonNull
    public static synchronized com.example.mobilebanking.domain.repository.KycRepository kycRepository() {
        if (kycRepository == null) {
            kycRepository = new com.example.mobilebanking.data.firebase.FirebaseKycRepository(FirebaseEnv.db());
        }
        return kycRepository;
    }

    private static com.example.mobilebanking.domain.usecase.face.SelfEnrollFaceUseCase selfEnrollFaceUseCase;

    /** Khách tự quét và lưu (hoặc quét lại) khuôn mặt của mình, không cần cán bộ. */
    @NonNull
    public static synchronized com.example.mobilebanking.domain.usecase.face.SelfEnrollFaceUseCase selfEnrollFaceUseCase() {
        if (selfEnrollFaceUseCase == null) {
            selfEnrollFaceUseCase = new com.example.mobilebanking.domain.usecase.face.SelfEnrollFaceUseCase(kycRepository(),
                    auditLogRepository(), Clock.systemUTC());
        }
        return selfEnrollFaceUseCase;
    }

    @NonNull
    public static synchronized com.example.mobilebanking.domain.usecase.face.FaceVerifyUseCase faceVerifyUseCase() {
        if (faceVerifyUseCase == null) {
            faceVerifyUseCase = new com.example.mobilebanking.domain.usecase.face.FaceVerifyUseCase(kycRepository(),
                    auditLogRepository(), Clock.systemUTC());
        }
        return faceVerifyUseCase;
    }

    private static com.example.mobilebanking.data.local.FaceLoginStore faceLoginStore;
    private static com.example.mobilebanking.domain.usecase.face.FaceVerifyUseCase faceLoginVerifyUseCase;

    /** Kho đăng nhập bằng khuôn mặt (mật khẩu và vector bọc Keystore). */
    @NonNull
    public static synchronized com.example.mobilebanking.data.local.FaceLoginStore faceLoginStore() {
        if (faceLoginStore == null) {
            faceLoginStore = new com.example.mobilebanking.data.local.FaceLoginStore(application);
        }
        return faceLoginStore;
    }

    /** Như {@link #faceVerifyUseCase()} nhưng đọc vector từ kho trong máy (chưa đăng nhập nên không có phiên Firebase). */
    @NonNull
    public static synchronized com.example.mobilebanking.domain.usecase.face.FaceVerifyUseCase faceLoginVerifyUseCase() {
        if (faceLoginVerifyUseCase == null) {
            com.example.mobilebanking.domain.repository.KycRepository local =
                    new com.example.mobilebanking.domain.repository.KycRepository() {
                        @androidx.annotation.Nullable
                        @Override
                        public com.example.mobilebanking.domain.model.customer.KycRecord find(@NonNull String uid) {
                            com.example.mobilebanking.data.local.FaceLoginStore.Saved saved = faceLoginStore().load();
                            return saved != null && saved.record.getUid().equals(uid) ? saved.record : null;
                        }

                        @Override
                        public void save(@NonNull com.example.mobilebanking.domain.model.customer.KycRecord record) {
                            throw new UnsupportedOperationException();
                        }
                    };
            // Chưa có phiên nên không ghi được auditLogs: bỏ qua nhật ký ở bước đăng nhập
            com.example.mobilebanking.domain.repository.AuditLogRepository noAudit =
                    new com.example.mobilebanking.domain.repository.AuditLogRepository() {
                        @Override
                        public void append(@NonNull com.example.mobilebanking.domain.model.system.AuditLog log) {
                        }

                        @NonNull
                        @Override
                        public java.util.List<com.example.mobilebanking.domain.model.system.AuditLog> getAll() {
                            return java.util.Collections.emptyList();
                        }

                        @NonNull
                        @Override
                        public androidx.lifecycle.LiveData<java.util.List<com.example.mobilebanking.domain.model.system.AuditLog>> logsLive() {
                            return new androidx.lifecycle.MutableLiveData<>(java.util.Collections.emptyList());
                        }
                    };
            faceLoginVerifyUseCase = new com.example.mobilebanking.domain.usecase.face.FaceVerifyUseCase(local, noAudit,
                    Clock.systemUTC());
        }
        return faceLoginVerifyUseCase;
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
            customerRepository = new FirebaseCustomerRepository(application, FirebaseEnv.db());
        }
        return customerRepository;
    }

    @NonNull
    public static synchronized AuditLogRepository auditLogRepository() {
        if (auditLogRepository == null) {
            auditLogRepository = new FirebaseAuditLogRepository(application, FirebaseEnv.db());
        }
        return auditLogRepository;
    }

    @NonNull
    public static synchronized InterestRateRepository interestRateRepository() {
        if (interestRateRepository == null) {
            interestRateRepository = new FirebaseInterestRateRepository(FirebaseEnv.db());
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
            accountRepository = new FirebaseAccountRepository(FirebaseEnv.db(), Clock.systemUTC());
        }
        return accountRepository;
    }

    @NonNull
    public static synchronized TransactionRepository transactionRepository() {
        if (transactionRepository == null) {
            transactionRepository = new FirestoreTransactionRepository(FirebaseEnv.db(), statsUseCase(), () -> {
                        User current = authRepository().getCurrentUser();
                        return current == null ? null : current.getId();
                    });
        }
        return transactionRepository;
    }

    @NonNull
    public static synchronized NotificationRepository notificationRepository() {
        if (notificationRepository == null) {
            notificationRepository = new FirebaseNotificationRepository(FirebaseEnv.db());
        }
        return notificationRepository;
    }

    @NonNull
    public static synchronized BeneficiaryRepository beneficiaryRepository() {
        if (beneficiaryRepository == null) {
            beneficiaryRepository = new FirebaseBeneficiaryRepository(FirebaseEnv.db(), Clock.systemUTC());
        }
        return beneficiaryRepository;
    }

    @NonNull
    public static synchronized BankRepository bankRepository() {
        if (bankRepository == null) {
            bankRepository = new FirebaseBankRepository(FirebaseEnv.db());
        }
        return bankRepository;
    }

    @NonNull
    public static synchronized AccountDirectoryRepository accountDirectoryRepository() {
        if (accountDirectoryRepository == null) {
            accountDirectoryRepository = new FirebaseAccountDirectoryRepository(FirebaseEnv.db());
        }
        return accountDirectoryRepository;
    }

    @NonNull
    public static synchronized PolicyRepository policyRepository() {
        if (policyRepository == null) {
            policyRepository = new FirebasePolicyRepository(FirebaseEnv.db());
        }
        return policyRepository;
    }

    @NonNull
    public static synchronized TransferDeviceRepository transferDeviceRepository() {
        if (transferDeviceRepository == null) {
            transferDeviceRepository = new com.example.mobilebanking.data.local.DeviceBackedTransferDeviceRepository(deviceRepository(),
                            DeviceId.get(application), () -> BuildConfig.DEBUG && debugSettings().isSimulateNewDevice());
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
            ledger = firestoreLedger();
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
            orderRepository = new FirestoreOrderRepository(firestoreLedger(), FirebaseEnv.db());
        }
        return orderRepository;
    }

    /** Thanh toán tiện ích đi qua đúng TransactionService dùng chung, không có đường tiền riêng. */
    @NonNull
    public static synchronized PayUtilityUseCase payUtilityUseCase() {
        if (payUtilityUseCase == null) {
            payUtilityUseCase = new PayUtilityUseCase(ledger(), transactionService(),
                    new UtilityProviders(new MockBillProvider(), new com.example.mobilebanking.data.mock.MockEcommerceProvider(),
                            topupProvider(), catalogProvider()),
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
                : com.example.mobilebanking.domain.service.face.FaceMath.DEFAULT_MATCH_THRESHOLD;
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
    /** Đếm lần nhập sai mật khẩu khi đăng nhập (5 lần thì chặn 15 phút trên máy này). */
    public static synchronized com.example.mobilebanking.domain.rules.LoginAttemptPolicy loginAttemptPolicy() {
        if (loginAttemptPolicy == null) {
            loginAttemptPolicy = new com.example.mobilebanking.domain.rules.LoginAttemptPolicy(
                    new com.example.mobilebanking.data.local.PrefsLoginAttemptStore(application), Clock.systemUTC());
        }
        return loginAttemptPolicy;
    }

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

    /** Khách tự mở sổ tiết kiệm từ tài khoản thanh toán qua TransactionService.pay (type SAVING_OPEN). */
    @NonNull
    public static synchronized OpenSavingUseCase openSavingUseCase() {
        if (openSavingUseCase == null) {
            openSavingUseCase = new OpenSavingUseCase(ledger(), interestRateRepository(), transactionService(),
                    Clock.systemUTC(), SECURE_RANDOM);
        }
        return openSavingUseCase;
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
            branchRepository = new FirebaseBranchRepository(FirebaseEnv.db());
        }
        return branchRepository;
    }

    /** Chỉ đường đi bộ: Google Routes API (ROUTES_API_KEY từ local.properties), lỗi hoặc thiếu key thì ước tính đường thẳng. */
    @NonNull
    public static synchronized RoutingService routingService() {
        if (routingService == null) {
            routingService = new FallbackRoutingService(
                    new GoogleRoutesService(BuildConfig.ROUTES_API_KEY, application.getPackageName(),
                            AppSignature.sha1(application)),
                    new StraightLineRoutingService());
        }
        return routingService;
    }

    /** Chatbot lớp 2: Gemini API (gói miễn phí) khi có GEMINI_API_KEY trong local.properties, không có thì chỉ dùng luật. */
    @NonNull
    private static LlmIntentClient llmIntentClient() {
        if (BuildConfig.GEMINI_API_KEY.isEmpty()) {
            return new NoopLlmClient();
        }
        return new GeminiLlmClient(BuildConfig.GEMINI_API_KEY, BuildConfig.GEMINI_MODEL);
    }

    /** Vị trí người dùng chỉ giữ trong bộ nhớ, dùng chung giữa bản đồ và chatbot. */
    @NonNull
    public static synchronized UserLocationHolder userLocationHolder() {
        if (userLocationHolder == null) {
            userLocationHolder = new UserLocationHolder();
        }
        return userLocationHolder;
    }

    private static com.example.mobilebanking.domain.service.address.VnAddressBook addressBook;

    /** Danh bạ tỉnh/thành và phường/xã đọc offline từ assets/vn_address.json (đọc một lần). */
    @NonNull
    public static synchronized com.example.mobilebanking.domain.service.address.VnAddressBook addressBook() {
        if (addressBook == null) {
            try (java.io.InputStream in = application.getAssets().open("vn_address.json");
                 java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                addressBook = com.example.mobilebanking.domain.service.address.VnAddressBook.parse(
                        out.toString("UTF-8"));
            } catch (java.io.IOException | org.json.JSONException e) {
                throw new IllegalStateException("Không đọc được vn_address.json", e);
            }
        }
        return addressBook;
    }

    /** Factory dùng chung cho mọi ViewModel. */
    @NonNull
    public static ViewModelProvider.Factory viewModelFactory() {
        Map<Class<? extends ViewModel>, Supplier<? extends ViewModel>> suppliers = new HashMap<>();
        suppliers.put(OfficerViewModel.class, () -> new OfficerViewModel(authRepository(), customerRepository(),
                accountRepository(), interestRateRepository(), auditLogRepository(), createCustomerUseCase(),
                openAccountUseCase(), createLoanUseCase(), updateProfileUseCase(), updateInterestRateUseCase(),
                unlockCustomerUseCase(), lockCustomerUseCase(), faceVerifyUseCase()));
        suppliers.put(com.example.mobilebanking.presentation.feature.settings.PinSettingsViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.settings.PinSettingsViewModel(authRepository(),
                        customerRepository(), smartOtpManager()));
        suppliers.put(com.example.mobilebanking.presentation.feature.notification.NotificationsViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.notification.NotificationsViewModel(authRepository(),
                        notificationRepository()));
        suppliers.put(com.example.mobilebanking.presentation.feature.officer.OfficerProfileViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.officer.OfficerProfileViewModel(authRepository(),
                        officerProfileRepository(), officerSelfEditUseCase()));
        suppliers.put(com.example.mobilebanking.presentation.feature.officer.account.ManageAccountsViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.officer.account.ManageAccountsViewModel(authRepository(),
                        accountRepository(), manageAccountUseCase()));
        suppliers.put(com.example.mobilebanking.presentation.feature.officer.cashdeposit.CashDepositViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.officer.cashdeposit.CashDepositViewModel(authRepository(),
                        accountRepository(), cashDepositUseCase()));
        suppliers.put(com.example.mobilebanking.presentation.feature.face.FaceEnrollViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.face.FaceEnrollViewModel(authRepository(),
                        selfEnrollFaceUseCase()));
        suppliers.put(UtilitiesViewModel.class, () -> new UtilitiesViewModel(authRepository(), accountRepository(),
                policyRepository(), transferDeviceRepository(), payUtilityUseCase(), gatewayDepositUseCase(),
                catalogRepository(), topupProvider(), otpVerifier(), paymentGateway()));
        suppliers.put(com.example.mobilebanking.presentation.feature.account.AccountDetailViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.account.AccountDetailViewModel(accountRepository(),
                        branchRepository()));
        suppliers.put(BranchMapViewModel.class,
                () -> new BranchMapViewModel(branchRepository(), userLocationHolder(), Clock.systemUTC(),
                        routingService()));
        suppliers.put(RouteViewModel.class, () -> new RouteViewModel(branchRepository(), routingService()));
        suppliers.put(ChatViewModel.class, () -> new ChatViewModel(new ChatbotEngine(new AppChatDataProvider(
                authRepository(), accountRepository(), transactionRepository(), interestRateRepository(), branchRepository(),
                userLocationHolder(), routingService()), llmIntentClient())));
        registerProductViewModels(suppliers);
        return new AppViewModelFactory(authRepository(), accountRepository(), transactionRepository(),
                notificationRepository(), beneficiaryRepository(), bankRepository(), accountDirectoryRepository(),
                policyRepository(), transferDeviceRepository(), transferUseCase(), otpVerifier(),
                refreshProductsUseCase(), suppliers);
    }

    private static void registerProductViewModels(Map<Class<? extends ViewModel>, Supplier<? extends ViewModel>> suppliers) {
        suppliers.put(SavingDetailViewModel.class,
                () -> new SavingDetailViewModel(accountRepository(), policyRepository(),
                        interestRateRepository()));
        suppliers.put(com.example.mobilebanking.presentation.feature.saving.OpenSavingViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.saving.OpenSavingViewModel(authRepository(),
                        accountRepository(), interestRateRepository(), Clock.systemUTC()));
        suppliers.put(LoanDetailViewModel.class, () -> new LoanDetailViewModel(accountRepository()));
        suppliers.put(ProductActionViewModel.class, () -> new ProductActionViewModel(authRepository(),
                accountRepository(), policyRepository(), transferDeviceRepository(), loanRepaymentUseCase(),
                settleSavingUseCase(), openSavingUseCase(), otpVerifier()));
        suppliers.put(HistoryViewModel.class, () -> new HistoryViewModel(authRepository(), accountRepository(),
                transactionRepository(), Clock.systemUTC(), statsUseCase()));
        suppliers.put(SelfEditViewModel.class, () -> new SelfEditViewModel(authRepository(), customerRepository(),
                otpVerifier(), selfEditProfileUseCase()));
        suppliers.put(com.example.mobilebanking.presentation.feature.face.FaceEnrollScanViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.face.FaceEnrollScanViewModel(facePipeline(),
                        new com.example.mobilebanking.data.face.MlKitFaceDetector(false)));
        suppliers.put(com.example.mobilebanking.presentation.feature.auth.step.FaceVerifyViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.auth.step.FaceVerifyViewModel(facePipeline(),
                        new com.example.mobilebanking.data.face.MlKitFaceDetector(false), faceVerifyUseCase(),
                        faceMatchThreshold()));
        suppliers.put(com.example.mobilebanking.presentation.feature.auth.FaceLoginViewModel.class,
                () -> new com.example.mobilebanking.presentation.feature.auth.FaceLoginViewModel(facePipeline(),
                        new com.example.mobilebanking.data.face.MlKitFaceDetector(false), faceLoginVerifyUseCase(),
                        faceMatchThreshold()));
    }
}
