package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.officer.AuditLog;
import com.example.mobilebanking.domain.model.officer.Customer;
import com.example.mobilebanking.domain.model.officer.CustomerStatus;
import com.example.mobilebanking.domain.model.identity.KycStatus;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;
import com.example.mobilebanking.domain.repository.officer.CustomerRepository;
import com.example.mobilebanking.domain.rules.officer.CustomerValidator;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Hồ sơ khách hàng mock trong bộ nhớ (chưa Firestore). Có 4 khách mẫu; khách do cán bộ tạo được lưu kèm mật khẩu tạm
 * để đăng nhập bằng số điện thoại (hoặc CCCD) ở {@link MockAuthRepository}. Mật khẩu chỉ giữ trong bộ nhớ vì là mock;
 * bản Firebase sẽ tạo tài khoản Auth và bắt đổi mật khẩu tạm ở lần đăng nhập đầu (xem BACKLOG).
 */
public class MockCustomerRepository implements CustomerRepository {

    public static final String MAI_UID = "cus-0912345678";
    public static final String BAO_UID = "cus-0987654321";
    public static final String KHOA_UID = MockBankStore.RECIPIENT_UID;
    public static final String SEED_OFFICER_UID = "off-officer01";

    private final Object lock = new Object();
    private final List<Customer> customers = new ArrayList<>();
    private final Map<String, String> tempPasswords = new HashMap<>();
    private final MutableLiveData<List<Customer>> live;
    private int lastCif;
    @Nullable
    private final AuditLogRepository auditSink;

    public MockCustomerRepository(@NonNull Clock clock) {
        this(clock, null);
    }

    /** {@code auditSink} nhận audit của lần khách tự sửa (bản Firebase ghi audit cùng batch với hồ sơ). */
    public MockCustomerRepository(@NonNull Clock clock, @Nullable AuditLogRepository auditSink) {
        this.auditSink = auditSink;
        LocalDate today = LocalDate.now(clock.withZone(DateUtils.VIETNAM));
        seed(MockAuthRepository.CUSTOMER_UID, "0012345", "Phạm Ngọc Anh", "079201001234", "0901234567",
                LocalDate.of(2005, 11, 25), "12 Nguyễn Văn Linh, Q.7, TP.HCM", "anh.pham@email.com",
                CustomerStatus.ACTIVE, KycStatus.ENROLLED, at(LocalDate.of(2026, 9, 1), 9, 0));
        seed(KHOA_UID, "0012301", "Trần Minh Khoa", "079195004321", "0933221100",
                LocalDate.of(1995, 3, 14), "45 Lê Lợi, Q.1, TP.HCM", "",
                CustomerStatus.ACTIVE, KycStatus.ENROLLED, at(LocalDate.of(2026, 9, 5), 14, 30));
        seed(BAO_UID, "0012347", "Võ Quốc Bảo", "079199007788", "0987654321",
                LocalDate.of(1999, 7, 2), "", "",
                CustomerStatus.PENDING_KYC, KycStatus.NONE, at(today, 9, 40));
        seed(MAI_UID, "0012346", "Đỗ Thị Mai", "079300112233", "0912345678",
                LocalDate.of(2000, 1, 20), "8 Trần Hưng Đạo, Q.5, TP.HCM", "mai.do@email.com",
                CustomerStatus.ACTIVE, KycStatus.ENROLLED, at(today, 10, 15));
        live = new MutableLiveData<>(snapshot());
    }

    private static Instant at(LocalDate date, int hour, int minute) {
        return LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(DateUtils.VIETNAM).toInstant();
    }

    private void seed(String uid, String cif, String name, String nationalId, String phone, LocalDate dob,
                      String address, String email, CustomerStatus status, KycStatus kyc, Instant createdAt) {
        customers.add(new Customer(uid, cif, name, nationalId, phone, dob, address, email, status, kyc, createdAt,
                SEED_OFFICER_UID));
        lastCif = Math.max(lastCif, Integer.parseInt(cif));
    }

    @NonNull
    @Override
    public LiveData<List<Customer>> customersLive() {
        return live;
    }

    @NonNull
    @Override
    public List<Customer> getCustomers() {
        synchronized (lock) {
            return snapshot();
        }
    }

