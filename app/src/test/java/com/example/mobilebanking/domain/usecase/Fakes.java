package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.data.InMemoryTransferLedger;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerDraft;
import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.KycRecord;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.customer.Role;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.CustomerRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.repository.KycRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bản giả trong bộ nhớ của các repository cho test use case. Các hàm trả LiveData không dùng trong test nên trả null
 * (LiveData cần Looper của Android).
 */
final class Fakes {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-10-17T03:00:00Z"), ZoneOffset.UTC);
    static final LocalDate TODAY = LocalDate.of(2026, 10, 17);

    static final User OFFICER = new User("off-officer01", "Trần Minh Quân", null, Role.OFFICER, null);
    static final User CUSTOMER_USER = new User("cus-0901234567", "Phạm Ngọc Anh", "0901234567", Role.CUSTOMER,
            "0012345");

    private Fakes() {
    }

    static CustomerDraft draft(String phone, String nationalId) {
        return new CustomerDraft("Phạm Ngọc Anh", nationalId, phone, LocalDate.of(2005, 11, 25), "", "");
    }

    static Customer customer(String uid, String phone, String nationalId, CustomerStatus status, KycStatus kyc) {
        return new Customer(uid, "0012345", "Phạm Ngọc Anh", nationalId, phone, LocalDate.of(2005, 11, 25), "", "",
                status, kyc, Instant.parse("2026-10-01T00:00:00Z"), "off-officer01");
    }

    static final class FakeCustomers implements CustomerRepository {
        final List<Customer> list = new ArrayList<>();
        final Map<String, String> passwords = new HashMap<>();
        int cif = 12_345;

        @NonNull
        @Override
        public LiveData<List<Customer>> customersLive() {
            return null;
        }

        @NonNull
        @Override
        public List<Customer> getCustomers() {
            return new ArrayList<>(list);
        }

        @Nullable
        @Override
        public Customer findByUid(@NonNull String uid) {
            for (Customer c : list) {
                if (c.getUid().equals(uid)) {
                    return c;
                }
            }
            return null;
        }

        @Nullable
        @Override
        public Customer findByPhone(@NonNull String phone) {
            for (Customer c : list) {
                if (c.getPhone().equals(phone)) {
                    return c;
                }
            }
            return null;
        }

        @Nullable
        @Override
        public Customer findByNationalId(@NonNull String nationalId) {
            for (Customer c : list) {
                if (c.getNationalId().equals(nationalId)) {
                    return c;
                }
            }
            return null;
        }

        @NonNull
        @Override
        public String nextCif() {
            cif++;
            return String.format("%07d", cif);
        }

