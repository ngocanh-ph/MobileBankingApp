package com.example.mobilebanking.presentation.feature.officer;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerDraft;
import com.example.mobilebanking.domain.model.customer.IdPhotos;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.loan.LoanTerms;
import com.example.mobilebanking.domain.model.loan.RepaymentFrequency;
import com.example.mobilebanking.domain.model.loan.RepaymentMethod;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.model.system.OfficerError;
import com.example.mobilebanking.domain.model.system.OfficerResult;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.domain.rules.LoanInputRule;
import com.example.mobilebanking.domain.rules.RoleGuard;
import com.example.mobilebanking.domain.rules.ValidationError;
import com.example.mobilebanking.domain.service.loan.LoanSchedulers;
import com.example.mobilebanking.domain.usecase.account.OpenAccountUseCase;
import com.example.mobilebanking.domain.usecase.account.UpdateInterestRateUseCase;
import com.example.mobilebanking.domain.usecase.customer.CreateCustomerUseCase;
import com.example.mobilebanking.domain.usecase.customer.LockCustomerUseCase;
import com.example.mobilebanking.domain.usecase.customer.UnlockCustomerUseCase;
import com.example.mobilebanking.domain.usecase.customer.UpdateProfileUseCase;
import com.example.mobilebanking.domain.usecase.face.FaceEnrollmentPermissionUseCase;
import com.example.mobilebanking.domain.usecase.loan.CreateLoanUseCase;
import com.example.mobilebanking.presentation.common.util.Event;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ViewModel dùng chung cho cả khu vực cán bộ (gắn với officer_graph): tổng quan, tạo khách hàng (thông tin, CCCD,
 * khuôn mặt), mở tài khoản, lập khoản vay và màn kết quả. Quy tắc nghiệp vụ và audit log nằm ở các use case; lớp này
 * giữ trạng thái màn hình và chạy thao tác ghi ở luồng nền.
 */
public class OfficerViewModel extends ViewModel {

    private static final String TAG = "OfficerViewModel";

    private static final int RECENT_LIMIT = 5;
    /** Thời gian xử lý giả lập để thấy trạng thái loading. */
    private static final long PROCESSING_DELAY_MS = 600;

    public enum CccdSide { FRONT, BACK }

    /** Lỗi từng ô của form khách hàng; null là ô hợp lệ. */
    public static final class CustomerFormErrors {
        @Nullable
        public final ValidationError fullName;
        @Nullable
        public final ValidationError nationalId;
        @Nullable
        public final ValidationError dateOfBirth;
        @Nullable
        public final ValidationError phone;
        @Nullable
        public final ValidationError email;
        @Nullable
        public final ValidationError address;

        CustomerFormErrors(@Nullable ValidationError fullName, @Nullable ValidationError nationalId,
                           @Nullable ValidationError dateOfBirth, @Nullable ValidationError phone,
                           @Nullable ValidationError email, @Nullable ValidationError address) {
            this.fullName = fullName;
            this.nationalId = nationalId;
            this.dateOfBirth = dateOfBirth;
            this.phone = phone;
            this.email = email;
            this.address = address;
        }

        public boolean hasErrors() {
            return fullName != null || nationalId != null || dateOfBirth != null || phone != null
                    || email != null || address != null;
        }
    }

    /** Lỗi từng ô của form khoản vay. */
    public static final class LoanFormErrors {
        @Nullable
        public final ValidationError principal;
        @Nullable
        public final ValidationError years;
        @Nullable
        public final ValidationError rate;

        LoanFormErrors(@Nullable ValidationError principal, @Nullable ValidationError years,
                       @Nullable ValidationError rate) {
            this.principal = principal;
            this.years = years;
            this.rate = rate;
        }

        public boolean hasErrors() {
            return principal != null || years != null || rate != null;
        }
    }

    /** Số liệu hôm nay ở màn Tổng quan. */
    public static final class Stats {
        public final int newCustomers;
        public final int accountsOpened;

        Stats(int newCustomers, int accountsOpened) {
            this.newCustomers = newCustomers;
            this.accountsOpened = accountsOpened;
        }
    }

    /** Một dòng "khách hàng gần đây" kèm việc đã có tài khoản chưa. */
    public static final class RecentCustomer {
        @NonNull
        public final Customer customer;
        public final boolean hasAccount;

        RecentCustomer(@NonNull Customer customer, boolean hasAccount) {
            this.customer = customer;
            this.hasAccount = hasAccount;
        }
    }

    /** Kết quả tính thử khoản vay: kỳ đầu, tổng lãi và toàn bộ lịch trả nợ. */
    public static final class LoanPreview {
        @NonNull
        public final LoanTerms terms;
        @NonNull
        public final List<Installment> schedule;
        public final long firstPayment;
        public final long totalInterest;

