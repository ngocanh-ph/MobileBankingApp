package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.firebase.FirestoreMappers;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.identity.AuthMethod;
import com.example.mobilebanking.domain.model.banking.Recipient;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.model.banking.TransferFailure;
import com.example.mobilebanking.domain.model.banking.TransferRequest;
import com.example.mobilebanking.domain.model.banking.TransferResult;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chuyển đổi giữa các "dòng giao dịch" của domain (mỗi tài khoản một dòng, id "<txnId>-out" và "<txnId>-in") và MỘT
 * document transactions/{txnId} của Firestore (Security and Data Model B4). Document là nguồn sự thật duy nhất của
 * một lần chuyển nên số dư hai phía, phí và mã tham chiếu luôn khớp nhau; Security Rules kiểm tra bảo toàn tiền trên
 * chính document này. Thuần Java nên test được bằng JUnit.
 */
public final class TransactionDocs {

    public static final String COLLECTION = "transactions";
    static final String OUT_SUFFIX = "-out";
    static final String IN_SUFFIX = "-in";

    private TransactionDocs() {
    }

    /** "abc-out" và "abc-in" cùng thuộc giao dịch "abc"; id không có hậu tố trả nguyên. */
    @NonNull
    public static String txnIdOf(@NonNull String lineId) {
        if (lineId.endsWith(OUT_SUFFIX)) {
            return lineId.substring(0, lineId.length() - OUT_SUFFIX.length());
        }
        if (lineId.endsWith(IN_SUFFIX)) {
            return lineId.substring(0, lineId.length() - IN_SUFFIX.length());
        }
        return lineId;
    }

    /**
     * Dựng document từ các dòng của một giao dịch.
     *
     * @param owners         số tài khoản sang uid chủ sở hữu (để lập participantUids)
     * @param result         kết quả chuyển tiền cùng txnId (có người nhận, ghi chú), null nếu không phải chuyển tiền
     * @param relatedAccount sổ tiết kiệm hoặc khoản vay thay đổi cùng giao dịch (lãi tiết kiệm, trả nợ), nếu có
     */
    @NonNull
    public static Map<String, Object> toDoc(@NonNull List<Transaction> lines, @Nullable TransferResult result,
                                            @NonNull Map<String, String> owners, @NonNull String actorUid,
                                            @NonNull String deviceId, @Nullable String relatedAccount) {
        Transaction out = null;
        Transaction in = null;
        for (Transaction line : lines) {
            if (line.getDirection() == Transaction.Direction.OUT) {
                out = line;
            } else {
                in = line;
            }
        }
        Transaction primary = out != null ? out : in;
        if (primary == null) {
            throw new IllegalArgumentException("Giao dịch không có dòng nào");
        }
        Set<String> accountIds = new LinkedHashSet<>();
        Set<String> participants = new LinkedHashSet<>();
        participants.add(actorUid);
        for (Transaction line : lines) {
            accountIds.add(line.getAccountNumber());
            String owner = owners.get(line.getAccountNumber());
            if (owner != null) {
                participants.add(owner);
            }
        }
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("type", primary.getType().name());
        doc.put("fromAccount", out == null ? null : out.getAccountNumber());
        doc.put("toAccount", in == null ? null : in.getAccountNumber());
        if (result != null) {
            Recipient recipient = result.getRecipient();
            doc.put("toBankCode", recipient.getBankCode());
            doc.put("toBankName", recipient.getBankName());
            doc.put("toAccountNumber", recipient.getAccountNumber());
            doc.put("toName", recipient.getName());
            doc.put("note", result.getNote());
        }
        doc.put("accountIds", new ArrayList<>(accountIds));
        doc.put("participantUids", new ArrayList<>(participants));
        doc.put("actorUid", actorUid);
        doc.put("amount", primary.getAmount());
        doc.put("fee", out == null ? 0L : out.getFee());
        doc.put("fromBalanceAfter", primary.getFromBalanceAfter());
        doc.put("toBalanceAfter", in != null && in.getToBalanceAfter() != null ? in.getToBalanceAfter()
                : primary.getToBalanceAfter());
        doc.put("status", primary.getStatus().name());
        doc.put("refCode", primary.getRefCode());
        doc.put("description", primary.getDescription());
        doc.put("descriptionIn", out != null && in != null ? in.getDescription() : null);
        doc.put("authMethod", primary.getAuthMethod() == null ? null : primary.getAuthMethod().name());
        doc.put("deviceId", deviceId);
        doc.put("orderId", primary.getOrderId());
        doc.put("createdAt", FirestoreMappers.timestamp(primary.getCreatedAt()));
        doc.put("day", DateUtils.toLocalDate(primary.getCreatedAt()).toString());
        doc.put("failure", primary.getFailure() == null ? null : primary.getFailure().name());
        doc.put("relatedAccount", relatedAccount);
        return doc;
    }