    @Nullable
    @Override
    public Customer findByUid(@NonNull String uid) {
        synchronized (lock) {
            for (Customer customer : customers) {
                if (customer.getUid().equals(uid)) {
                    return customer;
                }
            }
            return null;
        }
    }

    @Nullable
    @Override
    public Customer findByPhone(@NonNull String phone) {
        String normalized = CustomerValidator.normalizeDigits(phone);
        synchronized (lock) {
            for (Customer customer : customers) {
                if (customer.getPhone().equals(normalized)) {
                    return customer;
                }
            }
            return null;
        }
    }

    @Nullable
    @Override
    public Customer findByNationalId(@NonNull String nationalId) {
        String normalized = CustomerValidator.normalizeDigits(nationalId);
        synchronized (lock) {
            for (Customer customer : customers) {
                if (customer.getNationalId().equals(normalized)) {
                    return customer;
                }
            }
            return null;
        }
    }

    @NonNull
    @Override
    public String nextCif() {
        synchronized (lock) {
            lastCif++;
            return String.format(Locale.ROOT, "%07d", lastCif);
        }
    }

    @Override
    public void create(@NonNull Customer customer, @NonNull String tempPassword) {
        synchronized (lock) {
            customers.add(customer);
            tempPasswords.put(customer.getUid(), tempPassword);
            live.postValue(snapshot());
        }
    }

    /**
     * Khách đăng nhập bằng số điện thoại hoặc CCCD và mật khẩu tạm do cán bộ cấp. Chỉ khách đang hoạt động và đã eKYC
     * mới đăng nhập được; trả null nếu sai thông tin.
     */
    @Nullable
    public Customer verifyTempCredentials(@NonNull String loginId, @NonNull String password) {
        String id = CustomerValidator.normalizeDigits(loginId);
        synchronized (lock) {
            for (Customer customer : customers) {
                boolean idMatches = customer.getPhone().equals(id) || customer.getNationalId().equals(id);
                String expected = tempPasswords.get(customer.getUid());
                if (idMatches && expected != null && customer.isEligibleForAccounts()
                        && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                        password.getBytes(StandardCharsets.UTF_8))) {
                    return customer;
                }
            }
            return null;
        }
    }

    /** Mới tạo nhất trước. Gọi khi đang giữ lock. */
    @NonNull
    private List<Customer> snapshot() {
        List<Customer> copy = new ArrayList<>(customers);
        Collections.sort(copy, (a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
        return copy;
    }

    @Override
    public boolean unlock(@NonNull String uid) {
        synchronized (lock) {
            for (int i = 0; i < customers.size(); i++) {
                if (customers.get(i).getUid().equals(uid)) {
                    customers.set(i, customers.get(i).withStatus(CustomerStatus.ACTIVE));
                    live.postValue(snapshot());
                    return true;
                }
            }
            return false;
        }
    }

    @Override
    public boolean lock(@NonNull String uid) {
        synchronized (lock) {
            for (int i = 0; i < customers.size(); i++) {
                if (customers.get(i).getUid().equals(uid)) {
                    customers.set(i, customers.get(i).withStatus(CustomerStatus.LOCKED));
                    live.postValue(snapshot());
                    return true;
                }
            }
            return false;
        }
    }

    @Override
    public boolean updateContact(@NonNull String uid, @NonNull String phone, @NonNull String email,
                                 @NonNull String address) {
        synchronized (lock) {
            for (int i = 0; i < customers.size(); i++) {
                if (customers.get(i).getUid().equals(uid)) {
                    customers.set(i, customers.get(i).withContact(phone, email, address));
                    live.postValue(snapshot());
                    return true;
                }
            }
            return false;
        }
    }

    @Override
    public boolean updateOwnContact(@NonNull String uid, @NonNull String email, @NonNull String address,
                                    @NonNull AuditLog audit) {
        synchronized (lock) {
            for (int i = 0; i < customers.size(); i++) {
                Customer current = customers.get(i);
                if (current.getUid().equals(uid)) {
                    customers.set(i, current.withContact(current.getPhone(), email, address));
                    live.postValue(snapshot());
                    if (auditSink != null) {
                        auditSink.append(audit);
                    }
                    return true;
                }
            }
            return false;
        }
    }
}