        LoanPreview(@NonNull LoanTerms terms, @NonNull List<Installment> schedule) {
            this.terms = terms;
            this.schedule = schedule;
            this.firstPayment = schedule.get(0).getTotal();
            this.totalInterest = LoanSchedulers.totalInterest(schedule);
        }
    }

    /** Nội dung màn Thành công. */
    public static final class Summary {
        public enum Kind { CUSTOMER, ACCOUNT, LOAN }

        @NonNull
        public final Kind kind;
        @NonNull
        public final Customer customer;
        /** Chỉ có khi vừa tạo khách mới. */
        @Nullable
        public final String tempPassword;
        /** Có khi vừa mở tài khoản hoặc lập khoản vay. */
        @Nullable
        public final Account account;

        /** Chỉ có nghĩa khi vừa tạo khách mới: kyc đã có vector khuôn mặt thật (false khi chọn đăng ký sau). */
        public final boolean faceEnrolled;

        Summary(@NonNull Kind kind, @NonNull Customer customer, @Nullable String tempPassword,
                @Nullable Account account) {
            this(kind, customer, tempPassword, account, false);
        }

        Summary(@NonNull Kind kind, @NonNull Customer customer, @Nullable String tempPassword,
                @Nullable Account account, boolean faceEnrolled) {
            this.faceEnrolled = faceEnrolled;
            this.kind = kind;
            this.customer = customer;
            this.tempPassword = tempPassword;
            this.account = account;
        }
    }

    /** Kết quả một lần gửi: thành công kèm tóm tắt hoặc lỗi nghiệp vụ. */
    public static final class SubmitResult {
        @Nullable
        public final Summary summary;
        @Nullable
        public final OfficerError error;

        SubmitResult(@Nullable Summary summary, @Nullable OfficerError error) {
            this.summary = summary;
            this.error = error;
        }
    }

    private final AuthRepository auth;
    private final CustomerRepository customers;
    private final AccountRepository accounts;
    private final CreateCustomerUseCase createCustomerUseCase;
    private final OpenAccountUseCase openAccountUseCase;
    private final CreateLoanUseCase createLoanUseCase;
    private final UpdateProfileUseCase updateProfileUseCase;
    private final UpdateInterestRateUseCase updateInterestRateUseCase;
    private final UnlockCustomerUseCase unlockCustomerUseCase;
    private final LockCustomerUseCase lockCustomerUseCase;
    private final FaceEnrollmentPermissionUseCase faceEnrollmentPermissionUseCase;
    /** Trạng thái khuôn mặt của khách đang chọn: null khi chưa tải xong. */
    private final MutableLiveData<FaceState> faceState = new MutableLiveData<>();
    private final MutableLiveData<Event<OfficerError>> faceErrors = new MutableLiveData<>();
    private final MutableLiveData<Event<DuplicateCheck>> duplicateChecks = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> faceRequestSent = new MutableLiveData<>();
    private final MutableLiveData<Event<LockCustomerUseCase.Result>> lockEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<UnlockCustomerUseCase.Result>> unlockEvents = new MutableLiveData<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final LiveData<Stats> stats;
    private final LiveData<List<RecentCustomer>> recentCustomers;
    private final LiveData<List<RecentCustomer>> allCustomers;
    private final LiveData<List<Customer>> eligibleCustomers;
    private final LiveData<List<InterestRate>> rates;
    private final LiveData<List<Account>> repayCandidates;

    private final MutableLiveData<Customer> selectedCustomer = new MutableLiveData<>();
    private final MutableLiveData<AccountType> openType = new MutableLiveData<>(AccountType.CHECKING);
    private final MutableLiveData<Integer> termMonths = new MutableLiveData<>(6);
    private final MutableLiveData<RepaymentMethod> method = new MutableLiveData<>(RepaymentMethod.REDUCING_BALANCE);
    private final MutableLiveData<RepaymentFrequency> frequency = new MutableLiveData<>(RepaymentFrequency.MONTHLY);
    private final MutableLiveData<Account> repayAccount = new MutableLiveData<>();
    private final MutableLiveData<LoanPreview> loanPreview = new MutableLiveData<>();
    private final MutableLiveData<Boolean> frontCaptured = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> backCaptured = new MutableLiveData<>(false);
    /** Ảnh CCCD (JPEG Base64) chỉ nằm trong bộ nhớ cho tới khi tạo khách xong; null khi chưa chụp. */
    @Nullable
    private String idFront;
    @Nullable
    private String idBack;
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Summary> summary = new MutableLiveData<>();
    private final MutableLiveData<Event<SubmitResult>> submitEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<UpdateProfileUseCase.Result>> editEvents = new MutableLiveData<>();
    private final MutableLiveData<Event<OfficerResult<List<InterestRate>>>> rateEvents = new MutableLiveData<>();

    private CustomerDraft draft;

