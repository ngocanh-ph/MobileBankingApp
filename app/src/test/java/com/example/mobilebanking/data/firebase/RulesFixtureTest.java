package com.example.mobilebanking.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.account.Recipient;
import com.example.mobilebanking.domain.model.account.SavingTerms;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.customer.KycStatus;
import com.example.mobilebanking.domain.model.customer.Role;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.loan.LoanTerms;
import com.example.mobilebanking.domain.model.loan.RepaymentFrequency;
import com.example.mobilebanking.domain.model.loan.RepaymentMethod;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.model.system.Policy;
import com.example.mobilebanking.domain.model.transaction.PaymentCommand;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferRequest;
import com.example.mobilebanking.domain.model.utility.Order;
import com.example.mobilebanking.domain.model.utility.OrderStatus;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.service.loan.LoanSchedulers;
import com.example.mobilebanking.domain.service.transaction.TransactionService;
import com.example.mobilebanking.domain.usecase.account.SettleMaturedSavingUseCase;
import com.example.mobilebanking.domain.usecase.account.UpdateLimitsUseCase;
import com.example.mobilebanking.domain.usecase.loan.LoanRepaymentUseCase;
import com.example.mobilebanking.domain.usecase.transaction.TransferUseCase;
import com.example.mobilebanking.domain.usecase.transaction.WithdrawUseCase;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Xuất các lần ghi THẬT mà sổ cái sinh ra cho từng nghiệp vụ (document giao dịch, số dư, audit, thông báo...) ra
 * {@code firebase/rules-test/fixtures/ledger-scenarios.json}. Test Security Rules bằng Emulator (firebase/rules-test) phát
 * lại đúng các lần ghi này nên Rules luôn được kiểm trên dữ liệu thật của app, không phải dữ liệu viết tay. File là
 * "golden": test này so sánh với file đã commit và FAIL nếu lệch; cập nhật bằng cách chạy với biến môi trường
 * {@code UPDATE_RULES_FIXTURES=1}.
 */
public class RulesFixtureTest {

    private static final Instant NOW = Instant.parse("2026-10-14T03:00:00Z"); // 10:00 ngày 14/10/2026 giờ VN
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Policy POLICY = Policy.simulatedDefault();

    static final String FROM = "3344345334";
    static final String SMALL = "7788120944";
    static final String TO = "1122334455";
    static final String SAVING = "5566001122";
    static final String LOAN = "9900112233";

    private static final Recipient INTERNAL = new Recipient("MAV", "MAV Bank", TO, "Trần Minh Khoa");
    private static final Recipient EXTERNAL = new Recipient("VCB", "Vietcombank", "998877665544", "Lê Thu Hà");

    /** Một kịch bản: trạng thái trước, người thực hiện và các lần ghi sinh ra. */
    private static final class Scenario {
        final String name;
        final String actor;
        final Map<String, Map<String, Object>> pre;
        final List<InMemoryDocRunner.Write> writes;

        Scenario(String name, String actor, Map<String, Map<String, Object>> pre,
                 List<InMemoryDocRunner.Write> writes) {
            this.name = name;
            this.actor = actor;
            this.pre = pre;
            this.writes = writes;
        }
    }

    private final List<Scenario> scenarios = new ArrayList<>();

    // ---- Dựng trạng thái ban đầu ----

    private static Customer customer(String uid, String phone) {
        return new Customer(uid, "0012345", "Khách " + uid, "07920100" + phone.substring(6), phone,
                LocalDate.of(2000, 1, 1), "", "", CustomerStatus.ACTIVE, KycStatus.ENROLLED, NOW, "off");
    }

    private static InMemoryDocRunner base() {
        InMemoryDocRunner runner = new InMemoryDocRunner();
        runner.put("users/off", FirestoreMappers.officerDoc("Trần Minh Quân", "officer01", NOW));
        runner.put("users/u1", FirestoreMappers.customerDoc(customer("u1", "0901234567"), false));
        runner.put("users/u2", FirestoreMappers.customerDoc(customer("u2", "0912345678"), false));
        runner.put("policy/main", FirestoreMappers.policyDoc(POLICY));
        put(runner, Account.checking(FROM, "u1", "Thanh toán chính", 150_000_000L));
        put(runner, Account.checking(SMALL, "u1", "Thanh toán phụ", 50_000_000L, AccountStatus.ACTIVE,
                10_000_000L, 10_000_000L, 0L, null));
        put(runner, Account.checking(TO, "u2", "Thanh toán chính", 8_000_000L));
        return runner;
    }

    private static void put(InMemoryDocRunner runner, Account account) {
        runner.put("accounts/" + account.getNumber(), FirestoreMappers.accountDoc(account, NOW));
    }