        @Override
        public boolean unlock(@NonNull String uid) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).getUid().equals(uid)) {
                    list.set(i, list.get(i).withStatus(CustomerStatus.ACTIVE));
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean lock(@NonNull String uid) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).getUid().equals(uid)) {
                    list.set(i, list.get(i).withStatus(CustomerStatus.LOCKED));
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean updateContact(@NonNull String uid, @NonNull String phone, @NonNull String email,
                                     @NonNull String address) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).getUid().equals(uid)) {
                    list.set(i, list.get(i).withContact(phone, email, address));
                    return true;
                }
            }
            return false;
        }

        /** Audit đi kèm lần khách tự sửa (bản Firebase ghi cùng batch); {@code failOnOwnEdit} giả lập mất mạng. */
        final List<AuditLog> ownEditAudits = new ArrayList<>();
        boolean failOnOwnEdit;

        @Override
        public boolean updateOwnContact(@NonNull String uid, @NonNull String email, @NonNull String address,
                                        @NonNull AuditLog audit) {
            if (failOnOwnEdit) {
                throw new IllegalStateException("offline");
            }
            for (int i = 0; i < list.size(); i++) {
                Customer current = list.get(i);
                if (current.getUid().equals(uid)) {
                    list.set(i, current.withContact(current.getPhone(), email, address));
                    ownEditAudits.add(audit);
                    return true;
                }
            }
            return false;
        }

        @Override
        public void create(@NonNull Customer customer, @NonNull String tempPassword) {
            list.add(customer);
            passwords.put(customer.getUid(), tempPassword);
        }
    }

    static final class FakeKyc implements KycRepository {
        final Map<String, KycRecord> records = new HashMap<>();
        boolean failOnSave;
        boolean failOnFind;

        @Nullable
        @Override
        public KycRecord find(@NonNull String uid) {
            if (failOnFind) {
                throw new IllegalStateException("offline");
            }
            return records.get(uid);
        }

        @Override
        public void save(@NonNull KycRecord record) {
            if (failOnSave) {
                throw new IllegalStateException("offline");
            }
            records.put(record.getUid(), record);
        }

        @Override
        public void setEnrollmentOpen(@NonNull String uid, boolean open) {
            if (failOnSave) {
                throw new IllegalStateException("offline");
            }
            KycRecord current = records.get(uid);
            if (current == null) {
                throw new IllegalStateException("no kyc record");
            }
            records.put(uid, current.withEnrollmentOpen(open));
        }
    }

    static final class FakeAudit implements AuditLogRepository {
        final List<AuditLog> logs = new ArrayList<>();

        @Override
        public void append(@NonNull AuditLog log) {
            logs.add(0, log);
        }

        @NonNull
        @Override
        public List<AuditLog> getAll() {
            return new ArrayList<>(logs);
        }

        @NonNull
        @Override
        public LiveData<List<AuditLog>> logsLive() {
            return null;
        }
    }

    static final class FakeRates implements InterestRateRepository {
        final List<InterestRate> rates = new ArrayList<>();

        FakeRates() {
            Instant now = CLOCK.instant();
            rates.add(new InterestRate(0, 0.5, "system", now));
            rates.add(new InterestRate(1, 3.6, "system", now));
            rates.add(new InterestRate(3, 4.6, "system", now));
            rates.add(new InterestRate(6, 5.2, "system", now));
            rates.add(new InterestRate(12, 5.8, "system", now));
        }

        @NonNull
        @Override
        public LiveData<List<InterestRate>> ratesLive() {
            return null;
        }

        @NonNull
        @Override
        public List<InterestRate> getRates() {
            return new ArrayList<>(rates);
        }

        @Nullable
        @Override
        public InterestRate find(int termMonths) {
            for (InterestRate rate : rates) {
                if (rate.getTermMonths() == termMonths) {
                    return rate;
                }
            }
            return null;
        }

        @Override
        public boolean update(int termMonths, double annualRatePercent, @NonNull String updatedBy,
                              @NonNull Instant at) {
            for (int i = 0; i < rates.size(); i++) {
                if (rates.get(i).getTermMonths() == termMonths) {
                    rates.set(i, new InterestRate(termMonths, annualRatePercent, updatedBy, at));
                    return true;
                }
            }
            return false;
        }
    }

    /** Kho tài khoản giả đồng thời là sổ cái (như MockBankStore), để use case nạp tiền thật sự cộng số dư. */
    static final class FakeAccounts extends InMemoryTransferLedger implements AccountRepository {
        final Map<String, List<Installment>> installments = new HashMap<>();

        @NonNull
        @Override
        public LiveData<Resource<List<Account>>> getAccounts(@NonNull String ownerUid) {
            return null;
        }

        @NonNull
        @Override
        public LiveData<Resource<Account>> getAccount(@NonNull String accountNumber) {
            return null;
        }

        @NonNull
        @Override
        public LiveData<List<Account>> accountsLive() {
            return null;
        }

        @Nullable
        @Override
        public Account findAccountNow(@NonNull String accountNumber) {
            return findAccount(accountNumber);
        }

        @NonNull
        @Override
        public List<Account> getAllAccountsNow() {
            return getAccounts();
        }

        @NonNull
        @Override
        public List<Account> findAccountsByOwner(@NonNull String ownerUid) {
            List<Account> result = new ArrayList<>();
            for (Account account : getAccounts()) {
                if (account.getOwnerUid().equals(ownerUid)) {
                    result.add(account);
                }
            }
            return result;
        }

        @Override
        public boolean createAccount(@NonNull Account account) {
            return atomically(() -> {
                if (findAccount(account.getNumber()) != null) {
                    return false;
                }
                saveAccount(account);
                return true;
            });
        }

        @Override
        public boolean updateStatus(@NonNull String accountNumber, @NonNull AccountStatus status) {
            return atomically(() -> {
                Account account = findAccount(accountNumber);
                if (account == null) {
                    return false;
                }
                saveAccount(account.withStatus(status));
                return true;
            });
        }

        @Override
        public void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> list) {
            installments.put(accountNumber, new ArrayList<>(list));
            super.saveInstallments(accountNumber, list);
        }

        @NonNull
        @Override
        public LiveData<Resource<List<Installment>>> getInstallments(@NonNull String accountNumber) {
            return null;
        }
    }
}