    public OfficerViewModel(@NonNull AuthRepository auth, @NonNull CustomerRepository customers,
                            @NonNull AccountRepository accounts, @NonNull InterestRateRepository interestRates,
                            @NonNull AuditLogRepository auditLogs,
                            @NonNull CreateCustomerUseCase createCustomerUseCase,
                            @NonNull OpenAccountUseCase openAccountUseCase,
                            @NonNull CreateLoanUseCase createLoanUseCase,
                            @NonNull UpdateProfileUseCase updateProfileUseCase,
                            @NonNull UpdateInterestRateUseCase updateInterestRateUseCase,
                            @NonNull UnlockCustomerUseCase unlockCustomerUseCase,
                            @NonNull LockCustomerUseCase lockCustomerUseCase,
                            @NonNull FaceEnrollmentPermissionUseCase faceEnrollmentPermissionUseCase) {
        this.faceEnrollmentPermissionUseCase = faceEnrollmentPermissionUseCase;
        this.auth = auth;
        this.customers = customers;
        this.accounts = accounts;
        this.createCustomerUseCase = createCustomerUseCase;
        this.openAccountUseCase = openAccountUseCase;
        this.createLoanUseCase = createLoanUseCase;
        this.updateProfileUseCase = updateProfileUseCase;
        this.updateInterestRateUseCase = updateInterestRateUseCase;
        this.unlockCustomerUseCase = unlockCustomerUseCase;
        this.lockCustomerUseCase = lockCustomerUseCase;
        this.rates = interestRates.ratesLive();

        MediatorLiveData<Stats> statsMediator = new MediatorLiveData<>();
        Runnable updateStats = () -> statsMediator.setValue(computeStats(customers.customersLive().getValue(),
                auditLogs.logsLive().getValue()));
        statsMediator.addSource(customers.customersLive(), list -> updateStats.run());
        statsMediator.addSource(auditLogs.logsLive(), list -> updateStats.run());
        stats = statsMediator;

        MediatorLiveData<List<RecentCustomer>> recentMediator = new MediatorLiveData<>();
        Runnable updateRecent = () -> recentMediator.setValue(computeRecent(customers.customersLive().getValue(),
                accounts.accountsLive().getValue()));
        recentMediator.addSource(customers.customersLive(), list -> updateRecent.run());
        recentMediator.addSource(accounts.accountsLive(), list -> updateRecent.run());
        recentCustomers = recentMediator;

        MediatorLiveData<List<RecentCustomer>> allMediator = new MediatorLiveData<>();
        Runnable updateAll = () -> allMediator.setValue(computeRecent(customers.customersLive().getValue(),
                accounts.accountsLive().getValue(), Integer.MAX_VALUE));
        allMediator.addSource(customers.customersLive(), list -> updateAll.run());
        allMediator.addSource(accounts.accountsLive(), list -> updateAll.run());
        allCustomers = allMediator;

        eligibleCustomers = Transformations.map(customers.customersLive(), list -> {
            List<Customer> result = new ArrayList<>();
            for (Customer customer : list) {
                if (customer.isEligibleForAccounts()) {
                    result.add(customer);
                }
            }
            return result;
        });

        LiveData<Resource<List<Account>>> ownerAccounts = Transformations.switchMap(selectedCustomer,
                customer -> customer == null ? new MutableLiveData<>(Resource.<List<Account>>success(
                        new ArrayList<>())) : accounts.getAccounts(customer.getUid()));
        repayCandidates = Transformations.map(ownerAccounts, resource -> {
            List<Account> result = new ArrayList<>();
            if (resource.data != null) {
                for (Account account : resource.data) {
                    if (account.getType() == AccountType.CHECKING && account.getStatus() == AccountStatus.ACTIVE) {
                        result.add(account);
                    }
                }
            }
            return result;
        });
    }

    // ---- Tổng quan ----

    @Nullable
    public User getOfficer() {
        return auth.getCurrentUser();
    }

    /** Hôm nay theo giờ Việt Nam. */
    @NonNull
    public LocalDate today() {
        return createLoanUseCase.today();
    }

    @NonNull
    public LiveData<Stats> getStats() {
        return stats;
    }

    @NonNull
    public LiveData<List<RecentCustomer>> getRecentCustomers() {
        return recentCustomers;
    }

    private Stats computeStats(@Nullable List<Customer> customerList, @Nullable List<AuditLog> logs) {
        LocalDate today = today();
        int newCustomers = 0;
        if (customerList != null) {
            for (Customer customer : customerList) {
                if (DateUtils.toLocalDate(customer.getCreatedAt()).equals(today)) {
                    newCustomers++;
                }
            }
        }
        int opened = 0;
        if (logs != null) {
            for (AuditLog log : logs) {
                boolean accountAction = log.getAction() == AuditAction.CREATE_ACCOUNT
                        || log.getAction() == AuditAction.CREATE_LOAN;
                if (accountAction && DateUtils.toLocalDate(log.getAt()).equals(today)) {
                    opened++;
                }
            }
        }
        return new Stats(newCustomers, opened);
    }