    private static void putSaving(InMemoryDocRunner runner, LocalDate start, long principal) {
        put(runner, Account.saving(SAVING, "u1", "Tiết kiệm 6 tháng", principal, 5.2, 6, start.plusMonths(6),
                new SavingTerms(start, FROM, principal, false)));
    }

    private static List<Installment> putLoan(InMemoryDocRunner runner, LocalDate firstDue) {
        LoanTerms terms = new LoanTerms(850_000_000L, 8.5, 20, RepaymentMethod.REDUCING_BALANCE,
                RepaymentFrequency.MONTHLY, firstDue.minusMonths(1));
        List<Installment> schedule = LoanSchedulers.generate(terms);
        Installment first = schedule.get(0);
        put(runner, Account.mortgage(LOAN, "u1", "Vay thế chấp", terms, FROM, first.getDueDate(), first.getTotal()));
        for (Installment installment : schedule.subList(0, 6)) {
            runner.put("accounts/" + LOAN + "/installments/" + installment.getNo(),
                    FirestoreMappers.installmentDoc(installment));
        }
        return schedule;
    }

    private static final class Env {
        final InMemoryDocRunner runner;
        final FirestoreTransferLedger ledger;
        final TransactionService service;
        final DocAccountRepository accounts;

        Env(InMemoryDocRunner runner, String actorUid, Role role) {
            this.runner = runner;
            User actor = new User(actorUid, "Người dùng " + actorUid, null, role, null);
            this.ledger = new FirestoreTransferLedger(runner, CLOCK, () -> actor, () -> "device-1");
            this.service = new TransactionService(ledger, CLOCK, new TransferLimitRule(POLICY));
            this.accounts = new DocAccountRepository(runner);
        }

        TransferUseCase transfers() {
            return new TransferUseCase(ledger, service, CLOCK, () -> false);
        }
    }

    private void scenario(String name, String actorUid, Role role, InMemoryDocRunner runner,
                          Consumer<Env> operation) {
        Map<String, Map<String, Object>> pre = runner.snapshot();
        operation.accept(new Env(runner, actorUid, role));
        List<InMemoryDocRunner.Write> writes = new ArrayList<>(runner.lastWrites);
        assertFalse("Kịch bản " + name + " không ghi gì", writes.isEmpty());
        scenarios.add(new Scenario(name, actorUid, pre, writes));
    }

    private static TransferRequest transfer(String txnId, String from, Recipient to, long amount, boolean face) {
        return new TransferRequest(txnId, "u1", "PHAM NGOC ANH", from, to, amount, "Tien an trua", true, face,
                false);
    }

    // ---- Các kịch bản ----

