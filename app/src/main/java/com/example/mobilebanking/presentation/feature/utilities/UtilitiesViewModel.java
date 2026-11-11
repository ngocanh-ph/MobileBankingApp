package com.example.mobilebanking.presentation.feature.utilities;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.Quote;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.model.utility.CatalogItem;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.domain.model.utility.UtilityRequest;
import com.example.mobilebanking.domain.port.DeclineReason;
import com.example.mobilebanking.domain.port.OtpVerifier;
import com.example.mobilebanking.domain.port.ProviderException;
import com.example.mobilebanking.domain.port.TopupOptions;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.CatalogRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.service.face.FaceAttempts;
import com.example.mobilebanking.domain.service.payment.GatewayReturnSimulator;
import com.example.mobilebanking.domain.service.transaction.RetryableTxnId;
import com.example.mobilebanking.domain.usecase.transaction.GatewayDepositUseCase;
import com.example.mobilebanking.domain.usecase.transaction.PayUtilityUseCase;
import com.example.mobilebanking.presentation.common.util.Event;
import com.example.mobilebanking.presentation.feature.auth.step.AuthRequirement;
import com.example.mobilebanking.presentation.feature.auth.step.AuthStepHost;
import com.example.mobilebanking.presentation.feature.auth.step.OtpAttempts;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * ViewModel dùng chung cho cả luồng Tiện ích (gắn với utilities_graph): tra hóa đơn, chọn nhà mạng và mệnh giá, chọn
 * vé hoặc hàng, xác nhận, xác thực (cài {@link AuthStepHost} nên dùng chung màn khuôn mặt và Smart OTP với chuyển
 * tiền) và nạp tiền qua cổng. Mọi dòng tiền đi qua {@link PayUtilityUseCase} và {@link GatewayDepositUseCase}; lớp này
 * chỉ ghép dữ liệu và trạng thái màn hình.
 */
public class UtilitiesViewModel extends ViewModel implements AuthStepHost {

    /** Độ trễ giả lập mạng để thấy trạng thái loading. */
    private static final long PROCESSING_DELAY_MS = 700;
    private static final long LOOKUP_DELAY_MS = 500;

    /** Trạng thái tra cứu hóa đơn. */
    public static final class BillLookup {
        public enum Status { IDLE, LOADING, FOUND, ERROR }

        @NonNull
        public final Status status;
        @Nullable
        public final Quote quote;
        @Nullable
        public final ProviderException.Reason reason;

        BillLookup(@NonNull Status status, @Nullable Quote quote, @Nullable ProviderException.Reason reason) {
            this.status = status;
            this.quote = quote;
            this.reason = reason;
        }
    }

    /** Thứ đang mua: yêu cầu gửi nhà cung cấp và báo giá (số tiền do nhà cung cấp tính). */
    public static final class Purchase {
        @NonNull
        public final UtilityRequest request;
        @NonNull
        public final Quote quote;

        Purchase(@NonNull UtilityRequest request, @NonNull Quote quote) {
            this.request = request;
            this.quote = quote;
        }
    }

    /** Trạng thái nạp tiền qua cổng. */
    public static final class TopUpState {
        public enum Status { IDLE, PROCESSING, SUCCESS, FAILED }

        @NonNull
        public final Status status;
        @Nullable
        public final GatewayDepositUseCase.Error error;
        public final long amount;
        @Nullable
        public final String refCode;
        @Nullable
        public final Long balanceAfter;
        /** Lý do cổng từ chối (mã lỗi VNPay), chỉ có khi {@link GatewayDepositUseCase.Error#PAYMENT_DECLINED}. */
        @Nullable
        public final DeclineReason declineReason;

        TopUpState(@NonNull Status status, @Nullable GatewayDepositUseCase.Error error, long amount,
                   @Nullable String refCode, @Nullable Long balanceAfter) {
            this(status, error, amount, refCode, balanceAfter, null);
        }

        TopUpState(@NonNull Status status, @Nullable GatewayDepositUseCase.Error error, long amount,
                   @Nullable String refCode, @Nullable Long balanceAfter, @Nullable DeclineReason declineReason) {
            this.declineReason = declineReason;
            this.status = status;
            this.error = error;
            this.amount = amount;
            this.refCode = refCode;
            this.balanceAfter = balanceAfter;
        }
    }