    private List<RecentCustomer> computeRecent(@Nullable List<Customer> customerList,
                                               @Nullable List<Account> accountList) {
        return computeRecent(customerList, accountList, RECENT_LIMIT);
    }

    private List<RecentCustomer> computeRecent(@Nullable List<Customer> customerList,
                                               @Nullable List<Account> accountList, int limit) {
        List<RecentCustomer> result = new ArrayList<>();
        if (customerList == null) {
            return result;
        }
        for (Customer customer : customerList) {
            if (result.size() == limit) {
                break;
            }
            boolean hasAccount = false;
            if (accountList != null) {
                for (Account account : accountList) {
                    if (account.getOwnerUid().equals(customer.getUid())) {
                        hasAccount = true;
                        break;
                    }
                }
            }
            result.add(new RecentCustomer(customer, hasAccount));
        }
        return result;
    }

    // ---- Tạo khách hàng: thông tin ----

    /**
     * Kiểm tra form; nếu hợp lệ thì giữ thông tin làm nháp để đi tiếp bước CCCD. Trả về lỗi từng ô.
     */
    @NonNull
    public CustomerFormErrors submitCustomerForm(@Nullable String fullName, @Nullable String nationalId,
                                                 @Nullable String dateOfBirth, @Nullable String phone,
                                                 @Nullable String email, @Nullable String address) {
        LocalDate today = today();
        CustomerFormErrors errors = new CustomerFormErrors(
                CustomerValidator.validateFullName(fullName),
                CustomerValidator.validateNationalId(nationalId),
                CustomerValidator.validateDateOfBirth(dateOfBirth, today),
                CustomerValidator.validatePhone(phone),
                CustomerValidator.validateEmail(email),
                CustomerValidator.validateAddress(address));
        if (!errors.hasErrors()) {
            draft = new CustomerDraft(CustomerValidator.normalizeName(fullName),
                    CustomerValidator.normalizeDigits(nationalId), CustomerValidator.normalizeDigits(phone),
                    CustomerValidator.parseDate(dateOfBirth), CustomerValidator.normalizeName(address),
                    CustomerValidator.normalizeDigits(email));
            idFront = null;
            idBack = null;
            frontCaptured.setValue(false);
            backCaptured.setValue(false);
        }
        return errors;
    }

    public boolean hasCustomerDraft() {
        return draft != null;
    }

    /** Kết quả kiểm trùng ở bước 1: ô nào trùng, hoặc lỗi dịch vụ khi không kiểm được. */
    public static final class DuplicateCheck {
        public final boolean phoneTaken;
        public final boolean nationalIdTaken;
        @Nullable
        public final OfficerError error;

        DuplicateCheck(boolean phoneTaken, boolean nationalIdTaken, @Nullable OfficerError error) {
            this.phoneTaken = phoneTaken;
            this.nationalIdTaken = nationalIdTaken;
            this.error = error;
        }

        public boolean isClear() {
            return !phoneTaken && !nationalIdTaken && error == null;
        }
    }

    @NonNull
    public LiveData<Event<DuplicateCheck>> getDuplicateChecks() {
        return duplicateChecks;
    }

    /**
     * Kiểm số điện thoại và CCCD đã có khách nào dùng chưa ngay khi bấm Tiếp tục ở bước 1, để báo tại ô nhập thay vì đợi
     * tới bước cuối mới bị từ chối. Use case tạo khách vẫn kiểm lại lúc lưu (chặn hai cán bộ tạo cùng lúc).
     */
    public void checkCustomerDuplicates(@NonNull String phone, @NonNull String nationalId) {
        if (Boolean.TRUE.equals(busy.getValue())) {
            return;
        }
        busy.setValue(true);
        executor.execute(() -> {
            DuplicateCheck result;
            try {
                result = new DuplicateCheck(customers.findByPhone(phone) != null,
                        customers.findByNationalId(nationalId) != null, null);
            } catch (RuntimeException e) {
                Log.w(TAG, "Không kiểm được trùng số điện thoại/CCCD", e);
                result = new DuplicateCheck(false, false, OfficerError.SERVICE_UNAVAILABLE);
            }
            busy.postValue(false);
            duplicateChecks.postValue(new Event<>(result));
        });
    }

    @Nullable
    public CustomerDraft getCustomerDraft() {
        return draft;
    }

    // ---- Tạo khách hàng: ảnh CCCD (chụp thật bằng camera, nén JPEG Base64, lưu cùng kyc) ----

    @NonNull
    public LiveData<Boolean> getFrontCaptured() {
        return frontCaptured;
    }

    @NonNull
    public LiveData<Boolean> getBackCaptured() {
        return backCaptured;
    }