    private void buildScenarios() {
        scenario("internalTransfer", "u1", Role.CUSTOMER, base(), env -> assertTrue(
                env.transfers().execute(transfer("t-int", FROM, INTERNAL, 2_000_000L, false), POLICY).isSuccess()));

        scenario("externalTransfer", "u1", Role.CUSTOMER, base(), env -> assertTrue(
                env.transfers().execute(transfer("t-ext", FROM, EXTERNAL, 5_000_000L, false), POLICY).isSuccess()));

        scenario("externalTransferBigTier", "u1", Role.CUSTOMER, base(), env -> assertTrue(
                env.transfers().execute(transfer("t-big", FROM, EXTERNAL, 15_000_000L, true), POLICY).isSuccess()));

        scenario("failedTransfer", "u1", Role.CUSTOMER, base(), env -> assertFalse(
                env.transfers().execute(transfer("t-fail", SMALL, INTERNAL, 60_000_000L, false), POLICY)
                        .isSuccess()));

        InMemoryDocRunner nextDay = base();
        put(nextDay, Account.checking(SMALL, "u1", "Thanh toán phụ", 50_000_000L, AccountStatus.ACTIVE, 10_000_000L,
                10_000_000L, 6_000_000L, LocalDate.of(2026, 10, 13)));
        scenario("dailyLimitResetsNextDay", "u1", Role.CUSTOMER, nextDay, env -> assertTrue(
                env.transfers().execute(transfer("t-d1", SMALL, INTERNAL, 6_000_000L, false), POLICY).isSuccess()));

        InMemoryDocRunner sameDay = base();
        put(sameDay, Account.checking(SMALL, "u1", "Thanh toán phụ", 50_000_000L, AccountStatus.ACTIVE, 10_000_000L,
                10_000_000L, 4_000_000L, LocalDate.of(2026, 10, 14)));
        scenario("dailyLimitAccumulatesSameDay", "u1", Role.CUSTOMER, sameDay, env -> assertTrue(
                env.transfers().execute(transfer("t-d2", SMALL, INTERNAL, 5_000_000L, false), POLICY).isSuccess()));

        scenario("depositViaGateway", "u1", Role.CUSTOMER, base(), env -> env.service.deposit("dep-gw", FROM,
                1_000_000L, "Nạp tiền qua VNPay", AuthMethod.GATEWAY));

        scenario("depositByOfficer", "off", Role.OFFICER, base(), env -> env.service.deposit("init-" + TO, TO,
                5_000_000L, "Nạp ban đầu", AuthMethod.OFFICER));

        InMemoryDocRunner newSaving = base();
        put(newSaving, Account.saving(SAVING, "u1", "Tiết kiệm 6 tháng", 0, 5.2, 6, LocalDate.of(2027, 4, 14)));
        scenario("depositIntoSavingByOfficer", "off", Role.OFFICER, newSaving, env -> env.service.deposit(
                "init-" + SAVING, SAVING, 50_000_000L, "Nạp ban đầu", AuthMethod.OFFICER));

        scenario("withdrawByOfficer", "off", Role.OFFICER, base(), env -> assertEquals(
                Transaction.Status.SUCCESS, env.service.withdraw("wd-1", TO, 3_000_000L, "Rút tiền mặt",
                        AuthMethod.OFFICER).getStatus()));

        // Khối 13B: khách tự rút tiền mặt (mô phỏng ATM hoặc quầy); trên ngưỡng quét mặt thì kèm OTP_FACE
        scenario("withdrawByCustomer", "u1", Role.CUSTOMER, base(), env -> assertTrue(
                new WithdrawUseCase(env.ledger, env.service, CLOCK).execute(
                        new WithdrawUseCase.Request("wd-c1", "u1", FROM, 2_000_000L, "Rút chi tiêu", true, false,
                                false), POLICY).isSuccess()));

        scenario("withdrawByCustomerWithFace", "u1", Role.CUSTOMER, base(), env -> assertTrue(
                new WithdrawUseCase(env.ledger, env.service, CLOCK).execute(
                        new WithdrawUseCase.Request("wd-c2", "u1", FROM, 12_000_000L, "", true, true, false), POLICY)
                        .isSuccess()));

        scenario("failedWithdrawByCustomer", "u1", Role.CUSTOMER, base(), env -> assertFalse(
                new WithdrawUseCase(env.ledger, env.service, CLOCK).execute(
                        new WithdrawUseCase.Request("wd-c3", "u1", SMALL, 12_000_000L, "", true, true, false), POLICY)
                        .isSuccess()));

        scenario("billPaymentWithOrder", "u1", Role.CUSTOMER, base(), env -> env.ledger.atomically(() -> {
            PaymentCommand command = new PaymentCommand("bill-1", "u1", FROM, 842_000L, 0L,
                    Transaction.Type.BILL_PAYMENT, "Tiền điện EVN", "ord-bill-1", AuthMethod.OTP);
            assertTrue(env.service.pay(command, () -> "ok").isSuccess());
            env.ledger.writeDocument("orders/ord-bill-1", FirestoreOrderRepository.toDoc(new Order("ord-bill-1",
                    ServiceType.ELECTRICITY, "EVN", "u1", Collections.singletonMap("customerCode", "PE0123"),
                    842_000L, "bill-1", OrderStatus.SUCCESS, null, NOW)));
            return null;
        }));

        InMemoryDocRunner loan = base();
        putLoan(loan, LocalDate.of(2026, 11, 15));
        scenario("loanRepayment", "u1", Role.CUSTOMER, loan, env -> assertTrue(new LoanRepaymentUseCase(env.ledger,
                env.accounts, env.service, CLOCK).execute(
                new LoanRepaymentUseCase.Request("loan-1", "u1", LOAN, 1, true, false, false), POLICY).isSuccess()));

        InMemoryDocRunner matured = base();
        putSaving(matured, LocalDate.of(2026, 4, 14), 50_000_000L);
        scenario("savingMaturity", "u1", Role.CUSTOMER, matured, env -> assertEquals(1,
                settleUseCase(env).settleMatured("u1").size()));

        InMemoryDocRunner early = base();
        putSaving(early, LocalDate.of(2026, 7, 14), 50_000_000L);
        scenario("savingEarlySettlement", "u1", Role.CUSTOMER, early, env -> assertTrue(
                settleUseCase(env).settleEarly("u1", SAVING, POLICY, true).isSuccess()));

        InMemoryDocRunner partial = base();
        putSaving(partial, LocalDate.of(2026, 7, 14), 50_000_000L);
        scenario("savingPartialWithdrawal", "u1", Role.CUSTOMER, partial, env -> assertTrue(
                settleUseCase(env).withdrawPartial("wdp-1", "u1", SAVING, 20_000_000L, POLICY, true).isSuccess()));

        InMemoryDocRunner overdue = base();
        putLoan(overdue, LocalDate.of(2026, 9, 14)); // kỳ 1 đã quá hạn một tháng
        scenario("loanOverdueRefresh", "u1", Role.CUSTOMER, overdue, env -> assertTrue(new LoanRepaymentUseCase(
                env.ledger, env.accounts, env.service, CLOCK).refreshStatuses("u1") > 0));

        scenario("updateLimits", "u1", Role.CUSTOMER, base(), env -> assertTrue(new UpdateLimitsUseCase(env.ledger,
                new NoAudit(), CLOCK).execute("u1", FROM, 2_000_000L, 10_000_000L, POLICY, true).isSuccess()));
    }