    private final AuthRepository auth;
    private final TransferDeviceRepository devices;
    private final PayUtilityUseCase payUseCase;
    private final GatewayDepositUseCase depositUseCase;
    private final CatalogRepository catalog;
    private final TopupOptions topupOptions;
    private final OtpVerifier otpVerifier;
    private final GatewayReturnSimulator returnSimulator;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final User user;

    private final MutableLiveData<Policy> policy = new MutableLiveData<>();
    private final MutableLiveData<List<Account>> checkingAccounts = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Account> source = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> loadErrors = new MutableLiveData<>();

    private final MutableLiveData<BillLookup> billLookup =
            new MutableLiveData<>(new BillLookup(BillLookup.Status.IDLE, null, null));
    private final MutableLiveData<Purchase> purchase = new MutableLiveData<>();

    private final MutableLiveData<Boolean> processing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<PayUtilityUseCase.Outcome>> outcomeEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> topUpAuthEvents = new MutableLiveData<>();
    private final MediatorLiveData<Event<Boolean>> authResultEvents = new MediatorLiveData<>();
    private final MutableLiveData<PayUtilityUseCase.Outcome> lastOutcome = new MutableLiveData<>();
    private final RetryableTxnId txnIds = new RetryableTxnId();
    private boolean otpVerified;
    private boolean faceVerified;
    /** Lượt xác thực đang chạy là của khoản nạp VNPay (true) hay của thứ đang mua (false). */
    private boolean topUpAuth;
    @Nullable
    private volatile GatewayDepositUseCase.Pending pendingTopUp;
    private final MutableLiveData<Event<GatewayDepositUseCase.StartResult>> topUpStartEvents = new MutableLiveData<>();
    private final OtpAttempts attempts = new OtpAttempts();
    private final FaceAttempts faceAttempts = new FaceAttempts();

    private final MutableLiveData<TopUpState> topUpState =
            new MutableLiveData<>(new TopUpState(TopUpState.Status.IDLE, null, 0, null, null));

    private final LiveData<Resource<Policy>> policySource;
    private final LiveData<Resource<List<Account>>> accountsSource;
    private final Observer<Resource<Policy>> policyObserver;
    private final Observer<Resource<List<Account>>> accountsObserver;

