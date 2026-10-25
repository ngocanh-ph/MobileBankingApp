package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AuthMethod;
import com.example.mobilebanking.domain.model.Order;
import com.example.mobilebanking.domain.model.OrderStatus;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.model.Quote;
import com.example.mobilebanking.domain.model.Receipt;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.model.TransferFailure;
import com.example.mobilebanking.domain.model.UtilityRequest;
import com.example.mobilebanking.domain.provider.ProviderException;
import com.example.mobilebanking.domain.provider.UtilityProvider;
import com.example.mobilebanking.domain.provider.UtilityProviders;
import com.example.mobilebanking.domain.repository.OrderRepository;
import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.repository.TransferLedger;
import com.example.mobilebanking.domain.rules.BiometricRule;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Thanh toán tiện ích (hóa đơn, nạp điện thoại, mua vé/hàng) đi qua đúng luồng chuẩn (Architecture mục 4), không có
 * đường tiền riêng: tra cứu giá từ nhà cung cấp (client không tự đặt số tiền), kiểm tra đã đủ xác thực theo
 * {@link BiometricRule} (Smart OTP luôn cần, khuôn mặt khi vượt ngưỡng hoặc thiết bị mới), rồi giao cho
 * {@link TransactionService#pay} validate bằng TransferLimitRule, fulfill, trừ tiền, ghi Transaction và thông báo.
 * Đơn chỉ được lưu sau khi thanh toán thành công. Gửi lại cùng txnId trả đúng kết quả cũ, không trừ hai lần.
 */
public final class PayUtilityUseCase {

    /** Phí giao dịch tiện ích: miễn phí (Figma: "Phí giao dịch: Miễn phí"). */
    public static final long UTILITY_FEE = 0;

    /** Yêu cầu thanh toán từ giao diện. {@code otpVerified}/{@code faceVerified} là các bước xác thực đã làm. */
    public static final class Request {
        private final String txnId;
        private final String senderUid;
        private final String fromAccountNumber;
        private final UtilityRequest utility;
        private final boolean otpVerified;
        private final boolean faceVerified;
        private final boolean newDevice;
        private final boolean fingerprint;

        public Request(@NonNull String txnId, @NonNull String senderUid, @NonNull String fromAccountNumber,
                       @NonNull UtilityRequest utility, boolean otpVerified, boolean faceVerified,
                       boolean newDevice) {
            this(txnId, senderUid, fromAccountNumber, utility, otpVerified, faceVerified, newDevice, false);
        }

        private Request(@NonNull String txnId, @NonNull String senderUid, @NonNull String fromAccountNumber,
                        @NonNull UtilityRequest utility, boolean otpVerified, boolean faceVerified,
                        boolean newDevice, boolean fingerprint) {
            this.fingerprint = fingerprint;
            this.txnId = txnId;
            this.senderUid = senderUid;
            this.fromAccountNumber = fromAccountNumber;
            this.utility = utility;
            this.otpVerified = otpVerified;
            this.faceVerified = faceVerified;
            this.newDevice = newDevice;
        }

        /** Bản sao đánh dấu bước sinh trắc đã làm bằng vân tay (ghi OTP_FINGERPRINT). */
        @NonNull
        public Request withFingerprint(boolean value) {
            return new Request(txnId, senderUid, fromAccountNumber, utility, otpVerified, faceVerified, newDevice,
                    value);
        }

        @NonNull
        public String getTxnId() {
            return txnId;
        }

        @NonNull
        public String getSenderUid() {
            return senderUid;
        }

        @NonNull
        public String getFromAccountNumber() {
            return fromAccountNumber;
        }

        @NonNull
        public UtilityRequest getUtility() {
            return utility;
        }
    }

    /** Kết quả: thành công kèm đơn và giao dịch, hoặc thất bại kèm lý do (và giao dịch FAILED nếu đã ghi). */
    public static final class Outcome {
        private final Order order;
        private final Transaction transaction;
        private final TransferFailure failure;

        private Outcome(@Nullable Order order, @Nullable Transaction transaction, @Nullable TransferFailure failure) {
            this.order = order;
            this.transaction = transaction;
            this.failure = failure;
        }

        public boolean isSuccess() {
            return failure == null;
        }

        @Nullable
        public Order getOrder() {
            return order;
        }

        @Nullable
        public Transaction getTransaction() {
            return transaction;
        }

        @Nullable
        public TransferFailure getFailure() {
            return failure;
        }
    }

    private final TransferLedger ledger;
    private final TransactionService service;
    private final UtilityProviders providers;
    private final OrderRepository orders;
    private final Clock clock;

    public PayUtilityUseCase(@NonNull TransferLedger ledger, @NonNull TransactionService service,
                             @NonNull UtilityProviders providers, @NonNull OrderRepository orders,
                             @NonNull Clock clock) {
        this.ledger = ledger;
        this.service = service;
        this.providers = providers;
        this.orders = orders;
        this.clock = clock;
    }

    /** Tra cứu và báo giá (không đổi gì); ném {@link ProviderException} khi nhà cung cấp từ chối. */
    @NonNull
    public Quote quote(@NonNull UtilityRequest request) {
        UtilityProvider provider = providers.forType(request.getServiceType());
        if (provider == null) {
            throw new ProviderException(ProviderException.Reason.NOT_FOUND);
        }
        return provider.lookup(request);
    }

    @NonNull
    public Outcome execute(@NonNull Request request, @NonNull Policy policy) {
        try {
            return doExecute(request, policy);
        } catch (LedgerUnavailableException e) {
            return new Outcome(null, null, TransferFailure.UNAVAILABLE);
        }
    }

    private Outcome doExecute(Request request, Policy policy) {
        return ledger.atomically(() -> {
            Transaction prior = ledger.findTransaction(request.txnId + "-out");
            Order existingOrder = orders.findByTxnId(request.txnId);
            if (prior != null) {
                if (existingOrder != null && prior.getStatus() == Transaction.Status.SUCCESS) {
                    return new Outcome(existingOrder, prior, null);
                }
                TransferFailure old = prior.getFailure() == null ? TransferFailure.SYSTEM_ERROR : prior.getFailure();
                return new Outcome(null, prior, old);
            }

            UtilityProvider provider = providers.forType(request.utility.getServiceType());
            if (provider == null) {
                return new Outcome(null, null, TransferFailure.SYSTEM_ERROR);
            }
            Quote quote;
            try {
                quote = provider.lookup(request.utility);
            } catch (ProviderException e) {
                return new Outcome(null, null, e.toFailure());
            }
            if (quote.getAmount() <= 0) {
                return new Outcome(null, null, TransferFailure.AMOUNT_INVALID);
            }

            Instant now = clock.instant();
            LocalDate today = DateUtils.toLocalDate(now);
            String orderId = "ord-" + request.txnId;
            Account source = ledger.findAccount(request.fromAccountNumber);
            long dailyUsed = source == null ? 0 : source.getEffectiveDailyUsed(today);
            boolean needFace = new BiometricRule(policy)
                    .requiresBiometric(quote.getAmount(), dailyUsed, request.newDevice);
            AuthMethod method = request.faceVerified && request.fingerprint ? AuthMethod.OTP_FINGERPRINT
                    : needFace || request.faceVerified ? AuthMethod.OTP_FACE : AuthMethod.OTP;
            String description = descriptionOf(quote);
            PaymentCommand command = new PaymentCommand(request.txnId, request.senderUid, request.fromAccountNumber,
                    quote.getAmount(), UTILITY_FEE, request.utility.getServiceType().getTransactionType(),
                    description, orderId, method);

            if (!request.otpVerified) {
                return fromFailure(service.<Receipt>recordPaymentFailure(command, TransferFailure.OTP_REQUIRED));
            }
            if (needFace && !request.faceVerified) {
                return fromFailure(service.<Receipt>recordPaymentFailure(command, TransferFailure.FACE_REQUIRED));
            }

            Order pending = new Order(orderId, request.utility.getServiceType(), quote.getProviderId(),
                    request.senderUid, quote.getPayload(), quote.getAmount(), request.txnId, OrderStatus.PENDING,
                    null, now);
            PaymentResult<Receipt> result = service.pay(command, () -> provider.fulfill(pending));
            if (!result.isSuccess()) {
                return fromFailure(result);
            }
            Order completed = pending.completed(result.getValue());
            orders.save(completed);
            return new Outcome(completed, result.getTransaction(), null);
        });
    }

    /**
     * Ghi nhận thất bại ở bước xác thực (ví dụ sai Smart OTP quá số lần) trước khi chạm đến tiền: giao dịch FAILED được
     * ghi vào lịch sử, không có đơn. Gửi lại cùng txnId trả kết quả cũ.
     */
    @NonNull
    public Outcome fail(@NonNull Request request, @NonNull TransferFailure failure) {
        try {
            return doFail(request, failure);
        } catch (LedgerUnavailableException e) {
            return new Outcome(null, null, TransferFailure.UNAVAILABLE);
        }
    }

    private Outcome doFail(Request request, TransferFailure failure) {
        return ledger.atomically(() -> {
            Transaction prior = ledger.findTransaction(request.txnId + "-out");
            if (prior != null) {
                TransferFailure old = prior.getFailure() == null ? TransferFailure.SYSTEM_ERROR : prior.getFailure();
                return new Outcome(null, prior, prior.getStatus() == Transaction.Status.SUCCESS ? null : old);
            }
            UtilityProvider provider = providers.forType(request.utility.getServiceType());
            if (provider == null) {
                return new Outcome(null, null, failure);
            }
            Quote quote;
            try {
                quote = provider.lookup(request.utility);
            } catch (ProviderException e) {
                return new Outcome(null, null, failure);
            }
            PaymentCommand command = new PaymentCommand(request.txnId, request.senderUid, request.fromAccountNumber,
                    quote.getAmount(), UTILITY_FEE, request.utility.getServiceType().getTransactionType(),
                    descriptionOf(quote), "ord-" + request.txnId, AuthMethod.OTP);
            return fromFailure(service.<Receipt>recordPaymentFailure(command, failure));
        });
    }

    @NonNull
    private static Outcome fromFailure(@NonNull PaymentResult<Receipt> result) {
        TransferFailure failure = result.getFailure() == null ? TransferFailure.SYSTEM_ERROR : result.getFailure();
        return new Outcome(null, result.getTransaction(), failure);
    }

    @NonNull
    private static String descriptionOf(@NonNull Quote quote) {
        String description = quote.getPayload().get(Quote.DESCRIPTION);
        return description == null || description.isEmpty() ? quote.getTitle() : description;
    }
}