    private static SettleMaturedSavingUseCase settleUseCase(Env env) {
        return new SettleMaturedSavingUseCase(env.ledger, env.accounts, env.service, new FixedRates(), CLOCK);
    }

    private static final class NoAudit implements AuditLogRepository {
        @Override
        public void append(@NonNull AuditLog log) {
        }

        @NonNull
        @Override
        public List<AuditLog> getAll() {
            return Collections.emptyList();
        }

        @NonNull
        @Override
        public LiveData<List<AuditLog>> logsLive() {
            return null;
        }
    }

    private static final class FixedRates implements InterestRateRepository {
        private final List<InterestRate> rates = new ArrayList<>();

        FixedRates() {
            rates.add(new InterestRate(0, 0.5, "system", NOW));
            rates.add(new InterestRate(6, 5.2, "system", NOW));
        }

        @NonNull
        @Override
        public LiveData<List<InterestRate>> ratesLive() {
            return null;
        }

        @NonNull
        @Override
        public List<InterestRate> getRates() {
            return rates;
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
            return false;
        }
    }

    // ---- Xuất JSON (khóa sắp tăng dần để file ổn định) ----

    private static void write(StringBuilder out, Object value, int indent) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof String) {
            out.append('"').append(escape((String) value)).append('"');
        } else if (value instanceof Timestamp) {
            out.append("{\"$ts\": ").append(((Timestamp) value).toDate().getTime()).append('}');
        } else if (value instanceof Map) {
            Map<String, Object> sorted = new TreeMap<>();
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
                sorted.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            if (sorted.isEmpty()) {
                out.append("{}");
                return;
            }
            out.append("{\n");
            int count = 0;
            for (Map.Entry<String, Object> entry : sorted.entrySet()) {
                pad(out, indent + 1);
                out.append('"').append(escape(entry.getKey())).append("\": ");
                write(out, entry.getValue(), indent + 1);
                out.append(++count < sorted.size() ? ",\n" : "\n");
            }
            pad(out, indent);
            out.append('}');
        } else if (value instanceof List) {
            List<?> list = (List<?>) value;
            if (list.isEmpty()) {
                out.append("[]");
                return;
            }
            out.append("[\n");
            for (int i = 0; i < list.size(); i++) {
                pad(out, indent + 1);
                write(out, list.get(i), indent + 1);
                out.append(i + 1 < list.size() ? ",\n" : "\n");
            }
            pad(out, indent);
            out.append(']');
        } else {
            out.append(value);
        }
    }

    private static void pad(StringBuilder out, int indent) {
        for (int i = 0; i < indent; i++) {
            out.append("  ");
        }
    }

    private static String escape(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c == '\n') {
                out.append("\\n");
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private String render() {
        List<Object> list = new ArrayList<>();
        for (Scenario scenario : scenarios) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", scenario.name);
            item.put("actor", scenario.actor);
            item.put("baseMillis", NOW.toEpochMilli());
            item.put("pre", scenario.pre);
            List<Object> writes = new ArrayList<>();
            for (InMemoryDocRunner.Write w : scenario.writes) {
                Map<String, Object> write = new LinkedHashMap<>();
                write.put("op", w.op);
                write.put("path", w.path);
                write.put("data", w.data);
                writes.add(write);
            }
            item.put("writes", writes);
            list.add(item);
        }
        StringBuilder out = new StringBuilder();
        write(out, Collections.singletonMap("scenarios", list), 0);
        return out.append('\n').toString();
    }

    @Test
    public void ledgerWritesMatchTheCommittedRulesFixture() throws IOException {
        buildScenarios();
        String generated = render();
        File file = new File(System.getProperty("user.dir"), "../firebase/rules-test/fixtures/ledger-scenarios.json")
                .getCanonicalFile();
        if (System.getenv("UPDATE_RULES_FIXTURES") != null) {
            Files.createDirectories(file.getParentFile().toPath());
            Files.write(file.toPath(), generated.getBytes(StandardCharsets.UTF_8));
            return;
        }
        assertTrue("Thiếu " + file + ": chạy lại với UPDATE_RULES_FIXTURES=1", file.exists());
        String committed = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)
                .replace("\r\n", "\n");
        assertEquals("Lần ghi của sổ cái đã đổi so với " + file.getName()
                + ". Chạy lại với UPDATE_RULES_FIXTURES=1 rồi chạy npm test ở firebase/rules-test", committed,
                generated);
    }
}
