package com.example.mobilebanking.domain.usecase.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.port.DeclineReason;
import com.example.mobilebanking.domain.port.GatewayResult;
import com.example.mobilebanking.domain.port.PaymentGateway;
import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.repository.TransferLedger;
import com.example.mobilebanking.domain.service.transaction.TransactionService;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Nạp tiền vào tài khoản thanh toán qua cổng (VNPay sandbox thật hoặc mock dự phòng). {@link #start} kiểm tra yêu cầu, sinh txnId và
 * trả URL của cổng. {@link #complete} nhận tham số cổng trả về: CHỈ khi chữ ký hợp lệ, mã phản hồi "00", txnId đã
 * khởi tạo, đúng chủ tài khoản và số tiền khớp với lúc khởi tạo thì mới cộng tiền (Security and Data Model, T13), bằng
 * giao dịch DEPOSIT không có tài khoản nguồn. Gửi lại cùng kết quả không cộng hai lần.
 */
public final class GatewayDepositUseCase {

    public static final long MIN_AMOUNT = 10_000L;
    public static final long MAX_AMOUNT = 50_000_000L;
    public static final String DESCRIPTION = "Nạp tiền qua VNPay";

    public enum Error {
        INVALID_AMOUNT,
        ACCOUNT_INVALID,
        /** Chữ ký sai: kết quả có thể bị sửa hoặc giả mạo, không cộng tiền. */
        SIGNATURE_INVALID,
        /** Cổng báo thanh toán không thành công (khách hủy, ngân hàng từ chối). */
        PAYMENT_DECLINED,
        UNKNOWN_TRANSACTION,
        /** Số tiền hoặc chủ tài khoản không khớp lúc khởi tạo. */
        MISMATCH,
        /** Cổng chưa được cấu hình (thiếu khóa trong local.properties). */
        NOT_CONFIGURED,
        /** Khoản nạp chưa qua Smart OTP (và quét mặt nếu vượt ngưỡng): không cộng tiền dù cổng báo thành công. */
        AUTH_REQUIRED,
        /** Quá số lần nhập OTP hoặc quét mặt không khớp: bỏ khoản nạp trước khi mở cổng. */
        AUTH_FAILED,
        /** Sổ cái không phản hồi: tiền chưa được cộng; gửi lại kết quả cổng sẽ cộng đúng một lần (idempotent). */
        SERVICE_UNAVAILABLE
    }

    /** Khoản nạp đã khởi tạo, chờ khách thanh toán ở cổng. */
    public static final class Pending {
        private final String txnId;
        private final String ownerUid;
        private final String accountNumber;
        private final long amount;
        private final String paymentUrl;
        private volatile AuthMethod authMethod;

        Pending(@NonNull String txnId, @NonNull String ownerUid, @NonNull String accountNumber, long amount,
                @NonNull String paymentUrl) {
            this.txnId = txnId;
            this.ownerUid = ownerUid;
            this.accountNumber = accountNumber;
            this.amount = amount;
            this.paymentUrl = paymentUrl;
        }

        @NonNull
        public String getTxnId() {
            return txnId;
        }

        @NonNull
        public String getAccountNumber() {
            return accountNumber;
        }

        public long getAmount() {
            return amount;
        }

        @NonNull
        public String getPaymentUrl() {
            return paymentUrl;
        }

        /** Phương thức 2FA khách đã qua trước khi mở cổng; null nghĩa là chưa xác thực. */
        @Nullable
        public AuthMethod getAuthMethod() {
            return authMethod;
        }
    }

    /** Kết quả khi cổng trả về: thành công kèm giao dịch DEPOSIT, hoặc lỗi. */
    public static final class Outcome {
        private final Transaction transaction;
        private final Error error;
        private final DeclineReason declineReason;

        private Outcome(@Nullable Transaction transaction, @Nullable Error error) {
            this(transaction, error, null);
        }

        private Outcome(@Nullable Transaction transaction, @Nullable Error error,
                        @Nullable DeclineReason declineReason) {
            this.transaction = transaction;
            this.error = error;
            this.declineReason = declineReason;
        }

        /** Lý do cổng từ chối, chỉ có khi {@link Error#PAYMENT_DECLINED}. */
        @Nullable
        public DeclineReason getDeclineReason() {
            return declineReason;
        }

        public boolean isSuccess() {
            return error == null;
        }

        @Nullable
        public Transaction getTransaction() {
            return transaction;
        }

        @Nullable
        public Error getError() {
            return error;
        }
    }

    /** Kết quả {@link #start}: khoản nạp chờ thanh toán hoặc lỗi. */
    public static final class StartResult {
        private final Pending pending;
        private final Error error;

        private StartResult(@Nullable Pending pending, @Nullable Error error) {
            this.pending = pending;
            this.error = error;
        }

        @Nullable
        public Pending getPending() {
            return pending;
        }

        @Nullable
        public Error getError() {
            return error;
        }
    }

    private final PaymentGateway gateway;
    private final TransactionService service;
    private final TransferLedger ledger;
    private final Map<String, Pending> pendings = new HashMap<>();

    public GatewayDepositUseCase(@NonNull PaymentGateway gateway, @NonNull TransactionService service,
                                 @NonNull TransferLedger ledger) {
        this.gateway = gateway;
        this.service = service;
        this.ledger = ledger;
    }

    @NonNull
    public StartResult start(@NonNull String ownerUid, @NonNull String accountNumber, long amount) {
        if (amount < MIN_AMOUNT || amount > MAX_AMOUNT) {
            return new StartResult(null, Error.INVALID_AMOUNT);
        }
        Account account = ledger.findAccount(accountNumber);
        if (account == null || !account.getOwnerUid().equals(ownerUid) || account.getType() != AccountType.CHECKING
                || account.getStatus() != AccountStatus.ACTIVE) {
            return new StartResult(null, Error.ACCOUNT_INVALID);
        }
        String txnId = UUID.randomUUID().toString();
        String url;
        try {
            url = gateway.createPaymentUrl(amount, txnId);
        } catch (IllegalStateException e) {
            return new StartResult(null, Error.NOT_CONFIGURED);
        }
        Pending pending = new Pending(txnId, ownerUid, accountNumber, amount, url);
        synchronized (pendings) {
            pendings.put(txnId, pending);
        }
        return new StartResult(pending, null);
    }

    /**
     * Ghi nhận khoản nạp đã qua xác thực của khách (Smart OTP, kèm khuôn mặt nếu vượt ngưỡng) TRƯỚC khi mở cổng. Không
     * có bước này {@link #complete} từ chối cộng tiền. Chỉ nhận OTP, OTP_FACE hoặc FACE (FaceID, giao dịch nhỏ).
     */
    public boolean authorize(@NonNull String txnId, @NonNull AuthMethod method) {
        if (method != AuthMethod.OTP && method != AuthMethod.OTP_FACE && method != AuthMethod.FACE) {
            return false;
        }
        synchronized (pendings) {
            Pending pending = pendings.get(txnId);
            if (pending == null) {
                return false;
            }
            pending.authMethod = method;
            return true;
        }
    }

    @NonNull
    public Outcome complete(@NonNull String ownerUid, @NonNull Map<String, String> returnParams) {
        GatewayResult result;
        try {
            result = gateway.verifyReturn(returnParams);
        } catch (IllegalStateException e) {
            return new Outcome(null, Error.NOT_CONFIGURED);
        }
        if (!result.isSignatureValid() || result.getTxnRef() == null) {
            return new Outcome(null, Error.SIGNATURE_INVALID);
        }
        Pending pending;
        synchronized (pendings) {
            pending = pendings.get(result.getTxnRef());
        }
        if (pending == null) {
            return new Outcome(null, Error.UNKNOWN_TRANSACTION);
        }
        if (!pending.ownerUid.equals(ownerUid) || pending.amount != result.getAmount()) {
            return new Outcome(null, Error.MISMATCH);
        }
        if (!result.isSuccess()) {
            return new Outcome(null, Error.PAYMENT_DECLINED, DeclineReason.fromCode(result.getResponseCode()));
        }
        AuthMethod authMethod = pending.authMethod;
        if (authMethod == null) {
            return new Outcome(null, Error.AUTH_REQUIRED);
        }
        try {
            Transaction deposit = service.deposit(pending.txnId, pending.accountNumber, pending.amount, DESCRIPTION,
                    authMethod);
            return new Outcome(deposit, null);
        } catch (LedgerUnavailableException e) {
            return new Outcome(null, Error.SERVICE_UNAVAILABLE);
        }
    }
}