    /** Mặt cần chụp tiếp theo: mặt trước trước, rồi mặt sau; null nếu đã đủ cả hai. */
    @Nullable
    public CccdSide nextCccdSide() {
        if (idFront == null) {
            return CccdSide.FRONT;
        }
        return idBack == null ? CccdSide.BACK : null;
    }

    /** Ghi ảnh vừa chụp (JPEG Base64) cho một mặt; chụp lại mặt đã có thì thay ảnh cũ. */
    public void setCccdPhoto(@NonNull CccdSide side, @NonNull String jpegBase64) {
        if (side == CccdSide.FRONT) {
            idFront = jpegBase64;
            frontCaptured.setValue(true);
        } else {
            idBack = jpegBase64;
            backCaptured.setValue(true);
        }
    }

    /** Bỏ ảnh một mặt để chụp lại. */
    public void clearCccdPhoto(@NonNull CccdSide side) {
        if (side == CccdSide.FRONT) {
            idFront = null;
            frontCaptured.setValue(false);
        } else {
            idBack = null;
            backCaptured.setValue(false);
        }
    }

    public boolean isCccdComplete() {
        return Boolean.TRUE.equals(frontCaptured.getValue()) && Boolean.TRUE.equals(backCaptured.getValue());
    }

    // ---- Tạo khách hàng: khuôn mặt xong thì lưu hồ sơ ----

    /**
     * Hoàn tất bước 3/3: lưu khách cùng ảnh CCCD và mở quyền để khách tự quét khuôn mặt, rồi mở tài khoản thanh toán mặc
     * định (số tiền nạp ban đầu 0 hoặc tiền mặt nạp tại quầy). Ghi audit và phát kết quả. Mở tài khoản lỗi thì khách vẫn
     * được tạo và màn kết quả báo chưa có tài khoản (cán bộ mở thêm ở mục Mở tài khoản).
     */
    public void finishCreateCustomer(long initialDeposit) {
        CustomerDraft current = draft;
        User officer = auth.getCurrentUser();
        if (current == null || officer == null || !isCccdComplete()) {
            submitEvents.setValue(new Event<>(new SubmitResult(null, OfficerError.FORBIDDEN)));
            return;
        }
        final IdPhotos photos = new IdPhotos(idFront, idBack);
        runSubmit(() -> {
            OfficerResult<CreateCustomerUseCase.Created> result = createCustomerUseCase.execute(officer, current, null,
                    photos);
            if (!result.isSuccess()) {
                return new SubmitResult(null, result.getError());
            }
            CreateCustomerUseCase.Created created = result.getValue();
            Account defaultAccount = null;
            OfficerResult<Account> opened = openAccountUseCase.execute(officer, new OpenAccountUseCase.Request(
                    created.getCustomer().getUid(), AccountType.CHECKING, Math.max(0, initialDeposit), 0));
            if (opened.isSuccess()) {
                defaultAccount = opened.getValue();
            }
            return new SubmitResult(new Summary(Summary.Kind.CUSTOMER, created.getCustomer(),
                    created.getTempPassword(), defaultAccount, created.isFaceEnrolled()), null);
        });
    }

    /** Bỏ nháp và ảnh CCCD đã chụp (hủy giữa chừng hoặc đã xong). */
    public void resetCustomerFlow() {
        draft = null;
        idFront = null;
        idBack = null;
        frontCaptured.setValue(false);
        backCaptured.setValue(false);
    }

    /** Mọi khách hàng (mới nhất trước) cho màn Tra cứu khách hàng. */
    @NonNull
    public LiveData<List<RecentCustomer>> getAllCustomers() {
        return allCustomers;
    }

    // ---- Chọn khách hàng, dùng cho mở tài khoản và khoản vay ----

    @NonNull
    public LiveData<List<Customer>> getEligibleCustomers() {
        return eligibleCustomers;
    }

    @NonNull
    public LiveData<Customer> getSelectedCustomer() {
        return selectedCustomer;
    }

    public void selectCustomer(@Nullable Customer customer) {
        Customer previous = selectedCustomer.getValue();
        selectedCustomer.setValue(customer);
        if (previous == null || customer == null || !previous.getUid().equals(customer.getUid())) {
            repayAccount.setValue(null);
        }
    }

    /** Chọn khách theo uid (vừa tạo xong, mở tài khoản tiếp). */
    public void selectCustomerByUid(@NonNull String uid) {
        selectCustomer(customers.findByUid(uid));
    }

    // ---- Sửa thông tin khách ----

    @NonNull
    public LiveData<Event<UpdateProfileUseCase.Result>> getEditEvents() {
        return editEvents;
    }

