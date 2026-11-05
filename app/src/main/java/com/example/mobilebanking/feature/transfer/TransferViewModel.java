package com.example.mobilebanking.feature.transfer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.face.FaceAttempts;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountLookup;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.domain.model.Bank;
import com.example.mobilebanking.domain.model.Beneficiary;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.Recipient;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AccountDirectoryRepository;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.BankRepository;
import com.example.mobilebanking.domain.repository.BeneficiaryRepository;
import com.example.mobilebanking.domain.repository.PolicyRepository;
import com.example.mobilebanking.domain.repository.TransferDeviceRepository;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.rules.FeeCalculator;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.domain.model.TransferFailure;
import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.model.TransferRequest;
import com.example.mobilebanking.domain.model.TransferResult;
import com.example.mobilebanking.domain.security.OtpVerifier;
import com.example.mobilebanking.domain.usecase.TransferUseCase;
import com.example.mobilebanking.feature.authstep.AuthRequirement;
import com.example.mobilebanking.feature.authstep.OtpAttempts;
import com.example.mobilebanking.feature.authstep.AuthStepHost;

import java.time.LocalDate;
import com.example.mobilebanking.domain.usecase.RetryableTxnId;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * ViewModel dùng chung cho cả luồng Chuyển tiền (gắn với transfer_graph): chọn người nhận, tài khoản mới,
 * chọn ngân hàng, nhập số tiền, xác nhận. Quy tắc nghiệp vụ nằm ở domain (TransferLimitRule, BiometricRule,
 * FeeCalculator); lớp này chỉ ghép dữ liệu và trạng thái màn hình.
 */
public class TransferViewModel extends ViewModel implements AuthStepHost {

    public enum RecipientTab { CONTACTS, RECENT }

    /** Trạng thái tra cứu tên chủ tài khoản ở màn "Tài khoản mới". */
    public static final class LookupState {
        public enum Status { IDLE, LOADING, FOUND, NOT_FOUND }

        @NonNull
        public final Status status;
        @Nullable
        public final Recipient recipient;

        LookupState(@NonNull Status status, @Nullable Recipient recipient) {
            this.status = status;
            this.recipient = recipient;
        }
    }

    private static final int RECENT_LIMIT = 4;
    public static final int NOTE_MAX_LENGTH = 150;
    /** Độ trễ giả lập xử lý của hệ thống để thấy trạng thái loading. */
    private static final long PROCESSING_DELAY_MS = 700;

    private final TransferDeviceRepository devices;
    private final TransferUseCase useCase;
    private final OtpVerifier otpVerifier;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AccountDirectoryRepository directory;
    private final BeneficiaryRepository beneficiaryRepository;
    private final User user;

    private final MutableLiveData<Policy> policy = new MutableLiveData<>();
    private final MutableLiveData<List<Account>> checkingAccounts = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Account> source = new MutableLiveData<>();
    private final MutableLiveData<List<Bank>> banks = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Event<String>> loadErrors = new MutableLiveData<>();

    private final LiveData<Resource<List<Beneficiary>>> beneficiaries;
    private final MutableLiveData<RecipientTab> tab = new MutableLiveData<>(RecipientTab.CONTACTS);
    private final MutableLiveData<String> query = new MutableLiveData<>("");
    private final MediatorLiveData<List<Recipient>> contacts = new MediatorLiveData<>();
    private final MediatorLiveData<List<Recipient>> recentRecipients = new MediatorLiveData<>();

    private final MutableLiveData<Bank> selectedBank = new MutableLiveData<>();
    private final MediatorLiveData<LookupState> lookup = new MediatorLiveData<>();
    private final MediatorLiveData<Event<Resource<Beneficiary>>> saveEvents = new MediatorLiveData<>();
    private boolean qrFlow;
    private String accountNumberInput = "";
    private int lookupRequestId = 0;
    private LiveData<Resource<AccountLookup>> activeLookup;

    private final MutableLiveData<Recipient> recipient = new MutableLiveData<>();
    private long amount;
    private String note = "";

