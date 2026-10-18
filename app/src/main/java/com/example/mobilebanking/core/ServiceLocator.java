package com.example.mobilebanking.core;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.data.AppChatDataProvider;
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
import com.example.mobilebanking.feature.saving.SavingDetailViewModel;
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
import com.example.mobilebanking.data.MockPaymentGateway;
import com.example.mobilebanking.data.MockTopupProvider;
import com.example.mobilebanking.data.MockVnPayServer;
import com.example.mobilebanking.data.MockAuditLogRepository;
import com.example.mobilebanking.data.MockCustomerRepository;
import com.example.mobilebanking.data.MockInterestRateRepository;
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
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.security.FaceVerifier;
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
    private static TransactionService transactionService;
    private static OtpVerifier otpVerifier;
    private static FaceVerifier faceVerifier;
    private static MockCustomerRepository customerRepository;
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
    private static MockPaymentGateway paymentGateway;
    private static MockVnPayServer vnPayServer;
    private static GatewayDepositUseCase gatewayDepositUseCase;

    private ServiceLocator() {
    }

    public static void init(@NonNull Application app) {
        application = app;
    }

    @NonNull
    public static synchronized AuthRepository authRepository() {
        if (authRepository == null) {
            authRepository = new MockAuthRepository(application, mockCustomers());
        }
        return authRepository;
    }

    /** Bản mock cụ thể vì MockAuthRepository cần kiểm tra mật khẩu tạm của khách do cán bộ tạo. */
    @NonNull
    private static synchronized MockCustomerRepository mockCustomers() {
        if (customerRepository == null) {
            customerRepository = new MockCustomerRepository(Clock.systemUTC());
        }
        return customerRepository;
    }

    @NonNull
    public static CustomerRepository customerRepository() {
        return mockCustomers();
    }

    @NonNull
    public static synchronized AuditLogRepository auditLogRepository() {
        if (auditLogRepository == null) {
            auditLogRepository = new MockAuditLogRepository(Clock.systemUTC());
        }
        return auditLogRepository;
    }

    @NonNull
    public static synchronized InterestRateRepository interestRateRepository() {
        if (interestRateRepository == null) {
            interestRateRepository = new MockInterestRateRepository(Clock.systemUTC());
        }
        return interestRateRepository;
    }

    @NonNull
    public static synchronized CreateCustomerUseCase createCustomerUseCase() {
        if (createCustomerUseCase == null) {
            createCustomerUseCase = new CreateCustomerUseCase(customerRepository(), auditLogRepository(),
                    Clock.systemUTC(), SECURE_RANDOM);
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
                    auditLogRepository(), Clock.systemUTC());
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
            accountRepository = new MockAccountRepository(bankStore());
        }
        return accountRepository;
    }

    @NonNull
    public static synchronized TransactionRepository transactionRepository() {
        if (transactionRepository == null) {
            transactionRepository = new MockTransactionRepository(bankStore(), statsUseCase());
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
            orderRepository = new MockOrderRepository();
        }
        return orderRepository;
    }

    /** Thanh toán tiện ích đi qua đúng TransactionService dùng chung, không có đường tiền riêng. */
    @NonNull
    public static synchronized PayUtilityUseCase payUtilityUseCase() {
        if (payUtilityUseCase == null) {
            payUtilityUseCase = new PayUtilityUseCase(bankStore(), transactionService(),
                    new UtilityProviders(new MockBillProvider(), topupProvider(), catalogProvider()),
                    orderRepository(), Clock.systemUTC());
        }
        return payUtilityUseCase;
    }

    /** Cổng nạp tiền: mock giả lập VNPay, khóa đọc từ local.properties qua BuildConfig (không hardcode). */
    @NonNull
    public static synchronized PaymentGateway paymentGateway() {
        if (paymentGateway == null) {
            paymentGateway = new MockPaymentGateway(BuildConfig.VNPAY_TMN_CODE, BuildConfig.VNPAY_HASH_SECRET,
                    Clock.systemUTC());
        }
        return paymentGateway;
    }

    @NonNull
    public static synchronized MockVnPayServer vnPayServer() {
        if (vnPayServer == null) {
            vnPayServer = new MockVnPayServer(BuildConfig.VNPAY_TMN_CODE, BuildConfig.VNPAY_HASH_SECRET);
        }
        return vnPayServer;
    }

    @NonNull
    public static synchronized GatewayDepositUseCase gatewayDepositUseCase() {
        if (gatewayDepositUseCase == null) {
            gatewayDepositUseCase = new GatewayDepositUseCase(paymentGateway(), transactionService(), bankStore());
        }
        return gatewayDepositUseCase;
    }

    /** TransactionService duy nhất cho mọi dòng tiền: chuyển tiền, nạp ban đầu, giải ngân. */
    @NonNull
    public static synchronized TransactionService transactionService() {
        if (transactionService == null) {
            transactionService = new TransactionService(bankStore(), Clock.systemUTC(),
                    new TransferLimitRule(Policy.simulatedDefault()));
        }
        return transactionService;
    }

    @NonNull
    public static synchronized TransferUseCase transferUseCase() {
        if (transferUseCase == null) {
            transferUseCase = new TransferUseCase(bankStore(), transactionService(), Clock.systemUTC(),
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
            settleSavingUseCase = new SettleMaturedSavingUseCase(bankStore(), accountRepository(),
                    transactionService(), Clock.systemUTC());
        }
        return settleSavingUseCase;
    }

    /** Trả nợ khoản vay qua TransactionService.pay, kèm đánh dấu quá hạn và nhắc nợ khi mở app. */
    @NonNull
    public static synchronized LoanRepaymentUseCase loanRepaymentUseCase() {
        if (loanRepaymentUseCase == null) {
            loanRepaymentUseCase = new LoanRepaymentUseCase(bankStore(), accountRepository(), transactionService(),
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
            branchRepository = new MockBranchRepository();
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
                openAccountUseCase(), createLoanUseCase()));
        suppliers.put(UtilitiesViewModel.class, () -> new UtilitiesViewModel(authRepository(), accountRepository(),
                policyRepository(), transferDeviceRepository(), payUtilityUseCase(), gatewayDepositUseCase(),
                catalogRepository(), topupProvider(), otpVerifier(), faceVerifier(), vnPayServer()));
        suppliers.put(BranchMapViewModel.class,
                () -> new BranchMapViewModel(branchRepository(), userLocationHolder(), Clock.systemUTC()));
        suppliers.put(RouteViewModel.class, () -> new RouteViewModel(branchRepository(), routingService()));
        suppliers.put(ChatViewModel.class, () -> new ChatViewModel(new ChatbotEngine(new AppChatDataProvider(
                authRepository(), accountRepository(), bankStore(), interestRateRepository(), branchRepository(),
                userLocationHolder()), new NoopLlmClient())));
        registerProductViewModels(suppliers);
        return new AppViewModelFactory(authRepository(), accountRepository(), transactionRepository(),
                notificationRepository(), beneficiaryRepository(), bankRepository(), accountDirectoryRepository(),
                policyRepository(), transferDeviceRepository(), transferUseCase(), otpVerifier(), faceVerifier(),
                refreshProductsUseCase(), suppliers);
    }

    private static void registerProductViewModels(Map<Class<? extends ViewModel>, Supplier<? extends ViewModel>> suppliers) {
        suppliers.put(StatsViewModel.class, () -> new StatsViewModel(authRepository(), accountRepository(),
                transactionRepository(), statsUseCase()));
        suppliers.put(SavingDetailViewModel.class,
                () -> new SavingDetailViewModel(accountRepository(), policyRepository()));
        suppliers.put(LoanDetailViewModel.class, () -> new LoanDetailViewModel(accountRepository()));
        suppliers.put(ProductActionViewModel.class, () -> new ProductActionViewModel(authRepository(),
                accountRepository(), policyRepository(), transferDeviceRepository(), loanRepaymentUseCase(),
                settleSavingUseCase(), otpVerifier(), faceVerifier()));
        suppliers.put(HistoryViewModel.class, () -> new HistoryViewModel(authRepository(), accountRepository(),
                transactionRepository(), Clock.systemUTC()));
        suppliers.put(StatementViewModel.class, () -> new StatementViewModel(authRepository(), accountRepository(),
                transactionRepository(), Clock.systemUTC()));
    }
}