    /** Lưu SĐT, email, địa chỉ mới của khách đang chọn kèm lý do (use case ghi audit EDIT_CUSTOMER). */
    public void saveCustomerEdits(@Nullable String phone, @Nullable String email, @Nullable String address,
                                  @Nullable String reason) {
        Customer customer = selectedCustomer.getValue();
        User officer = auth.getCurrentUser();
        if (customer == null || officer == null) {
            editEvents.setValue(new Event<>(new UpdateProfileUseCase.Result(null,
                    UpdateProfileUseCase.Error.NOT_FOUND, null)));
            return;
        }
        runAsync(() -> {
            UpdateProfileUseCase.Result result = updateProfileUseCase.execute(officer, customer.getUid(), phone,
                    email, address, reason);
            if (result.isSuccess()) {
                selectedCustomer.postValue(result.getCustomer());
            }
            editEvents.postValue(new Event<>(result));
        }, () -> editEvents.postValue(new Event<>(new UpdateProfileUseCase.Result(null,
                UpdateProfileUseCase.Error.SERVICE_UNAVAILABLE, null))));
    }

    @NonNull
    public LiveData<Event<UnlockCustomerUseCase.Result>> getUnlockEvents() {
        return unlockEvents;
    }

    /** Khuôn mặt của khách đang chọn: đã đăng ký chưa và cán bộ đang mở quyền cho khách tự quét hay không. */
    public static final class FaceState {
        public final boolean enrolled;
        public final boolean permissionOpen;

        FaceState(boolean enrolled, boolean permissionOpen) {
            this.enrolled = enrolled;
            this.permissionOpen = permissionOpen;
        }
    }

    @NonNull
    public LiveData<FaceState> getFaceState() {
        return faceState;
    }

    @NonNull
    public LiveData<Event<OfficerError>> getFaceErrors() {
        return faceErrors;
    }

    /** Tải trạng thái khuôn mặt của khách đang chọn (đọc kyc/{uid}). */
    public void loadFaceState() {
        Customer customer = selectedCustomer.getValue();
        if (customer == null) {
            return;
        }
        String uid = customer.getUid();
        executor.execute(() -> faceState.postValue(new FaceState(faceEnrollmentPermissionUseCase.isEnrolled(uid),
                faceEnrollmentPermissionUseCase.isOpen(uid))));
    }

    /** Gửi yêu cầu để khách đang chọn tự đăng ký khuôn mặt trên app (Figma: Gửi yêu cầu); true khi gửi được. */
    @NonNull
    public LiveData<Event<Boolean>> getFaceRequestSent() {
        return faceRequestSent;
    }

    /** Mở quyền (nếu đang đóng) và luôn báo cho khách; không chờ khách quét, cán bộ xem kết quả ở màn Sửa thông tin khách. */
    public void sendFaceRequest() {
        Customer customer = selectedCustomer.getValue();
        User officer = auth.getCurrentUser();
        if (customer == null || officer == null) {
            faceErrors.setValue(new Event<>(OfficerError.CUSTOMER_NOT_FOUND));
            return;
        }
        runAsync(() -> {
            OfficerResult<Boolean> result = faceEnrollmentPermissionUseCase.sendRequest(officer, customer.getUid());
            if (result.isSuccess()) {
                faceState.postValue(new FaceState(false, true));
                faceRequestSent.postValue(new Event<>(true));
            } else {
                faceErrors.postValue(new Event<>(result.getError()));
            }
        }, () -> faceErrors.postValue(new Event<>(OfficerError.SERVICE_UNAVAILABLE)));
    }

    /** Mở hoặc đóng quyền để khách đang chọn tự đăng ký khuôn mặt; use case ghi audit. */
    public void setFaceEnrollmentOpen(boolean open) {
        Customer customer = selectedCustomer.getValue();
        User officer = auth.getCurrentUser();
        if (customer == null || officer == null) {
            faceErrors.setValue(new Event<>(OfficerError.CUSTOMER_NOT_FOUND));
            return;
        }
        runAsync(() -> {
            OfficerResult<Boolean> result = faceEnrollmentPermissionUseCase.setOpen(officer, customer.getUid(), open);
            if (result.isSuccess()) {
                faceState.postValue(new FaceState(faceEnrollmentPermissionUseCase.isEnrolled(customer.getUid()),
                        open));
            } else {
                faceErrors.postValue(new Event<>(result.getError()));
            }
        }, () -> faceErrors.postValue(new Event<>(OfficerError.SERVICE_UNAVAILABLE)));
    }

    /** Mở khóa khách đang chọn (bị khóa vì sai PIN/OTP) kèm lý do; use case ghi audit UNLOCK_CUSTOMER. */
    public void unlockCustomer(@Nullable String reason) {
        Customer customer = selectedCustomer.getValue();
        User officer = auth.getCurrentUser();
        if (customer == null || officer == null) {
            unlockEvents.setValue(new Event<>(new UnlockCustomerUseCase.Result(null,
                    UnlockCustomerUseCase.Error.NOT_FOUND)));
            return;
        }
        runAsync(() -> {
            UnlockCustomerUseCase.Result result = unlockCustomerUseCase.execute(officer, customer.getUid(), reason);
            if (result.isSuccess()) {
                selectedCustomer.postValue(result.getCustomer());
            }
            unlockEvents.postValue(new Event<>(result));
        }, () -> unlockEvents.postValue(new Event<>(new UnlockCustomerUseCase.Result(null,
                UnlockCustomerUseCase.Error.NOT_FOUND))));
    }