    private final MutableLiveData<Boolean> processing = new MutableLiveData<>(false);
    private final MutableLiveData<Event<TransferResult>> resultEvents = new MutableLiveData<>();
    private final LiveData<Event<Boolean>> authResultEvents =
            Transformations.map(resultEvents, event -> new Event<>(event.peekContent().isSuccess()));
    private final MutableLiveData<TransferResult> lastResult = new MutableLiveData<>();
    private final RetryableTxnId txnIds = new RetryableTxnId();
    private boolean otpVerified;
    private boolean faceVerified;
    private final OtpAttempts attempts = new OtpAttempts();
    private final FaceAttempts faceAttempts = new FaceAttempts();

    private final Observer<Resource<Policy>> policyObserver;
    private final Observer<Resource<List<Account>>> accountsObserver;
    private final Observer<Resource<List<Bank>>> banksObserver;
    private final LiveData<Resource<Policy>> policySource;
    private final LiveData<Resource<List<Account>>> accountsSource;
    private final LiveData<Resource<List<Bank>>> banksSource;

    public TransferViewModel(@NonNull AuthRepository auth, @NonNull AccountRepository accountRepository,
                             @NonNull BeneficiaryRepository beneficiaryRepository, @NonNull BankRepository bankRepository,
                             @NonNull AccountDirectoryRepository directory, @NonNull PolicyRepository policyRepository,
                             @NonNull TransferDeviceRepository devices, @NonNull TransferUseCase useCase,
                             @NonNull OtpVerifier otpVerifier) {
        this.devices = devices;
        this.useCase = useCase;
        this.otpVerifier = otpVerifier;
        this.directory = directory;
        this.beneficiaryRepository = beneficiaryRepository;
        this.user = auth.getCurrentUser();
        String uid = user == null ? "" : user.getId();

        // Dữ liệu nền cần dùng đồng bộ trong quy tắc nghiệp vụ: lấy một lần và giữ trong ViewModel
        policySource = policyRepository.getPolicy();
        policyObserver = resource -> {
            if (resource.status == Resource.Status.SUCCESS) {
                policy.setValue(resource.data);
            } else if (resource.status == Resource.Status.ERROR && resource.message != null) {
                loadErrors.setValue(new Event<>(resource.message));
            }
        };
        policySource.observeForever(policyObserver);

        accountsSource = accountRepository.getAccounts(uid);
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
                    // Giữ tài khoản nguồn đang chọn nhưng lấy số dư/hạn mức mới nhất (sau khi chuyển tiền)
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

        banksSource = bankRepository.getBanks();
        banksObserver = resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                banks.setValue(resource.data);
                if (selectedBank.getValue() == null) {
                    selectedBank.setValue(defaultBank(resource.data));
                }
            } else if (resource.status == Resource.Status.ERROR && resource.message != null) {
                loadErrors.setValue(new Event<>(resource.message));
            }
        };
        banksSource.observeForever(banksObserver);

        beneficiaries = beneficiaryRepository.getBeneficiaries(uid);
        contacts.addSource(beneficiaries, r -> recomputeContacts());
        contacts.addSource(banks, b -> recomputeContacts());
        contacts.addSource(tab, t -> recomputeContacts());
        contacts.addSource(query, q -> recomputeContacts());
        recentRecipients.addSource(beneficiaries, r -> recomputeRecent());
        recentRecipients.addSource(banks, b -> recomputeRecent());

        lookup.setValue(new LookupState(LookupState.Status.IDLE, null));
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
        policySource.removeObserver(policyObserver);
        accountsSource.removeObserver(accountsObserver);
        banksSource.removeObserver(banksObserver);
    }

    /** Figma V3 mặc định chọn MAV Bank (chuyển nội bộ); nếu không có thì ngân hàng đầu tiên của danh sách. */
    @Nullable
    private static Bank defaultBank(@NonNull List<Bank> list) {
        for (Bank bank : list) {
            if (bank.isInternal()) {
                return bank;
            }
        }
        return list.isEmpty() ? null : list.get(0);
    }

    /** Mở từ mã QR (một màn gộp): màn xác thực quay về màn đó khi mất trạng thái, thay vì màn chọn người nhận. */
    public void markQrFlow() {
        qrFlow = true;
    }

    /**
     * Tài khoản của chính khách làm người nhận (công tắc "Cùng chủ"): cùng ngân hàng MAV, tên là tên chủ tài khoản
     * viết hoa.
     */
    @NonNull
    public Recipient ownRecipient(@NonNull Account account) {
        String name = user == null ? "" : user.getDisplayName().toUpperCase(Locale.ROOT);
        Bank internal = null;
        List<Bank> list = banks.getValue();
        if (list != null) {
            for (Bank bank : list) {
                if (bank.isInternal()) {
                    internal = bank;
                    break;
                }
            }
        }
        return new Recipient(internal == null ? "MAV" : internal.getCode(), internal == null ? "MAV Bank"
                : internal.getName(), account.getNumber(), name);
    }

    // ---- dữ liệu nền ----

    public LiveData<Policy> getPolicy() {
        return policy;
    }

    public LiveData<List<Account>> getCheckingAccounts() {
        return checkingAccounts;
    }

    public LiveData<Account> getSourceAccount() {
        return source;
    }

    public void setSourceAccount(@NonNull Account account) {
        source.setValue(account);
    }

    public LiveData<List<Bank>> getBanks() {
        return banks;
    }

    /** Lỗi tải dữ liệu nền (policy, tài khoản, ngân hàng) để hiện Snackbar một lần. */
    public LiveData<Event<String>> getLoadErrors() {
        return loadErrors;
    }

    @Nullable
    public User getUser() {
        return user;
    }

    // ---- Chọn người nhận ----

    public LiveData<RecipientTab> getTab() {
        return tab;
    }

    public void setTab(@NonNull RecipientTab newTab) {
        tab.setValue(newTab);
    }

    public void setQuery(@Nullable String text) {
        query.setValue(text == null ? "" : text);
    }

    /** Danh bạ đã lọc theo tab (Danh bạ giữ thứ tự, Gần đây xếp mới dùng nhất trước) và ô tìm kiếm. */
    public LiveData<List<Recipient>> getContacts() {
        return contacts;
    }

    /** Tối đa 4 người nhận dùng gần nhất, cho dải avatar "Gần đây". */
    public LiveData<List<Recipient>> getRecentRecipients() {
        return recentRecipients;
    }

    private List<Recipient> toRecipients(@NonNull List<Beneficiary> list) {
        List<Recipient> result = new ArrayList<>();
        for (Beneficiary item : list) {
            result.add(new Recipient(item.getBankCode(), bankName(item.getBankCode()),
                    item.getAccountNumber(), item.getName()));
        }
        return result;
    }

    @NonNull
    private String bankName(@NonNull String code) {
        List<Bank> list = banks.getValue();
        if (list != null) {
            for (Bank bank : list) {
                if (bank.getCode().equals(code)) {
                    return bank.getName();
                }
            }
        }
        return code;
    }

    private void recomputeContacts() {
        Resource<List<Beneficiary>> resource = beneficiaries.getValue();
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null) {
            return;
        }
        List<Beneficiary> list = new ArrayList<>(resource.data);
        if (tab.getValue() == RecipientTab.RECENT) {
            Collections.sort(list, Comparator.comparing(Beneficiary::getLastUsedAt).reversed());
        }
        String q = TextNormalizer.forSearch(query.getValue());
        String digits = q.replaceAll("\\D", "");
        List<Recipient> result = new ArrayList<>();
        for (Recipient item : toRecipients(list)) {
            boolean match = q.isEmpty()
                    || TextNormalizer.forSearch(item.getName()).contains(q)
                    || TextNormalizer.forSearch(item.getBankName()).contains(q)
                    || (!digits.isEmpty() && item.getAccountNumber().contains(digits));
            if (match) {
                result.add(item);
            }
        }
        contacts.setValue(result);
    }

    private void recomputeRecent() {
        Resource<List<Beneficiary>> resource = beneficiaries.getValue();
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null) {
            return;
        }
        List<Beneficiary> list = new ArrayList<>(resource.data);
        Collections.sort(list, Comparator.comparing(Beneficiary::getLastUsedAt).reversed());
        if (list.size() > RECENT_LIMIT) {
            list = new ArrayList<>(list.subList(0, RECENT_LIMIT));
        }
        recentRecipients.setValue(toRecipients(list));
    }

    public void selectRecipient(@NonNull Recipient chosen) {
        recipient.setValue(chosen);
    }

    @Nullable
    public Recipient getSelectedRecipient() {
        return recipient.getValue();
    }

    public LiveData<Recipient> getRecipient() {
        return recipient;
    }

    // ---- Tài khoản mới ----

    public LiveData<Bank> getSelectedBank() {
        return selectedBank;
    }

    public void selectBank(@NonNull Bank bank) {
        selectedBank.setValue(bank);
        startLookup();
    }

    /** Làm mới form "Tài khoản mới" khi mở từ màn chọn người nhận. */
    public void resetNewAccountForm() {
        accountNumberInput = "";
        startLookup();
    }

    public void onAccountNumberChanged(@Nullable String digits) {
        accountNumberInput = digits == null ? "" : digits;
        startLookup();
    }

    @NonNull
    public String getAccountNumberInput() {
        return accountNumberInput;
    }

    public LiveData<LookupState> getLookup() {
        return lookup;
    }

    /** Số tài khoản đủ độ dài hợp lệ cho ngân hàng đang chọn: MAV đúng 10 chữ số, ngân hàng khác 8 đến 16. */
    public boolean isAccountNumberValid(@Nullable Bank bank, @Nullable String digits) {
        if (bank == null) {
            return false;
        }
        return bank.isInternal() ? AccountNumberRule.isValidInternal(digits) : AccountNumberRule.isValidExternal(digits);
    }

    private void startLookup() {
        int requestId = ++lookupRequestId;
        if (activeLookup != null) {
            lookup.removeSource(activeLookup);
            activeLookup = null;
        }
        Bank bank = selectedBank.getValue();
        if (bank == null || !isAccountNumberValid(bank, accountNumberInput)) {
            lookup.setValue(new LookupState(LookupState.Status.IDLE, null));
            return;
        }
        lookup.setValue(new LookupState(LookupState.Status.LOADING, null));
        LiveData<Resource<AccountLookup>> source = directory.lookup(bank.getCode(), accountNumberInput);
        activeLookup = source;
        lookup.addSource(source, resource -> {
            if (requestId != lookupRequestId || resource.status == Resource.Status.LOADING) {
                return;
            }
            lookup.removeSource(source);
            activeLookup = null;
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                AccountLookup found = resource.data;
                lookup.setValue(new LookupState(LookupState.Status.FOUND,
                        new Recipient(bank.getCode(), bank.getName(), found.getAccountNumber(), found.getOwnerName())));
            } else {
                lookup.setValue(new LookupState(LookupState.Status.NOT_FOUND, null));
            }
        });
    }

    /** Người nhận đã tra cứu thành công đã có trong danh bạ chưa. */
    public boolean isInContacts(@NonNull Recipient candidate) {
        Resource<List<Beneficiary>> resource = beneficiaries.getValue();
        if (resource == null || resource.data == null) {
            return false;
        }
        for (Beneficiary item : resource.data) {
            if (item.isSameAccount(candidate.getBankCode(), candidate.getAccountNumber())) {
                return true;
            }
        }
        return false;
    }

    public LiveData<Resource<List<Beneficiary>>> getBeneficiaries() {
        return beneficiaries;
    }

    public LiveData<Event<Resource<Beneficiary>>> getSaveEvents() {
        return saveEvents;
    }

    /** Lưu người nhận vừa tra cứu vào danh bạ. */
    public void saveToContacts(@NonNull Recipient toSave) {
        LiveData<Resource<Beneficiary>> result = beneficiaryRepository.add(
                user == null ? "" : user.getId(), toSave.getBankCode(), toSave.getAccountNumber(), toSave.getName());
        saveEvents.addSource(result, resource -> {
            if (resource.status != Resource.Status.LOADING) {
                saveEvents.removeSource(result);
                saveEvents.setValue(new Event<>(resource));
            }
        });
    }

    // ---- Số tiền và xác nhận ----

    public long getAmount() {
        return amount;
    }

    @NonNull
    public String getNote() {
        return note;
    }

    public void setAmountAndNote(long newAmount, @Nullable String newNote) {
        amount = newAmount;
        note = newNote == null ? "" : newNote.trim();
    }

    /** Nội dung mặc định kiểu ngân hàng: tên người gửi không dấu viết hoa + "chuyen tien". */
    @NonNull
    public String defaultNote() {
        String name = user == null ? "" : TextNormalizer.removeDiacritics(user.getDisplayName()).toUpperCase(Locale.ROOT);
        return (name + " chuyen tien").trim();
    }

    private static LocalDate today() {
        return LocalDate.now(DateUtils.VIETNAM);
    }

    /** Phí cho số tiền này với người nhận đang chọn; 0 nếu chưa có policy hoặc người nhận. */
    public long feeFor(long forAmount) {
        Policy p = policy.getValue();
        Recipient r = recipient.getValue();
        if (p == null || r == null) {
            return 0;
        }
        return new FeeCalculator(p.getFeeTable()).calculate(r.isInternal(), forAmount);
    }

    /** Phí liên ngân hàng thấp nhất để hiển thị "Từ ... ₫" khi chưa biết số tiền. */
    public long minExternalFee() {
        Policy p = policy.getValue();
        return p == null ? 0 : new FeeCalculator(p.getFeeTable()).minExternalFee();
    }

    public long internalFee() {
        Policy p = policy.getValue();
        return p == null ? 0 : p.getFeeTable().getInternalFee();
    }

    /** Hạn mức ngày còn lại của tài khoản nguồn hôm nay. */
    public long dailyRemaining() {
        Account account = source.getValue();
        return account == null ? 0 : account.getDailyRemaining(today());
    }

    /**
     * Kiểm tra số tiền với tài khoản nguồn, người nhận và policy. Trả null khi chưa đủ dữ liệu để kiểm tra
     * (policy/tài khoản/người nhận chưa có).
     */
    @Nullable
    public ValidationResult validate(long forAmount) {
        Policy p = policy.getValue();
        Account account = source.getValue();
        Recipient r = recipient.getValue();
        if (p == null || account == null || r == null) {
            return null;
        }
        if (r.isInternal() && r.getAccountNumber().equals(account.getNumber())) {
            return ValidationResult.error(ValidationResult.Code.SAME_ACCOUNT, 0);
        }
        long fee = new FeeCalculator(p.getFeeTable()).calculate(r.isInternal(), Math.max(forAmount, 0));
        return new TransferLimitRule(p).validate(account, forAmount, fee, !r.isInternal(), today());
    }

    /** Phương thức xác thực cho số tiền này (theo BiometricRule và ngưỡng trong Policy). */
    @Nullable
    public AuthRequirement authRequirement(long forAmount) {
        Policy p = policy.getValue();
        Account account = source.getValue();
        if (p == null || account == null) {
            return null;
        }
        BiometricRule rule = new BiometricRule(p);
        boolean newDevice = user != null && devices.isNewDeviceForTransfer(user.getId());
        Set<BiometricRule.Reason> reasons = rule.reasons(forAmount, account.getEffectiveDailyUsed(today()), newDevice);
        return new AuthRequirement(reasons, rule.getPerTxnThreshold(), rule.getDailyThreshold(),
                com.example.mobilebanking.core.security.FaceIdSetting.isEnabled(user == null ? null : user.getId()));
    }

    // ---- Xác thực và thực hiện giao dịch (Khối 4b) ----

    /**
     * Bắt đầu một lượt xác thực mới: sinh txnId mới (idempotency key) và xóa kết quả các bước trước, trừ khi lượt
     * trước bị mất mạng/hết thời gian (UNAVAILABLE): khi đó giữ nguyên txnId để "Thử lại" không chuyển tiền hai lần.
     */
    public void beginAuthentication() {
        txnIds.beginAttempt();
        otpVerified = false;
        faceVerified = false;
        attempts.reset();
        faceAttempts.reset();
        lastResult.setValue(null);
    }

    /** Khuôn mặt vừa quét đã khớp kyc/{uid}: ghi nhận để sang Smart OTP (authMethod OTP_FACE). */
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

    /** Hết lượt quét mặt: ghi giao dịch thất bại FACE_VERIFY_FAILED (tiền chưa bị trừ). */
    @Override
    public void onFaceExhausted() {
        runAsync(() -> useCase.fail(buildRequest(), policy.getValue(), TransferFailure.FACE_VERIFY_FAILED));
    }

    @Nullable
    @Override
    public String currentTransactionId() {
        return txnIds.current();
    }

    @Override
    public int remainingOtpAttempts() {
        return attempts.remaining();
    }

    /**
     * Kiểm tra mã Smart OTP người dùng nhập. Đúng thì thực hiện chuyển tiền (kết quả qua {@link #getResultEvents()});
     * sai thì đếm, chạm ngưỡng khóa của chính sách thì ghi nhận giao dịch thất bại.
     */
    @NonNull
    @Override
    public OtpOutcome onOtpEntered(@NonNull String code) {
        if (user == null || Boolean.TRUE.equals(processing.getValue())) {
            com.example.mobilebanking.core.MavLock.d("[verify] màn=TransferViewModel.onOtpEntered BỎ QUA: user="
                    + (user == null ? "NULL" : user.getId()) + " processing=" + processing.getValue()
                    + " -> trả WRONG, KHÔNG gọi verifier, KHÔNG đếm");
            return OtpOutcome.WRONG;
        }
        return afterOtp(attempts.enter(otpVerifier, user.getId(), code));
    }

    @NonNull
    @Override
    public OtpOutcome onBiometricUnlocked(@NonNull byte[] secret) {
        if (user == null || Boolean.TRUE.equals(processing.getValue())) {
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
        AuthRequirement auth = authRequirement(amount);
        return auth != null && auth.faceSufficient();
    }

    /** Khách chọn xác nhận chỉ bằng khuôn mặt (FaceID, giao dịch nhỏ): thực hiện với authMethod FACE. */
    @Override
    public void onFaceOnlyConfirmed() {
        if (user == null || Boolean.TRUE.equals(processing.getValue()) || !faceVerified
                || !isFaceSufficient()) {
            return;
        }
        runAsync(() -> useCase.execute(buildRequest(), policy.getValue()));
    }

    private OtpOutcome afterOtp(@NonNull OtpOutcome outcome) {
        if (outcome == OtpOutcome.ACCEPTED) {
            otpVerified = true;
            runAsync(() -> useCase.execute(buildRequest(), policy.getValue()));
        } else if (outcome == OtpOutcome.TOO_MANY) {
            runAsync(() -> useCase.fail(buildRequest(), policy.getValue(), TransferFailure.OTP_ATTEMPTS_EXCEEDED));
        }
        return outcome;
    }

    /** true khi đang gửi giao dịch (khóa nút Back và bàn phím). */
    @NonNull
    @Override
    public LiveData<Boolean> getProcessing() {
        return processing;
    }

    // ---- AuthStepHost: màn khuôn mặt và Smart OTP dùng chung ----

    @Override
    public boolean isReadyForAuthentication() {
        return recipient.getValue() != null && amount > 0;
    }

    @Override
    public int fallbackDestination() {
        return qrFlow ? com.example.mobilebanking.R.id.transferFormFragment
                : com.example.mobilebanking.R.id.transferRecipientFragment;
    }

    @NonNull
    @Override
    public CharSequence otpPrompt(@NonNull android.content.Context context) {
        Recipient to = recipient.getValue();
        return context.getString(com.example.mobilebanking.R.string.transfer_otp_body,
                com.example.mobilebanking.core.Money.format(amount), to == null ? "" : to.getName());
    }

    @NonNull
    @Override
    public LiveData<Event<Boolean>> getAuthResultEvents() {
        return authResultEvents;
    }

    /** Kết quả cuối (thành công hoặc thất bại), phát một lần để điều hướng. */
    public LiveData<Event<TransferResult>> getResultEvents() {
        return resultEvents;
    }

    /** Kết quả gần nhất, để màn Thành công/Thất bại hiển thị (giữ qua xoay màn hình). */
    public LiveData<TransferResult> getLastResult() {
        return lastResult;
    }

    @NonNull
    private TransferRequest buildRequest() {
        Account account = source.getValue();
        Recipient to = recipient.getValue();
        return new TransferRequest(txnIds.current(), user.getId(), user.getDisplayName(), account.getNumber(), to, amount, note,
                otpVerified, faceVerified, devices.isNewDeviceForTransfer(user.getId()));
    }

    /** Chạy tác vụ trên luồng nền sau một độ trễ ngắn giả lập mạng; xong thì phát kết quả về luồng chính. */
    private void runAsync(@NonNull Supplier<TransferResult> task) {
        if (policy.getValue() == null || source.getValue() == null || recipient.getValue() == null) {
            return;
        }
        processing.setValue(true);
        executor.execute(() -> {
            try {
                Thread.sleep(PROCESSING_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            TransferResult result;
            try {
                result = task.get();
            } catch (LedgerUnavailableException e) {
                // Mất mạng hoặc Firestore từ chối: báo giao dịch không thực hiện được thay vì làm app thoát
                result = TransferResult.failed(buildRequest(), TransferFailure.UNAVAILABLE, "", 0L, Instant.now());
            }
            txnIds.record(result.getFailure());
            lastResult.postValue(result);
            processing.postValue(false);
            resultEvents.postValue(new Event<>(result));
        });
    }
}