    public UtilitiesViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accounts,
                              @NonNull PolicyRepository policyRepository, @NonNull TransferDeviceRepository devices,
                              @NonNull PayUtilityUseCase payUseCase, @NonNull GatewayDepositUseCase depositUseCase,
                              @NonNull CatalogRepository catalog, @NonNull TopupOptions topupOptions,
                              @NonNull OtpVerifier otpVerifier,
                              @NonNull GatewayReturnSimulator returnSimulator) {
        this.auth = auth;
        this.devices = devices;
        this.payUseCase = payUseCase;
        this.depositUseCase = depositUseCase;
        this.catalog = catalog;
        this.topupOptions = topupOptions;
        this.otpVerifier = otpVerifier;
        this.returnSimulator = returnSimulator;
        this.user = auth.getCurrentUser();
        String uid = user == null ? "" : user.getId();
        authResultEvents.addSource(outcomeEvents,
                event -> authResultEvents.setValue(new Event<>(event.peekContent().isSuccess())));
        authResultEvents.addSource(topUpAuthEvents, authResultEvents::setValue);

        policySource = policyRepository.getPolicy();
        policyObserver = resource -> {
            if (resource.status == Resource.Status.SUCCESS) {
                policy.setValue(resource.data);
            } else if (resource.status == Resource.Status.ERROR && resource.message != null) {
                loadErrors.setValue(new Event<>(resource.message));
            }
        };
        policySource.observeForever(policyObserver);

        accountsSource = accounts.getAccounts(uid);
        accountsObserver = resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                List<Account> checking = new ArrayList<>();
                for (Account account : resource.data) {
                    if (account.getType() == AccountType.CHECKING) {
                        checking.add(account);
                    }
                }
                checkingAccounts.setValue(checking);
                Account current = source.getValue();
                if (current == null && !checking.isEmpty()) {
                    source.setValue(checking.get(0));
                } else if (current != null) {
                    // Giữ tài khoản đang chọn nhưng lấy số dư và hạn mức mới nhất
                    for (Account account : checking) {
                        if (account.getNumber().equals(current.getNumber())) {
                            source.setValue(account);
                            break;
                        }
                    }
                }
            } else if (resource.status == Resource.Status.ERROR && resource.message != null) {
                loadErrors.setValue(new Event<>(resource.message));
            }
        };
        accountsSource.observeForever(accountsObserver);
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
        policySource.removeObserver(policyObserver);
        accountsSource.removeObserver(accountsObserver);
    }

    // ---- dữ liệu nền ----

    @Nullable
    public User getUser() {
        return user;
    }

    @NonNull
    public LiveData<List<Account>> getCheckingAccounts() {
        return checkingAccounts;
    }

    @NonNull
    public LiveData<Account> getSourceAccount() {
        return source;
    }

    public void setSourceAccount(@NonNull Account account) {
        source.setValue(account);
    }

    @NonNull
    public LiveData<Event<String>> getLoadErrors() {
        return loadErrors;
    }

    @NonNull
    public TopupOptions getTopupOptions() {
        return topupOptions;
    }

    /** Các mục danh mục của một loại dịch vụ với tồn kho hiện tại. */
    @NonNull
    public List<CatalogItem> catalogItems(@NonNull ServiceType type) {
        return catalog.getItems(type);
    }

    /** Ghế đã bán hoặc đã giữ của một suất chiếu. */
    @NonNull
    public java.util.Set<String> takenSeats(@NonNull String itemId) {
        return catalog.getTakenSeats(itemId);
    }

    /** Hôm nay theo giờ Việt Nam. */
    @NonNull
    public LocalDate today() {
        return LocalDate.now(DateUtils.VIETNAM);
    }

    // ---- Tra hóa đơn ----

    @NonNull
    public LiveData<BillLookup> getBillLookup() {
        return billLookup;
    }

    /** Mã khách hàng điện của khách mẫu; hóa đơn chưa thanh toán của mã này hiện ở thẻ "sắp đến hạn" (dữ liệu mock). */
    public static final String DEMO_ELECTRIC_CODE = "PE0123456789";

    private final MutableLiveData<Quote> dueBill = new MutableLiveData<>();

    /** Hóa đơn điện sắp đến hạn của khách; null khi không có hoặc đã thanh toán. */
    @NonNull
    public LiveData<Quote> getDueBill() {
        return dueBill;
    }

    public void loadDueBill() {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.CUSTOMER_CODE, DEMO_ELECTRIC_CODE);
        UtilityRequest request = new UtilityRequest(ServiceType.ELECTRICITY, params);
        executor.execute(() -> {
            try {
                dueBill.postValue(payUseCase.quote(request));
            } catch (ProviderException e) {
                dueBill.postValue(null);
            }
        });
    }

    public void resetBillLookup() {
        billLookup.setValue(new BillLookup(BillLookup.Status.IDLE, null, null));
    }

    /** Tra cứu hóa đơn theo mã khách hàng (có độ trễ giả lập mạng); kết quả qua {@link #getBillLookup()}. */
    public void lookupBill(@NonNull ServiceType type, @NonNull String customerCode) {
        billLookup.setValue(new BillLookup(BillLookup.Status.LOADING, null, null));
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.CUSTOMER_CODE, customerCode);
        UtilityRequest request = new UtilityRequest(type, params);
        executor.execute(() -> {
            sleep(LOOKUP_DELAY_MS);
            try {
                Quote quote = payUseCase.quote(request);
                billLookup.postValue(new BillLookup(BillLookup.Status.FOUND, quote, null));
                purchase.postValue(new Purchase(request, quote));
            } catch (ProviderException e) {
                billLookup.postValue(new BillLookup(BillLookup.Status.ERROR, null, e.getReason()));
            }
        });
    }

    /** Tra đơn hàng sàn thương mại điện tử theo mã đơn; kết quả qua cùng {@link #getBillLookup()} như hóa đơn. */
    public void lookupOrder(@NonNull String platform, @NonNull String orderCode) {
        billLookup.setValue(new BillLookup(BillLookup.Status.LOADING, null, null));
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.PLATFORM, platform);
        params.put(UtilityRequest.ORDER_CODE, orderCode);
        UtilityRequest request = new UtilityRequest(ServiceType.ECOMMERCE, params);
        executor.execute(() -> {
            sleep(LOOKUP_DELAY_MS);
            try {
                Quote quote = payUseCase.quote(request);
                billLookup.postValue(new BillLookup(BillLookup.Status.FOUND, quote, null));
                purchase.postValue(new Purchase(request, quote));
            } catch (ProviderException e) {
                billLookup.postValue(new BillLookup(BillLookup.Status.ERROR, null, e.getReason()));
            }
        });
    }

    // ---- Chọn thứ mua ----

    @NonNull
    public LiveData<Purchase> getPurchase() {
        return purchase;
    }

    /**
     * Báo giá cho yêu cầu rồi giữ làm thứ đang mua. Trả null khi thành công, hoặc lý do nhà cung cấp từ chối (hết hàng,
     * sai số điện thoại...).
     */
    @Nullable
    public ProviderException.Reason preparePurchase(@NonNull UtilityRequest request) {
        try {
            purchase.setValue(new Purchase(request, payUseCase.quote(request)));
            return null;
        } catch (ProviderException e) {
            return e.getReason();
        }
    }

    // ---- Xác nhận và xác thực ----

    /** Kiểm tra tài khoản nguồn đủ tiền cho thứ đang mua; null khi chưa đủ dữ liệu. */
    @Nullable
    public TransferFailure checkAffordable() {
        Account account = source.getValue();
        Purchase current = purchase.getValue();
        if (account == null || current == null) {
            return null;
        }
        return account.getBalance() < current.quote.getAmount() ? TransferFailure.INSUFFICIENT_BALANCE : null;
    }

    /** Phương thức xác thực cho thứ đang mua (theo BiometricRule và ngưỡng trong Policy). */
    @Nullable
    public AuthRequirement authRequirement() {
        Policy p = policy.getValue();
        Account account = source.getValue();
        Purchase current = purchase.getValue();
        long amount;
        if (topUpAuth) {
            if (pendingTopUp == null) {
                return null;
            }
            amount = pendingTopUp.getAmount();
        } else {
            if (current == null) {
                return null;
            }
            amount = current.quote.getAmount();
        }
        if (p == null || account == null) {
            return null;
        }
        BiometricRule rule = new BiometricRule(p);
        boolean newDevice = user != null && devices.isNewDeviceForTransfer(user.getId());
        Set<BiometricRule.Reason> reasons = rule.reasons(amount,
                account.getEffectiveDailyUsed(today()), newDevice);
        return new AuthRequirement(reasons, rule.getPerTxnThreshold(), rule.getDailyThreshold(),
                com.example.mobilebanking.presentation.feature.face.FaceIdSetting.isEnabled(user == null ? null : user.getId()));
    }

    /**
     * Bắt đầu một lượt xác thực mới: sinh txnId mới (idempotency key) và xóa kết quả các bước trước, trừ khi lượt
     * trước bị mất mạng/hết thời gian (UNAVAILABLE): khi đó giữ nguyên txnId để "Thử lại" không trừ tiền hai lần.
     */
    public void beginAuthentication() {
        topUpAuth = false;
        txnIds.beginAttempt();
        otpVerified = false;
        faceVerified = false;
        attempts.reset();
        faceAttempts.reset();
        lastOutcome.setValue(null);
    }

    @Override
    public boolean isReadyForAuthentication() {
        if (topUpAuth) {
            return pendingTopUp != null && source.getValue() != null && user != null;
        }
        return purchase.getValue() != null && source.getValue() != null && user != null;
    }

    @Override
    public int fallbackDestination() {
        return topUpAuth ? R.id.vnPayFragment : R.id.utilitiesFragment;
    }

    @NonNull
    @Override
    public CharSequence otpPrompt(@NonNull Context context) {
        if (topUpAuth) {
            return pendingTopUp == null ? "" : context.getString(R.string.vnpay_otp_body,
                    Money.format(pendingTopUp.getAmount()));
        }
        Purchase current = purchase.getValue();
        return current == null ? "" : context.getString(R.string.utilities_otp_body,
                Money.format(current.quote.getAmount()), current.quote.getTitle());
    }

    @Override
    public boolean completeFaceVerification() {
        faceVerified = user != null;
        return faceVerified;
    }

    @NonNull
    @Override
    public FaceAttempts faceAttempts() {
        return faceAttempts;
    }

    @Override
    public void onFaceExhausted() {
        if (topUpAuth) {
            failTopUpAuthentication();
            return;
        }
        run(() -> payUseCase.fail(buildRequest(), TransferFailure.FACE_VERIFY_FAILED));
    }

    @Nullable
    @Override
    public String currentTransactionId() {
        return topUpAuth ? (pendingTopUp == null ? null : pendingTopUp.getTxnId()) : txnIds.current();
    }

    @Override
    public int remainingOtpAttempts() {
        return attempts.remaining();
    }

    @NonNull
    @Override
    public OtpOutcome onOtpEntered(@NonNull String code) {
        if (user == null || Boolean.TRUE.equals(processing.getValue()) || !isReadyForAuthentication()) {
            return OtpOutcome.WRONG;
        }
        return afterOtp(attempts.enter(otpVerifier, user.getId(), code));
    }

    @NonNull
    @Override
    public OtpOutcome onBiometricUnlocked(@NonNull byte[] secret) {
        if (user == null || Boolean.TRUE.equals(processing.getValue()) || !isReadyForAuthentication()) {
            return OtpOutcome.WRONG;
        }
        return afterOtp(attempts.enterSecret(otpVerifier, user.getId(), secret));
    }

    @NonNull
    @Override
    public OtpAttempts otpAttempts() {
        return attempts;
    }

    @Override
    public boolean isFaceSufficient() {
        AuthRequirement auth = authRequirement();
        return auth != null && auth.faceSufficient();
    }

    /** Khách chọn xác nhận chỉ bằng khuôn mặt (FaceID, giao dịch nhỏ): thanh toán hoặc nạp tiền với authMethod FACE. */
    @Override
    public void onFaceOnlyConfirmed() {
        if (user == null || Boolean.TRUE.equals(processing.getValue()) || !isReadyForAuthentication()
                || !faceVerified || !isFaceSufficient()) {
            return;
        }
        submitAuthorized();
    }

    private void submitAuthorized() {
        if (topUpAuth) {
            completeTopUpAuthentication();
        } else {
            run(() -> payUseCase.execute(buildRequest(), policy.getValue()));
        }
    }

    private OtpOutcome afterOtp(@NonNull OtpOutcome outcome) {
        if (outcome == OtpOutcome.ACCEPTED) {
            otpVerified = true;
            submitAuthorized();
        } else if (outcome == OtpOutcome.TOO_MANY) {
            if (topUpAuth) {
                failTopUpAuthentication();
            } else {
                run(() -> payUseCase.fail(buildRequest(), TransferFailure.OTP_ATTEMPTS_EXCEEDED));
            }
        }
        return outcome;
    }

    @NonNull
    @Override
    public LiveData<Boolean> getProcessing() {
        return processing;
    }

    @NonNull
    @Override
    public LiveData<Event<Boolean>> getAuthResultEvents() {
        return authResultEvents;
    }

    /** Kết quả gần nhất (thành công hoặc thất bại), để màn Thành công/Thất bại hiển thị (giữ qua xoay màn hình). */
    @NonNull
    public LiveData<PayUtilityUseCase.Outcome> getLastOutcome() {
        return lastOutcome;
    }

    @NonNull
    private PayUtilityUseCase.Request buildRequest() {
        Purchase current = purchase.getValue();
        return new PayUtilityUseCase.Request(txnIds.current(), user.getId(), source.getValue().getNumber(), current.request,
                otpVerified, faceVerified, devices.isNewDeviceForTransfer(user.getId()));
    }

    /** Chạy trên luồng nền sau một độ trễ ngắn giả lập mạng; xong thì phát kết quả về luồng chính. */
    private void run(@NonNull Supplier<PayUtilityUseCase.Outcome> task) {
        if (policy.getValue() == null || !isReadyForAuthentication()) {
            return;
        }
        processing.setValue(true);
        executor.execute(() -> {
            sleep(PROCESSING_DELAY_MS);
            PayUtilityUseCase.Outcome outcome = task.get();
            txnIds.record(outcome.getFailure());
            lastOutcome.postValue(outcome);
            processing.postValue(false);
            outcomeEvents.postValue(new Event<>(outcome));
        });
    }

    // ---- Nạp tiền qua cổng (VNPay) ----

    @NonNull
    public LiveData<TopUpState> getTopUpState() {
        return topUpState;
    }

    /** Kết quả khởi tạo khoản nạp (phát về luồng chính sau khi use case chạy xong ở luồng nền). */
    @NonNull
    public LiveData<Event<GatewayDepositUseCase.StartResult>> getTopUpStartEvents() {
        return topUpStartEvents;
    }

    /**
     * Khởi tạo khoản nạp cho tài khoản thanh toán đang chọn. Use case đọc Firestore nên chạy ở luồng nền;
     * kết quả (lỗi hoặc Pending) phát qua {@link #getTopUpStartEvents()}.
     */
    public void startTopUp(long amount) {
        Account account = source.getValue();
        if (user == null || account == null) {
            topUpStartEvents.setValue(new Event<>(depositUseCase.start("", "", amount)));
            return;
        }
        topUpState.setValue(new TopUpState(TopUpState.Status.IDLE, null, amount, null, null));
        String uid = user.getId();
        String number = account.getNumber();
        executor.execute(() -> {
            GatewayDepositUseCase.StartResult result = depositUseCase.start(uid, number, amount);
            pendingTopUp = result.getPending();
            topUpStartEvents.postValue(new Event<>(result));
        });
    }

    /** Khoản nạp đã khởi tạo, chờ xác thực rồi mở cổng; null khi chưa có. */
    @Nullable
    public GatewayDepositUseCase.Pending getPendingTopUp() {
        return pendingTopUp;
    }

    /**
     * Bắt đầu lượt xác thực (Smart OTP, kèm khuôn mặt nếu {@link #authRequirement()} đòi) cho khoản nạp vừa khởi tạo.
     * Chỉ khi qua bước này cổng mới được mở và use case mới cộng tiền.
     */
    public void beginTopUpAuthentication() {
        topUpAuth = true;
        otpVerified = false;
        faceVerified = false;
        attempts.reset();
        faceAttempts.reset();
        lastOutcome.setValue(null);
    }

    private void completeTopUpAuthentication() {
        GatewayDepositUseCase.Pending pending = pendingTopUp;
        if (pending == null || !depositUseCase.authorize(pending.getTxnId(),
                com.example.mobilebanking.domain.rules.AuthDecision.forRecording(false, otpVerified, faceVerified))) {
            failTopUpAuthentication();
            return;
        }
        topUpAuthEvents.setValue(new Event<>(true));
    }

    private void failTopUpAuthentication() {
        long amount = pendingTopUp == null ? 0 : pendingTopUp.getAmount();
        topUpState.setValue(new TopUpState(TopUpState.Status.FAILED, GatewayDepositUseCase.Error.AUTH_FAILED, amount,
                null, null));
        topUpAuthEvents.setValue(new Event<>(false));
    }

    /**
     * Nhận tham số kết quả từ return URL của cổng. Cổng mock ký giùm (như máy chủ VNPay), cổng sandbox thì giữ nguyên chữ ký của VNPay; rồi use case kiểm tra chữ ký;
     * chỉ khi hợp lệ mới cộng tiền. Kết quả qua {@link #getTopUpState()}.
     */
    public void onGatewayReturn(@NonNull Map<String, String> rawParams, long expectedAmount) {
        if (user == null) {
            return;
        }
        topUpState.setValue(new TopUpState(TopUpState.Status.PROCESSING, null, expectedAmount, null, null));
        executor.execute(() -> {
            sleep(LOOKUP_DELAY_MS);
            GatewayDepositUseCase.Outcome outcome;
            try {
                outcome = depositUseCase.complete(user.getId(), returnSimulator.signReturn(rawParams));
            } catch (IllegalStateException e) {
                topUpState.postValue(new TopUpState(TopUpState.Status.FAILED,
                        GatewayDepositUseCase.Error.NOT_CONFIGURED, expectedAmount, null, null));
                return;
            }
            if (outcome.isSuccess() && outcome.getTransaction() != null) {
                topUpState.postValue(new TopUpState(TopUpState.Status.SUCCESS, null,
                        outcome.getTransaction().getAmount(), outcome.getTransaction().getRefCode(),
                        outcome.getTransaction().getToBalanceAfter()));
            } else {
                topUpState.postValue(new TopUpState(TopUpState.Status.FAILED, outcome.getError(), expectedAmount,
                        null, null, outcome.getDeclineReason()));
            }
        });
    }

    /** Khách đóng trang cổng mà chưa thanh toán. */
    public void onGatewayCancelled(long expectedAmount) {
        topUpState.setValue(new TopUpState(TopUpState.Status.FAILED, GatewayDepositUseCase.Error.PAYMENT_DECLINED,
                expectedAmount, null, null));
    }

    public void resetTopUp() {
        topUpState.setValue(new TopUpState(TopUpState.Status.IDLE, null, 0, null, null));
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