    @NonNull
    public LiveData<Event<LockCustomerUseCase.Result>> getLockEvents() {
        return lockEvents;
    }

    /** Khóa khách đang chọn kèm lý do; use case ghi audit LOCK_CUSTOMER. */
    public void lockCustomer(@Nullable String reason) {
        Customer customer = selectedCustomer.getValue();
        User officer = auth.getCurrentUser();
        if (customer == null || officer == null) {
            lockEvents.setValue(new Event<>(new LockCustomerUseCase.Result(null,
                    LockCustomerUseCase.Error.NOT_FOUND)));
            return;
        }
        runAsync(() -> {
            LockCustomerUseCase.Result result = lockCustomerUseCase.execute(officer, customer.getUid(), reason);
            if (result.isSuccess()) {
                selectedCustomer.postValue(result.getCustomer());
            }
            lockEvents.postValue(new Event<>(result));
        }, () -> lockEvents.postValue(new Event<>(new LockCustomerUseCase.Result(null,
                LockCustomerUseCase.Error.NOT_FOUND))));
    }

    // ---- Lãi suất tiết kiệm ----

    @NonNull
    public LiveData<Event<OfficerResult<List<InterestRate>>>> getRateEvents() {
        return rateEvents;
    }

    /** Lưu cả bảng lãi suất (kỳ hạn tháng, %/năm); chỉ kỳ hạn có giá trị mới khác được ghi. */
    public void saveRates(@NonNull Map<Integer, Double> newRates) {
        User officer = auth.getCurrentUser();
        if (officer == null) {
            rateEvents.setValue(new Event<>(OfficerResult.<List<InterestRate>>fail(OfficerError.FORBIDDEN)));
            return;
        }
        runAsync(() -> rateEvents.postValue(new Event<>(updateInterestRateUseCase.executeAll(officer, newRates))),
                () -> rateEvents.postValue(new Event<>(
                        OfficerResult.<List<InterestRate>>fail(OfficerError.SERVICE_UNAVAILABLE))));
    }

    // ---- Mở tài khoản ----

    @NonNull
    public LiveData<AccountType> getOpenType() {
        return openType;
    }

    public void setOpenType(@NonNull AccountType type) {
        openType.setValue(type);
    }

    @NonNull
    public LiveData<List<InterestRate>> getRates() {
        return rates;
    }

    @NonNull
    public LiveData<Integer> getTermMonths() {
        return termMonths;
    }

    public void setTermMonths(int months) {
        if (!Integer.valueOf(months).equals(termMonths.getValue())) {
            termMonths.setValue(months);
        }
    }

    /** Lãi suất của kỳ hạn đang chọn, null nếu chưa có. */
    @Nullable
    public InterestRate selectedRate() {
        List<InterestRate> list = rates.getValue();
        Integer months = termMonths.getValue();
        if (list == null || months == null) {
            return null;
        }
        for (InterestRate rate : list) {
            if (rate.getTermMonths() == months) {
                return rate;
            }
        }
        return null;
    }

    /** Mở tài khoản thanh toán hoặc tiết kiệm cho khách đang chọn. */
    public void openAccount(long initialAmount) {
        Customer customer = selectedCustomer.getValue();
        AccountType type = openType.getValue();
        User officer = auth.getCurrentUser();
        Integer months = termMonths.getValue();
        if (customer == null || type == null || officer == null) {
            submitEvents.setValue(new Event<>(new SubmitResult(null, OfficerError.CUSTOMER_NOT_FOUND)));
            return;
        }
        runSubmit(() -> {
            OfficerResult<Account> result = openAccountUseCase.execute(officer, new OpenAccountUseCase.Request(
                    customer.getUid(), type, initialAmount, months == null ? 0 : months));
            if (!result.isSuccess()) {
                return new SubmitResult(null, result.getError());
            }
            return new SubmitResult(new Summary(Summary.Kind.ACCOUNT, customer, null, result.getValue()), null);
        });
    }

    // ---- Khoản vay ----

    @NonNull
    public LiveData<RepaymentMethod> getMethod() {
        return method;
    }

    public void setMethod(@NonNull RepaymentMethod value) {
        method.setValue(value);
    }

    @NonNull
    public LiveData<RepaymentFrequency> getFrequency() {
        return frequency;
    }

    public void setFrequency(@NonNull RepaymentFrequency value) {
        frequency.setValue(value);
    }