    /** Các dòng giao dịch (OUT trước, IN sau) của một document; rỗng nếu document hỏng. */
    @NonNull
    public static List<Transaction> lines(@NonNull String txnId, @NonNull Map<String, Object> doc) {
        List<Transaction> result = new ArrayList<>();
        Transaction.Type type = enumOf(Transaction.Type.class, doc.get("type"));
        Transaction.Status status = enumOf(Transaction.Status.class, doc.get("status"));
        Instant createdAt = FirestoreMappers.instant(doc.get("createdAt"));
        if (type == null || status == null || createdAt == null) {
            return result;
        }
        long amount = FirestoreMappers.num(doc, "amount", 0);
        String from = FirestoreMappers.str(doc, "fromAccount");
        String to = FirestoreMappers.str(doc, "toAccount");
        String description = FirestoreMappers.str(doc, "description");
        String descriptionIn = FirestoreMappers.str(doc, "descriptionIn");
        if (!from.isEmpty()) {
            result.add(builder(txnId + OUT_SUFFIX, txnId, from, type, Transaction.Direction.OUT, description, amount,
                    status, createdAt, doc).fee(FirestoreMappers.num(doc, "fee", 0)).build());
        }
        if (!to.isEmpty() && status == Transaction.Status.SUCCESS) {
            result.add(builder(txnId + IN_SUFFIX, txnId, to, type, Transaction.Direction.IN,
                    descriptionIn.isEmpty() ? description : descriptionIn, amount, status, createdAt, doc).build());
        }
        return result;
    }

    private static Transaction.Builder builder(String id, String txnId, String account, Transaction.Type type,
                                               Transaction.Direction direction, String description, long amount,
                                               Transaction.Status status, Instant createdAt,
                                               Map<String, Object> doc) {
        Transaction.Builder builder = new Transaction.Builder(id, account, type, direction, description, amount,
                status, createdAt).txnId(txnId).refCode(emptyToNull(FirestoreMappers.str(doc, "refCode")))
                .authMethod(enumOf(AuthMethod.class, doc.get("authMethod")))
                .failure(enumOf(TransferFailure.class, doc.get("failure")))
                .orderId(emptyToNull(FirestoreMappers.str(doc, "orderId")));
        if (doc.get("fromBalanceAfter") instanceof Number) {
            builder.fromBalanceAfter(((Number) doc.get("fromBalanceAfter")).longValue());
        }
        if (doc.get("toBalanceAfter") instanceof Number) {
            builder.toBalanceAfter(((Number) doc.get("toBalanceAfter")).longValue());
        }
        return builder;
    }

    /**
     * Kết quả chuyển tiền đã lưu của một document (để gửi lại cùng txnId trả đúng kết quả cũ); null nếu document không
     * phải chuyển tiền (không có thông tin người nhận) hoặc hỏng.
     */
    @Nullable
    public static TransferResult result(@NonNull String txnId, @NonNull Map<String, Object> doc) {
        String bankCode = FirestoreMappers.str(doc, "toBankCode");
        Transaction.Status status = enumOf(Transaction.Status.class, doc.get("status"));
        Instant createdAt = FirestoreMappers.instant(doc.get("createdAt"));
        String from = FirestoreMappers.str(doc, "fromAccount");
        if (bankCode.isEmpty() || status == null || createdAt == null || from.isEmpty()) {
            return null;
        }
        Recipient recipient = new Recipient(bankCode, FirestoreMappers.str(doc, "toBankName"),
                FirestoreMappers.str(doc, "toAccountNumber"), FirestoreMappers.str(doc, "toName"));
        TransferRequest request = new TransferRequest(txnId, FirestoreMappers.str(doc, "actorUid"), "", from,
                recipient, FirestoreMappers.num(doc, "amount", 0), FirestoreMappers.str(doc, "note"),
                true, false, false);
        String refCode = FirestoreMappers.str(doc, "refCode");
        long fee = FirestoreMappers.num(doc, "fee", 0);
        if (status == Transaction.Status.SUCCESS) {
            AuthMethod method = enumOf(AuthMethod.class, doc.get("authMethod"));
            return TransferResult.success(request, refCode, fee, createdAt, method == null ? AuthMethod.OTP : method,
                    FirestoreMappers.num(doc, "fromBalanceAfter", 0));
        }
        TransferFailure failure = enumOf(TransferFailure.class, doc.get("failure"));
        return TransferResult.failed(request, failure == null ? TransferFailure.SYSTEM_ERROR : failure, refCode, fee,
                createdAt);
    }

    @Nullable
    private static String emptyToNull(@NonNull String value) {
        return value.isEmpty() ? null : value;
    }

    @Nullable
    private static <E extends Enum<E>> E enumOf(@NonNull Class<E> type, @Nullable Object value) {
        if (value instanceof String) {
            try {
                return Enum.valueOf(type, (String) value);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        return null;
    }
}
