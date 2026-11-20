package com.example.mobilebanking.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.customer.Role;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.loan.InstallmentStatus;
import com.example.mobilebanking.domain.model.system.AuditAction;
import com.example.mobilebanking.domain.model.system.AuditLog;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferResult;
import com.example.mobilebanking.domain.repository.TransferLedger;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Sổ cái trên Firestore: MỘT pipeline giao dịch cho mọi dòng tiền (Architecture mục 4, bước 5). {@link #atomically} chạy
 * công việc trong {@code runTransaction}; trong đó mọi đọc đi thẳng tới Firestore (kèm đọc-lại-điều-vừa-ghi), còn mọi ghi
 * được gom lại và chỉ đẩy xuống ở cuối khối, sau khi mọi lần đọc đã xong (Firestore cấm đọc sau khi ghi).
 *
 * <p>Cuối khối, các dòng giao dịch cùng txnId gộp thành MỘT document {@code transactions/{txnId}} (B4), số dư các tài
 * khoản đổi được ghi kèm {@code lastTxnId} trỏ về document đó, cùng mã tham chiếu duy nhất {@code refCodes/{mã}}, audit log
 * {@code auditLogs/txn-{txnId}} và thông báo cho người nhận, tất cả trong cùng giao dịch. Security Rules v2 dùng
 * {@code getAfter()} đối chiếu các document này với nhau (xem firestore.rules).
 *
 * <p>Idempotent theo txnId: use case đọc {@code findResult/findTransaction} đầu khối và trả kết quả cũ nếu đã có; sổ cái
 * từ chối ghi đè document giao dịch đã tồn tại. Khối nguyên tử cho phép lồng (dùng chung phiên của khối ngoài). Hàm đọc/ghi
 * gọi ngoài khối: đọc đi thẳng tới Firestore, ghi tự bọc trong một khối riêng.
 */
public class FirestoreTransferLedger implements TransferLedger {

    private static final String ACCOUNTS = FirestoreMappers.ACCOUNTS;
    private static final String REF_CODES = "refCodes";
    private static final int REF_CODE_ATTEMPTS = 50;
    private static final long REF_CODE_RANGE = 1_000_000L;

    /** Trường thay đổi nào ở account là "tiền": phải kèm lastTxnId trỏ tới giao dịch hợp lệ (Rules v2). */
    private static final String[] MONEY_FIELDS = {"balance", "principal", "outstanding", "dailyUsed", "dailyDate",
            "settled"};

    private final DocRunner runner;
    private final Clock clock;
    private final Supplier<User> actor;
    private final Supplier<String> deviceId;
    private final ThreadLocal<Session> current = new ThreadLocal<>();

    /**
     * @param actor    người đang thao tác (ghi vào audit và participantUids); null thì dùng uid "unknown"
     * @param deviceId mã thiết bị hiện tại, ghi vào document giao dịch
     */
    public FirestoreTransferLedger(@NonNull DocRunner runner, @NonNull Clock clock, @NonNull Supplier<User> actor,
                                   @NonNull Supplier<String> deviceId) {
        this.runner = runner;
        this.clock = clock;
        this.actor = actor;
        this.deviceId = deviceId;
    }

    // ---- Khối nguyên tử ----

    @Override
    public <T> T atomically(@NonNull Supplier<T> work) {
        if (current.get() != null) {
            return work.get();
        }
        return runner.run(store -> {
            Session session = new Session(store);
            current.set(session);
            try {
                T result = work.get();
                session.flush();
                return result;
            } finally {
                current.remove();
            }
        });
    }

    // ---- Kết quả, giao dịch ----

    @Nullable
    @Override
    public TransferResult findResult(@NonNull String txnId) {
        Map<String, Object> doc = readDocument(TransactionDocs.COLLECTION + "/" + txnId);
        return doc == null ? null : TransactionDocs.result(txnId, doc);
    }

    @Override
    public void saveResult(@NonNull TransferResult result) {
        Session session = current.get();
        if (session != null) {
            session.results.put(result.getTxnId(), result);
        }
        // Ngoài khối: không có gì để ghi. Kết quả thất bại không có tài khoản nguồn hợp lệ cũng không để lại dấu vết.
    }

    @Nullable
    @Override
    public Transaction findTransaction(@NonNull String id) {
        Session session = current.get();
        if (session != null) {
            for (Transaction line : session.lines) {
                if (line.getId().equals(id)) {
                    return line;
                }
            }
        }
        String txnId = TransactionDocs.txnIdOf(id);
        Map<String, Object> doc = readDocument(TransactionDocs.COLLECTION + "/" + txnId);
        if (doc == null) {
            return null;
        }
        for (Transaction line : TransactionDocs.lines(txnId, doc)) {
            if (line.getId().equals(id)) {
                return line;
            }
        }
        return null;
    }

    @Override
    public void addTransaction(@NonNull Transaction transaction) {
        inSession(session -> session.lines.add(transaction));
    }

    // ---- Tài khoản ----

    @Nullable
    @Override
    public Account findAccount(@NonNull String accountNumber) {
        Session session = current.get();
        if (session != null) {
            Account saved = session.savedAccounts.get(accountNumber);
            if (saved != null) {
                return saved;
            }
        }
        Map<String, Object> doc = readDocument(ACCOUNTS + "/" + accountNumber);
        return doc == null ? null : FirestoreMappers.account(accountNumber, doc);
    }

    @Override
    public void saveAccount(@NonNull Account account) {
        inSession(session -> session.savedAccounts.put(account.getNumber(), account));
    }

    // ---- Thông báo ----

    @Override
    public void addNotification(@NonNull String ownerUid, @NonNull Notification notification) {
        inSession(session -> session.notifications.add(new Object[]{ownerUid, notification}));
    }

    @Override
    public boolean hasNotification(@NonNull String ownerUid, @NonNull String notificationId) {
        Session session = current.get();
        if (session != null) {
            for (Object[] pending : session.notifications) {
                if (pending[0].equals(ownerUid) && ((Notification) pending[1]).getId().equals(notificationId)) {
                    return true;
                }
            }
        }
        return readDocument(notificationPath(ownerUid, notificationId)) != null;
    }

    // ---- Lịch trả nợ ----

    @NonNull
    @Override
    public List<Installment> findInstallments(@NonNull String accountNumber) {
        Session session = current.get();
        if (session != null) {
            List<Installment> saved = session.savedInstallments.get(accountNumber);
            if (saved != null) {
                return new ArrayList<>(saved);
            }
        }
        List<Installment> loaded = new ArrayList<>();
        for (DocRunner.Entry entry : runner.list(installmentsPath(accountNumber))) {
            Installment installment = FirestoreMappers.installment(entry.data);
            if (installment != null) {
                loaded.add(installment);
            }
        }
        Collections.sort(loaded, (a, b) -> Integer.compare(a.getNo(), b.getNo()));
        if (session != null) {
            session.loadedInstallments.put(accountNumber, new ArrayList<>(loaded));
        }
        return loaded;
    }

    @Override
    public void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> schedule) {
        inSession(session -> session.savedInstallments.put(accountNumber, new ArrayList<>(schedule)));
    }

    // ---- Mã tham chiếu ----

    @Override
    public int nextRefSequence(@NonNull LocalDate day) {
        throw new UnsupportedOperationException("Sổ cái Firestore cấp mã tham chiếu theo txnId: dùng newRefCode");
    }

    /**
     * MAVyyyyMMdd + 6 chữ số suy ra từ txnId, và đăng ký {@code refCodes/{mã}} trong cùng giao dịch để KHÔNG BAO GIỜ
     * trùng: gặp mã đã có của giao dịch khác thì băm lại với muối khác. Không dùng bộ đếm chung nên các giao dịch không
     * tranh nhau một document.
     */
    @NonNull
    @Override
    public String newRefCode(@NonNull LocalDate day, @NonNull String txnId) {
        Session session = current.get();
        if (session == null) {
            return atomically(() -> newRefCode(day, txnId));
        }
        String prefix = "MAV" + DateTimeFormatter.BASIC_ISO_DATE.format(day);
        for (int salt = 0; salt < REF_CODE_ATTEMPTS; salt++) {
            String code = prefix + String.format(Locale.ROOT, "%06d", digest(txnId, salt) % REF_CODE_RANGE);
            String owner = session.reservedRefCodes.get(code);
            if (owner != null) {
                if (owner.equals(txnId)) {
                    return code;
                }
                continue;
            }
            Map<String, Object> registered = session.read(REF_CODES + "/" + code);
            if (registered == null || txnId.equals(registered.get("txnId"))) {
                session.reservedRefCodes.put(code, txnId);
                return code;
            }
        }
        throw new IllegalStateException("Không cấp được mã tham chiếu duy nhất cho " + txnId);
    }

    private static long digest(@NonNull String txnId, int salt) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest((txnId + ":" + salt).getBytes(StandardCharsets.UTF_8));
            long value = 0;
            for (int i = 0; i < 6; i++) {
                value = (value << 8) | (hash[i] & 0xFF);
            }
            return value;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---- Document tùy ý (đơn hàng...) dùng chung phiên giao dịch ----

    /** Đọc một document: trong khối nguyên tử thì đọc theo giao dịch (thấy cả điều vừa ghi), ngoài khối thì đọc thẳng. */
    @Nullable
    public Map<String, Object> readDocument(@NonNull String path) {
        Session session = current.get();
        return session != null ? session.read(path) : runner.read(path);
    }

    /** Ghi cả document cùng giao dịch hiện tại (tự bọc một khối riêng nếu gọi ngoài khối). */
    public void writeDocument(@NonNull String path, @NonNull Map<String, Object> data) {
        inSession(session -> session.documents.put(path, data));
    }

    /** Đọc cả collection ngoài giao dịch. */
    @NonNull
    public List<DocRunner.Entry> listDocuments(@NonNull String collectionPath) {
        return runner.list(collectionPath);
    }

    // ---- Nội bộ ----

    private void inSession(@NonNull java.util.function.Consumer<Session> action) {
        Session session = current.get();
        if (session != null) {
            action.accept(session);
            return;
        }
        atomically(() -> {
            action.accept(Objects.requireNonNull(current.get()));
            return null;
        });
    }

    @NonNull
    private static String installmentsPath(@NonNull String accountNumber) {
        return ACCOUNTS + "/" + accountNumber + "/" + FirestoreMappers.INSTALLMENTS;
    }

    @NonNull
    private static String notificationPath(@NonNull String ownerUid, @NonNull String notificationId) {
        return FirestoreMappers.USERS + "/" + ownerUid + "/" + FirestoreMappers.NOTIFICATIONS + "/" + notificationId;
    }

    private static boolean same(@Nullable Object a, @Nullable Object b) {
        if (a instanceof Number && b instanceof Number) {
            return ((Number) a).doubleValue() == ((Number) b).doubleValue();
        }
        return Objects.equals(a, b);
    }

    /** Trạng thái của MỘT lần chạy khối nguyên tử (một lần thử của giao dịch Firestore). */
    private final class Session {
        final DocStore store;
        final Map<String, Map<String, Object>> reads = new HashMap<>();
        final Map<String, Map<String, Object>> documents = new LinkedHashMap<>();
        final Map<String, Account> savedAccounts = new LinkedHashMap<>();
        final List<Transaction> lines = new ArrayList<>();
        final Map<String, TransferResult> results = new HashMap<>();
        final List<Object[]> notifications = new ArrayList<>();
        final Map<String, List<Installment>> loadedInstallments = new HashMap<>();
        final Map<String, List<Installment>> savedInstallments = new LinkedHashMap<>();
        final Map<String, String> reservedRefCodes = new LinkedHashMap<>();

        Session(DocStore store) {
            this.store = store;
        }

        @Nullable
        Map<String, Object> read(String path) {
            if (documents.containsKey(path)) {
                return documents.get(path);
            }
            if (!reads.containsKey(path)) {
                reads.put(path, store.get(path));
            }
            return reads.get(path);
        }

        /** Đẩy mọi thay đổi gom được xuống Firestore. Không đọc gì sau khi bắt đầu ghi. */
        void flush() {
            Instant now = clock.instant();
            User user = actor.get();
            String actorUid = user == null ? "unknown" : user.getId();
            Role actorRole = user == null ? Role.CUSTOMER : user.getRole();

            // 1. Gom dòng theo txnId; từ chối ghi đè giao dịch đã tồn tại
            Map<String, List<Transaction>> groups = new LinkedHashMap<>();
            for (Transaction line : lines) {
                groups.computeIfAbsent(line.getTxnId(), k -> new ArrayList<>()).add(line);
            }
            for (String txnId : groups.keySet()) {
                if (read(TransactionDocs.COLLECTION + "/" + txnId) != null) {
                    throw new IllegalStateException("Giao dịch đã tồn tại, không ghi đè: " + txnId);
                }
            }

            // 2. Chủ sở hữu của mọi tài khoản có dòng giao dịch (đọc xong trước khi ghi)
            Map<String, String> owners = new HashMap<>();
            for (Transaction line : lines) {
                String number = line.getAccountNumber();
                if (owners.containsKey(number)) {
                    continue;
                }
                Account saved = savedAccounts.get(number);
                if (saved != null) {
                    owners.put(number, saved.getOwnerUid());
                } else {
                    Map<String, Object> raw = read(ACCOUNTS + "/" + number);
                    if (raw != null) {
                        owners.put(number, FirestoreMappers.str(raw, "ownerUid"));
                    }
                }
            }

            // 3. Tài khoản đổi gì so với lúc đọc
            Map<String, Map<String, Object>> accountDiffs = new LinkedHashMap<>();
            Map<String, Boolean> accountIsNew = new HashMap<>();
            Map<String, Map<String, Object>> newDirectory = new HashMap<>();
            for (Account account : savedAccounts.values()) {
                String path = ACCOUNTS + "/" + account.getNumber();
                Map<String, Object> raw = read(path);
                Map<String, Object> wanted = FirestoreMappers.accountDoc(account, now);
                if (raw == null) {
                    accountDiffs.put(account.getNumber(), wanted);
                    accountIsNew.put(account.getNumber(), true);
                    // Tài khoản mới (khách tự mở sổ tiết kiệm): đọc hồ sơ chủ để ghi accountDirectory cùng giao dịch
                    Map<String, Object> ownerDoc = read(FirestoreMappers.USERS + "/" + account.getOwnerUid());
                    newDirectory.put(account.getNumber(), FirestoreMappers.directoryDoc(
                            FirebaseAccountRepository.directoryNameOf(ownerDoc), account.getType(),
                            account.getStatus(), "MAV"));
                    continue;
                }
                wanted.remove("openedAt");
                Map<String, Object> diff = new LinkedHashMap<>();
                for (Map.Entry<String, Object> field : wanted.entrySet()) {
                    if (!same(raw.get(field.getKey()), field.getValue())) {
                        diff.put(field.getKey(), field.getValue());
                    }
                }
                if (!diff.isEmpty()) {
                    accountDiffs.put(account.getNumber(), diff);
                }
            }

            // 4. Gắn tài khoản đổi tiền với giao dịch; sổ tiết kiệm/khoản vay đổi theo là "relatedAccount"
            Map<String, String> linkedTxn = new HashMap<>();
            Map<String, String> relatedOf = new HashMap<>();
            String firstTxn = groups.isEmpty() ? null : groups.keySet().iterator().next();
            for (Map.Entry<String, Map<String, Object>> change : accountDiffs.entrySet()) {
                if (!touchesMoney(change.getValue()) || firstTxn == null) {
                    continue;
                }
                String txnId = firstTxn;
                boolean primary = false;
                for (Map.Entry<String, List<Transaction>> group : groups.entrySet()) {
                    for (Transaction line : group.getValue()) {
                        if (line.getAccountNumber().equals(change.getKey())) {
                            txnId = group.getKey();
                            primary = true;
                        }
                    }
                }
                linkedTxn.put(change.getKey(), txnId);
                if (!primary && !relatedOf.containsKey(txnId)) {
                    relatedOf.put(txnId, change.getKey());
                }
            }

            // 5. Ghi (từ đây không được đọc nữa)
            for (Map.Entry<String, List<Transaction>> group : groups.entrySet()) {
                String txnId = group.getKey();
                Map<String, Object> doc = TransactionDocs.toDoc(group.getValue(), results.get(txnId), owners,
                        actorUid, deviceId.get(), relatedOf.get(txnId));
                store.set(TransactionDocs.COLLECTION + "/" + txnId, doc);
                for (Map.Entry<String, String> code : reservedRefCodes.entrySet()) {
                    if (code.getValue().equals(txnId)) {
                        store.set(REF_CODES + "/" + code.getKey(), Collections.<String, Object>singletonMap("txnId", txnId));
                    }
                }
                if (Transaction.Status.SUCCESS.name().equals(doc.get("status"))) {
                    store.set(FirestoreMappers.AUDIT_LOGS + "/txn-" + txnId,
                            auditDoc(txnId, doc, actorUid, actorRole, now));
                }
            }
            for (Map.Entry<String, Map<String, Object>> change : accountDiffs.entrySet()) {
                String path = ACCOUNTS + "/" + change.getKey();
                Map<String, Object> data = new LinkedHashMap<>(change.getValue());
                String link = linkedTxn.get(change.getKey());
                if (link != null) {
                    data.put("lastTxnId", link);
                }
                if (accountIsNew.containsKey(change.getKey())) {
                    store.set(path, data);
                    store.set(FirestoreMappers.ACCOUNT_DIRECTORY + "/" + change.getKey(),
                            newDirectory.get(change.getKey()));
                } else {
                    store.update(path, data);
                }
            }
            for (Map.Entry<String, List<Installment>> saved : savedInstallments.entrySet()) {
                writeInstallments(saved.getKey(), saved.getValue(), firstTxn);
            }
            for (Object[] pending : notifications) {
                Notification notification = (Notification) pending[1];
                store.set(notificationPath((String) pending[0], notification.getId()),
                        FirestoreMappers.notificationDoc(notification));
            }
            for (Map.Entry<String, Map<String, Object>> document : documents.entrySet()) {
                store.set(document.getKey(), document.getValue());
            }
        }

        private void writeInstallments(String accountNumber, List<Installment> saved, @Nullable String paidBy) {
            List<Installment> baseline = loadedInstallments.get(accountNumber);
            Map<Integer, Installment> before = new HashMap<>();
            if (baseline != null) {
                for (Installment installment : baseline) {
                    before.put(installment.getNo(), installment);
                }
            }
            for (Installment installment : saved) {
                String path = installmentsPath(accountNumber) + "/" + installment.getNo();
                Installment old = before.get(installment.getNo());
                if (old == null) {
                    store.set(path, FirestoreMappers.installmentDoc(installment));
                } else if (old.getStatus() != installment.getStatus()) {
                    Map<String, Object> change = new LinkedHashMap<>();
                    change.put("status", installment.getStatus().name());
                    if (installment.getStatus() == InstallmentStatus.PAID && paidBy != null) {
                        change.put("paidTxnId", paidBy);
                    }
                    store.update(path, change);
                }
            }
        }
    }

    private static boolean touchesMoney(@NonNull Map<String, Object> diff) {
        for (String field : MONEY_FIELDS) {
            if (diff.containsKey(field)) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    private static Map<String, Object> auditDoc(@NonNull String txnId, @NonNull Map<String, Object> txn,
                                                @NonNull String actorUid, @NonNull Role actorRole,
                                                @NonNull Instant at) {
        String type = String.valueOf(txn.get("type"));
        AuditAction action = type.startsWith("TRANSFER") ? AuditAction.TRANSFER : AuditAction.TRANSACTION;
        Map<String, String> after = new LinkedHashMap<>();
        after.put("type", type);
        after.put("amount", String.valueOf(txn.get("amount")));
        after.put("fee", String.valueOf(txn.get("fee")));
        after.put("fromAccount", String.valueOf(txn.get("fromAccount")));
        after.put("toAccount", String.valueOf(txn.get("toAccount")));
        after.put("refCode", String.valueOf(txn.get("refCode")));
        AuditLog log = new AuditLog("txn-" + txnId, actorUid, action, txnId,
                Collections.<String, String>emptyMap(), after, at);
        Map<String, Object> doc = FirestoreMappers.auditDoc(log, String.valueOf(txn.get("deviceId")));
        doc.put("actorRole", actorRole.name());
        return doc;
    }
}