    /** Các tài khoản thanh toán đang hoạt động của khách đang chọn (để chọn tài khoản trả nợ). */
    @NonNull
    public LiveData<List<Account>> getRepayCandidates() {
        return repayCandidates;
    }

    @NonNull
    public LiveData<Account> getRepayAccount() {
        return repayAccount;
    }

    public void setRepayAccount(@Nullable Account account) {
        repayAccount.setValue(account);
    }

    @NonNull
    public LiveData<LoanPreview> getLoanPreview() {
        return loanPreview;
    }

    /** Lỗi từng ô của form khoản vay ({@code principal} 0 và {@code years} 0 là chưa nhập, {@code rate} âm là chưa nhập). */
    @NonNull
    public LoanFormErrors validateLoan(long principal, int years, double ratePercent) {
        return new LoanFormErrors(LoanInputRule.validatePrincipal(principal), LoanInputRule.validateYears(years),
                LoanInputRule.validateRate(ratePercent));
    }

    /**
     * Tính thử khoản vay với phương pháp và kỳ trả đang chọn rồi phát qua {@link #getLoanPreview()}; null nếu
     * chưa đủ dữ liệu hợp lệ.
     */
    public void updateLoanPreview(long principal, int years, double ratePercent) {
        RepaymentMethod currentMethod = method.getValue();
        RepaymentFrequency currentFrequency = frequency.getValue();
        if (currentMethod == null || currentFrequency == null
                || validateLoan(principal, years, ratePercent).hasErrors()) {
            loanPreview.setValue(null);
            return;
        }
        LoanTerms terms = new LoanTerms(principal, ratePercent, years, currentMethod, currentFrequency, today());
        loanPreview.setValue(new LoanPreview(terms, LoanSchedulers.generate(terms)));
    }

    /** Lập khoản vay theo bản xem trước hiện tại cho khách đang chọn. */
    public void createLoan() {
        Customer customer = selectedCustomer.getValue();
        Account repay = repayAccount.getValue();
        LoanPreview preview = loanPreview.getValue();
        User officer = auth.getCurrentUser();
        if (customer == null || preview == null || officer == null) {
            submitEvents.setValue(new Event<>(new SubmitResult(null, OfficerError.CUSTOMER_NOT_FOUND)));
            return;
        }
        if (repay == null) {
            submitEvents.setValue(new Event<>(new SubmitResult(null, OfficerError.REPAY_ACCOUNT_INVALID)));
            return;
        }
        runSubmit(() -> {
            OfficerResult<CreateLoanUseCase.Result> result = createLoanUseCase.execute(officer, customer.getUid(),
                    preview.terms, repay.getNumber());
            if (!result.isSuccess()) {
                return new SubmitResult(null, result.getError());
            }
            return new SubmitResult(new Summary(Summary.Kind.LOAN, customer, null,
                    result.getValue().getAccount()), null);
        });
    }

    // ---- Kết quả ----

    @NonNull
    public LiveData<Boolean> getBusy() {
        return busy;
    }

    @NonNull
    public LiveData<Event<SubmitResult>> getSubmitEvents() {
        return submitEvents;
    }

    /** Tóm tắt của lần thao tác thành công gần nhất, cho màn Thành công. */
    @NonNull
    public LiveData<Summary> getSummary() {
        return summary;
    }

    /** Quyền cán bộ của phiên hiện tại. */
    public boolean isOfficerSession() {
        return RoleGuard.canAccessOfficer(auth.getCurrentUser());
    }

    private interface Work {
        SubmitResult run();
    }

    /** Chạy việc nền không có độ trễ giả lập (lưu chỉnh sửa); bỏ qua nếu đang bận. */
    private void runAsync(@NonNull Runnable work, @NonNull Runnable onFailure) {
        if (Boolean.TRUE.equals(busy.getValue())) {
            return;
        }
        busy.setValue(true);
        executor.execute(() -> {
            try {
                work.run();
            } catch (RuntimeException e) {
                Log.w(TAG, "Thao tác của cán bộ lỗi", e);
                onFailure.run();
            } finally {
                busy.postValue(false);
            }
        });
    }

    private void runSubmit(@NonNull Work work) {
        if (Boolean.TRUE.equals(busy.getValue())) {
            return;
        }
        busy.setValue(true);
        executor.execute(() -> {
            try {
                Thread.sleep(PROCESSING_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            SubmitResult result;
            try {
                result = work.run();
            } catch (RuntimeException e) {
                Log.w(TAG, "Thao tác của cán bộ lỗi", e);
                result = new SubmitResult(null, OfficerError.SERVICE_UNAVAILABLE);
            }
            if (result.summary != null) {
                summary.postValue(result.summary);
            }
            busy.postValue(false);
            submitEvents.postValue(new Event<>(result));
        });
    }

    @Override
    protected void onCleared() {
        executor.shutdownNow();
    }
}
