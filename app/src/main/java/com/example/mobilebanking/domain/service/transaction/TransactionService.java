package com.example.mobilebanking.domain.service.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.account.Recipient;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.system.Notification;
import com.example.mobilebanking.domain.model.transaction.PaymentCommand;
import com.example.mobilebanking.domain.model.transaction.PaymentResult;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.transaction.TransferFailure;
import com.example.mobilebanking.domain.model.transaction.TransferRequest;
import com.example.mobilebanking.domain.model.transaction.TransferResult;
import com.example.mobilebanking.domain.port.ProviderException;
import com.example.mobilebanking.domain.repository.LedgerUnavailableException;
import com.example.mobilebanking.domain.repository.TransferLedger;
import com.example.mobilebanking.domain.rules.TransferLimitRule;
import com.example.mobilebanking.domain.rules.ValidationResult;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * TransactionService duy nhất cho mọi dòng tiền chuyển đi (Architecture mục 4, bước 5): trong một khối nguyên tử
 * đọc lại tài khoản, kiểm tra lại số dư và hạn mức, trừ bên gửi, cộng bên nhận (chỉ khi nội bộ), tăng dailyUsed,
 * ghi giao dịch và thông báo, rồi lưu kết quả theo txnId. Gửi lại cùng txnId trả kết quả cũ, không ghi lần hai.
 * Liên ngân hàng là mô phỏng: chỉ trừ tiền bên gửi.
 */
public final class TransactionService {

    private final TransferLedger ledger;
    private final Clock clock;
    private final TransferLimitRule limitRule;

    public TransactionService(@NonNull TransferLedger ledger, @NonNull Clock clock, @NonNull TransferLimitRule limitRule) {
        this.ledger = ledger;
        this.clock = clock;
        this.limitRule = limitRule;
    }

    /** Thực hiện chuyển tiền. {@code fee} đã tính sẵn từ bảng phí; {@code authMethod} là phương thức đã xác thực. */
    @NonNull
    public TransferResult transfer(@NonNull TransferRequest request, long fee, @NonNull AuthMethod authMethod) {
        try {
            return doTransfer(request, fee, authMethod);
        } catch (LedgerUnavailableException e) {
            return unavailable(request, fee);
        }
    }

    /** Sổ cái không phản hồi: trả lỗi hệ thống, không ghi gì; gửi lại cùng txnId sẽ được xử lý idempotent. */
    private TransferResult unavailable(TransferRequest request, long fee) {
        return TransferResult.failed(request, TransferFailure.UNAVAILABLE, "", fee, clock.instant());
    }

    private TransferResult doTransfer(TransferRequest request, long fee, AuthMethod authMethod) {
        return ledger.atomically(() -> {
            TransferResult existing = ledger.findResult(request.getTxnId());
            if (existing != null) {
                return existing;
            }
            Instant now = clock.instant();
            LocalDate today = DateUtils.toLocalDate(now);
            Account source = ledger.findAccount(request.getFromAccountNumber());
            if (source == null || !source.getOwnerUid().equals(request.getSenderUid())) {
                return fail(request, fee, TransferFailure.ACCOUNT_NOT_FOUND, now, today, null);
            }
            Recipient recipient = request.getRecipient();
            boolean internal = recipient.isInternal();
            if (internal && recipient.getAccountNumber().equals(source.getNumber())) {
                return fail(request, fee, TransferFailure.SAME_ACCOUNT, now, today, source);
            }
            ValidationResult validation = limitRule.validate(source, request.getAmount(), fee, !internal, today);
            if (!validation.isValid()) {
                return fail(request, fee, TransferFailure.fromValidation(validation.getCode()), now, today, source);
            }
            Account target = null;
            if (internal) {
                target = ledger.findAccount(recipient.getAccountNumber());
                if (target == null || target.getStatus() != AccountStatus.ACTIVE) {
                    return fail(request, fee, TransferFailure.RECIPIENT_NOT_FOUND, now, today, source);
                }
            }

            long amount = request.getAmount();
            Account debited = source.afterDebit(amount, fee, today);
            ledger.saveAccount(debited);
            Long toBalanceAfter = null;
            Account credited = null;
            if (internal) {
                credited = target.afterCredit(amount);
                ledger.saveAccount(credited);
                toBalanceAfter = credited.getBalance();
            }

            String refCode = nextRefCode(today, request.getTxnId());
            Transaction.Type type = internal ? Transaction.Type.TRANSFER_INTERNAL : Transaction.Type.TRANSFER_EXTERNAL;
            ledger.addTransaction(new Transaction.Builder(request.getTxnId() + "-out", source.getNumber(), type,
                    Transaction.Direction.OUT, "Chuyển cho " + recipient.getName(), amount,
                    Transaction.Status.SUCCESS, now)
                    .txnId(request.getTxnId()).fee(fee).refCode(refCode).authMethod(authMethod)
                    .fromBalanceAfter(debited.getBalance()).toBalanceAfter(toBalanceAfter).build());
            ledger.addNotification(source.getOwnerUid(), new Notification("ntf-" + request.getTxnId() + "-sent",
                    Notification.Type.TRANSFER_SENT, "Chuyển tiền thành công",
                    "Bạn đã chuyển " + Money.format(amount) + " cho " + recipient.getName() + ".",
                    now, false, "account/" + source.getNumber()));
            if (internal) {
                ledger.addTransaction(new Transaction.Builder(request.getTxnId() + "-in", credited.getNumber(), type,
                        Transaction.Direction.IN, "Nhận từ " + request.getSenderName(), amount,
                        Transaction.Status.SUCCESS, now)
                        .txnId(request.getTxnId()).refCode(refCode).authMethod(authMethod)
                        .fromBalanceAfter(debited.getBalance()).toBalanceAfter(toBalanceAfter).build());
                ledger.addNotification(credited.getOwnerUid(), new Notification("ntf-" + request.getTxnId() + "-received",
                        Notification.Type.TRANSFER_RECEIVED, "Nhận tiền thành công",
                        "Tài khoản " + mask(credited.getNumber()) + " " + Money.formatSigned(amount, true)
                                + " từ " + request.getSenderName() + ".",
                        now, false, "account/" + credited.getNumber()));
            }
            TransferResult result = TransferResult.success(request, refCode, fee, now, authMethod, debited.getBalance());
            ledger.saveResult(result);
            return result;
        });
    }

    /**
     * Nạp tiền vào một tài khoản từ quầy (nạp ban đầu, giải ngân khoản vay): không có tài khoản nguồn. Trong một khối
     * nguyên tử cộng tiền vào tài khoản đích, ghi giao dịch DEPOSIT (SUCCESS, mã tham chiếu duy nhất, số dư sau) và
     * thông báo cho chủ tài khoản. Gửi lại cùng {@code txnId} trả đúng giao dịch cũ, không cộng lần hai.
     *
     * @throws IllegalArgumentException nếu số tiền không dương
     * @throws IllegalStateException    nếu tài khoản đích không tồn tại hoặc không hoạt động
     */
    @NonNull
    public Transaction deposit(@NonNull String txnId, @NonNull String accountNumber, long amount,
                               @NonNull String description, @NonNull AuthMethod authMethod) {
        return credit(txnId, accountNumber, amount, Transaction.Type.DEPOSIT, description, authMethod,
                Notification.Type.DEPOSIT_RECEIVED, "Nhận tiền thành công");
    }

    /**
     * Cộng tiền vào một tài khoản từ ngoài (nạp, giải ngân, trả gốc và lãi khi tiết kiệm đáo hạn hoặc tất toán): trong
     * một khối nguyên tử cộng tiền, ghi giao dịch {@code type} (SUCCESS, mã tham chiếu duy nhất, số dư sau) và thông báo
     * {@code notificationType}. Có thể gọi lồng trong {@code ledger.atomically} của use case gọi (khối nguyên tử cho phép
     * lồng) để đổi trạng thái sổ tiết kiệm cùng lúc. Gửi lại cùng {@code txnId} trả đúng giao dịch cũ, không cộng lần hai.
     *
     * @throws IllegalArgumentException nếu số tiền không dương
     * @throws IllegalStateException    nếu tài khoản đích không tồn tại hoặc không hoạt động
     */
    @NonNull
    public Transaction credit(@NonNull String txnId, @NonNull String accountNumber, long amount,
                              @NonNull Transaction.Type type, @NonNull String description,
                              @NonNull AuthMethod authMethod, @NonNull Notification.Type notificationType,
                              @NonNull String notificationTitle) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền cộng phải lớn hơn 0");
        }
        return ledger.atomically(() -> {
            Transaction existing = ledger.findTransaction(txnId + "-in");
            if (existing != null) {
                return existing;
            }
            Account target = ledger.findAccount(accountNumber);
            if (target == null || target.getStatus() != AccountStatus.ACTIVE) {
                throw new IllegalStateException("Tài khoản nhận tiền không hợp lệ: " + accountNumber);
            }
            Instant now = clock.instant();
            Account credited = target.afterCredit(amount);
            ledger.saveAccount(credited);
            String refCode = nextRefCode(DateUtils.toLocalDate(now), txnId);
            Transaction transaction = new Transaction.Builder(txnId + "-in", accountNumber, type,
                    Transaction.Direction.IN, description, amount, Transaction.Status.SUCCESS, now)
                    .txnId(txnId).refCode(refCode).authMethod(authMethod)
                    .toBalanceAfter(credited.getBalance()).build();
            ledger.addTransaction(transaction);
            ledger.addNotification(credited.getOwnerUid(), new Notification("ntf-" + txnId + "-credit",
                    notificationType, notificationTitle,
                    "Tài khoản " + mask(accountNumber) + " " + Money.formatSigned(amount, true) + ": "
                            + description + ".", now, false, "account/" + accountNumber));
            return transaction;
        });
    }

    /**
     * Rút tiền mặt tại quầy (cán bộ thực hiện, không áp hạn mức khách): trừ đúng {@code amount} khỏi tài khoản, ghi giao
     * dịch WITHDRAW và thông báo cho chủ tài khoản trong một khối nguyên tử. Không đủ số dư hoặc tài khoản không hoạt
     * động thì ghi giao dịch FAILED và không động đến tiền. Gửi lại cùng {@code txnId} trả đúng giao dịch cũ.
     *
     * @throws IllegalArgumentException nếu số tiền không dương
     * @throws IllegalStateException    nếu tài khoản không tồn tại
     */
    @NonNull
    public Transaction withdraw(@NonNull String txnId, @NonNull String accountNumber, long amount,
                                @NonNull String description, @NonNull AuthMethod authMethod) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền rút phải lớn hơn 0");
        }
        return ledger.atomically(() -> {
            Transaction existing = ledger.findTransaction(txnId + "-out");
            if (existing != null) {
                return existing;
            }
            Account source = ledger.findAccount(accountNumber);
            if (source == null) {
                throw new IllegalStateException("Tài khoản không tồn tại: " + accountNumber);
            }
            Instant now = clock.instant();
            LocalDate today = DateUtils.toLocalDate(now);
            String refCode = nextRefCode(today, txnId);
            TransferFailure failure = null;
            if (source.getStatus() != AccountStatus.ACTIVE) {
                failure = TransferFailure.ACCOUNT_NOT_ACTIVE;
            } else if (amount > source.getBalance()) {
                failure = TransferFailure.INSUFFICIENT_BALANCE;
            }
            if (failure != null) {
                Transaction failed = new Transaction.Builder(txnId + "-out", accountNumber,
                        Transaction.Type.WITHDRAW, Transaction.Direction.OUT, description, amount,
                        Transaction.Status.FAILED, now).txnId(txnId).refCode(refCode).failure(failure).build();
                ledger.addTransaction(failed);
                return failed;
            }
            Account debited = source.afterWithdrawal(amount);
            ledger.saveAccount(debited);
            Transaction transaction = new Transaction.Builder(txnId + "-out", accountNumber,
                    Transaction.Type.WITHDRAW, Transaction.Direction.OUT, description, amount,
                    Transaction.Status.SUCCESS, now)
                    .txnId(txnId).refCode(refCode).authMethod(authMethod)
                    .fromBalanceAfter(debited.getBalance()).build();
            ledger.addTransaction(transaction);
            ledger.addNotification(source.getOwnerUid(), new Notification("ntf-" + txnId + "-withdraw",
                    Notification.Type.PAYMENT_SENT, "Rút tiền tại quầy",
                    "Tài khoản " + mask(accountNumber) + " " + Money.formatSigned(amount, false) + ": "
                            + description + ".", now, false, "account/" + accountNumber));
            return transaction;
        });
    }

    /**
     * Khách tự rút tiền mặt (mô phỏng ATM hoặc quầy) từ tài khoản thanh toán của mình. Trong một khối nguyên tử đọc lại
     * tài khoản, kiểm tra chủ sở hữu, loại tài khoản (chỉ CHECKING), trạng thái, số dư, hạn mức mỗi giao dịch và hạn mức
     * ngày bằng {@link TransferLimitRule} (không phí), rồi trừ tiền, tăng dailyUsed, ghi giao dịch WITHDRAW và thông báo.
     * Thất bại có tài khoản hợp lệ được ghi thành giao dịch FAILED. Gửi lại cùng {@code txnId} trả kết quả cũ, không trừ
     * lần hai. {@code command} phải có type WITHDRAW và fee 0.
     */
    @NonNull
    public PaymentResult<Void> withdrawAsCustomer(@NonNull PaymentCommand command) {
        try {
            return doWithdrawAsCustomer(command);
        } catch (LedgerUnavailableException e) {
            return PaymentResult.<Void>failed(TransferFailure.UNAVAILABLE, null);
        }
    }

    private PaymentResult<Void> doWithdrawAsCustomer(PaymentCommand command) {
        return ledger.atomically(() -> {
            Transaction existing = ledger.findTransaction(command.getTxnId() + "-out");
            if (existing != null) {
                return PaymentResult.<Void>replay(existing);
            }
            Instant now = clock.instant();
            LocalDate today = DateUtils.toLocalDate(now);
            Account source = ledger.findAccount(command.getFromAccountNumber());
            if (source == null || !source.getOwnerUid().equals(command.getSenderUid())) {
                return failPayment(command, TransferFailure.ACCOUNT_NOT_FOUND, now, today, null);
            }
            if (source.getType() != AccountType.CHECKING) {
                return failPayment(command, TransferFailure.ACCOUNT_NOT_WITHDRAWABLE, now, today, source);
            }
            ValidationResult validation = limitRule.validate(source, command.getAmount(), 0, false, today);
            if (!validation.isValid()) {
                return failPayment(command, TransferFailure.fromValidation(validation.getCode()), now, today, source);
            }
            Account debited = source.afterDebit(command.getAmount(), 0, today);
            ledger.saveAccount(debited);
            String refCode = nextRefCode(today, command.getTxnId());
            Transaction transaction = new Transaction.Builder(command.getTxnId() + "-out", source.getNumber(),
                    Transaction.Type.WITHDRAW, Transaction.Direction.OUT, command.getDescription(), command.getAmount(),
                    Transaction.Status.SUCCESS, now)
                    .txnId(command.getTxnId()).refCode(refCode).authMethod(command.getAuthMethod())
                    .fromBalanceAfter(debited.getBalance()).build();
            ledger.addTransaction(transaction);
            ledger.addNotification(source.getOwnerUid(), new Notification("ntf-" + command.getTxnId() + "-withdraw",
                    Notification.Type.PAYMENT_SENT, "Rút tiền thành công",
                    "Tài khoản " + mask(source.getNumber()) + " " + Money.formatSigned(command.getAmount(), false)
                            + ": " + command.getDescription() + ".", now, false, "account/" + source.getNumber()));
            return PaymentResult.<Void>success(transaction, null);
        });
    }

    /**
     * Thanh toán một khoản cho tiện ích (hóa đơn, nạp điện thoại, mua vé/hàng) qua đúng luồng chuẩn: trong một khối
     * nguyên tử đọc lại tài khoản nguồn, kiểm tra số dư và hạn mức bằng {@link TransferLimitRule}, gọi
     * {@code fulfill} của nhà cung cấp, rồi trừ tiền (tăng dailyUsed), ghi giao dịch kèm orderId và thông báo.
     * {@code fulfill} chạy SAU khi kiểm tra hợp lệ và TRƯỚC khi trừ tiền; nó ném {@link ProviderException} (hết hàng...)
     * thì không trừ tiền. Thất bại có tài khoản nguồn hợp lệ được ghi thành giao dịch FAILED. Gửi lại cùng txnId trả
     * kết quả cũ, không trừ lần hai.
     */
    @NonNull
    public <T> PaymentResult<T> pay(@NonNull PaymentCommand command, @NonNull Supplier<T> fulfill) {
        try {
            return doPay(command, fulfill);
        } catch (LedgerUnavailableException e) {
            return PaymentResult.<T>failed(TransferFailure.UNAVAILABLE, null);
        }
    }

    private <T> PaymentResult<T> doPay(PaymentCommand command, Supplier<T> fulfill) {
        return ledger.atomically(() -> {
            Transaction existing = ledger.findTransaction(command.getTxnId() + "-out");
            if (existing != null) {
                return PaymentResult.<T>replay(existing);
            }
            Instant now = clock.instant();
            LocalDate today = DateUtils.toLocalDate(now);
            Account source = ledger.findAccount(command.getFromAccountNumber());
            if (source == null || !source.getOwnerUid().equals(command.getSenderUid())) {
                return failPayment(command, TransferFailure.ACCOUNT_NOT_FOUND, now, today, null);
            }
            ValidationResult validation = limitRule.validate(source, command.getAmount(), command.getFee(), false,
                    today);
            if (!validation.isValid()) {
                return failPayment(command, TransferFailure.fromValidation(validation.getCode()), now, today, source);
            }
            T value;
            try {
                value = fulfill.get();
            } catch (ProviderException e) {
                return failPayment(command, e.toFailure(), now, today, source);
            }

            Account debited = source.afterDebit(command.getAmount(), command.getFee(), today);
            ledger.saveAccount(debited);
            String refCode = nextRefCode(today, command.getTxnId());
            Transaction transaction = new Transaction.Builder(command.getTxnId() + "-out", source.getNumber(),
                    command.getType(), Transaction.Direction.OUT, command.getDescription(), command.getAmount(),
                    Transaction.Status.SUCCESS, now)
                    .txnId(command.getTxnId()).fee(command.getFee()).refCode(refCode)
                    .authMethod(command.getAuthMethod()).orderId(command.getOrderId())
                    .fromBalanceAfter(debited.getBalance()).build();
            ledger.addTransaction(transaction);
            ledger.addNotification(source.getOwnerUid(), new Notification("ntf-" + command.getTxnId() + "-paid",
                    Notification.Type.PAYMENT_SENT, "Thanh toán thành công",
                    "Bạn đã thanh toán " + Money.format(command.getAmount()) + ": " + command.getDescription() + ".",
                    now, false, "account/" + source.getNumber()));
            return PaymentResult.success(transaction, value);
        });
    }

    /** Ghi nhận thanh toán thất bại ở bước xác thực (chưa chạm đến tiền); gửi lại cùng txnId trả kết quả cũ. */
    @NonNull
    public <T> PaymentResult<T> recordPaymentFailure(@NonNull PaymentCommand command,
                                                     @NonNull TransferFailure failure) {
        try {
            return doRecordPaymentFailure(command, failure);
        } catch (LedgerUnavailableException e) {
            return PaymentResult.<T>failed(TransferFailure.UNAVAILABLE, null);
        }
    }

    private <T> PaymentResult<T> doRecordPaymentFailure(PaymentCommand command, TransferFailure failure) {
        return ledger.atomically(() -> {
            Transaction existing = ledger.findTransaction(command.getTxnId() + "-out");
            if (existing != null) {
                return PaymentResult.<T>replay(existing);
            }
            Instant now = clock.instant();
            Account source = ledger.findAccount(command.getFromAccountNumber());
            if (source != null && !source.getOwnerUid().equals(command.getSenderUid())) {
                source = null;
            }
            return failPayment(command, failure, now, DateUtils.toLocalDate(now), source);
        });
    }

    private <T> PaymentResult<T> failPayment(PaymentCommand command, TransferFailure failure, Instant now,
                                             LocalDate today, @Nullable Account source) {
        Transaction recorded = null;
        if (source != null) {
            recorded = new Transaction.Builder(command.getTxnId() + "-out", source.getNumber(), command.getType(),
                    Transaction.Direction.OUT, command.getDescription(), Math.max(command.getAmount(), 0),
                    Transaction.Status.FAILED, now)
                    .txnId(command.getTxnId()).refCode(nextRefCode(today, command.getTxnId())).failure(failure).build();
            ledger.addTransaction(recorded);
        }
        return PaymentResult.failed(failure, recorded);
    }

    /**
     * Ghi nhận một giao dịch thất bại (kèm mã tham chiếu) mà không động đến tiền. Dùng cho lỗi nghiệp vụ, thiếu xác
     * thực, sai OTP quá số lần và lỗi hệ thống. Gửi lại cùng txnId trả kết quả cũ.
     */
    @NonNull
    public TransferResult recordFailure(@NonNull TransferRequest request, long fee, @NonNull TransferFailure failure) {
        try {
            return doRecordFailure(request, fee, failure);
        } catch (LedgerUnavailableException e) {
            return unavailable(request, fee);
        }
    }

    private TransferResult doRecordFailure(TransferRequest request, long fee, TransferFailure failure) {
        return ledger.atomically(() -> {
            TransferResult existing = ledger.findResult(request.getTxnId());
            if (existing != null) {
                return existing;
            }
            Instant now = clock.instant();
            Account source = ledger.findAccount(request.getFromAccountNumber());
            if (source != null && !source.getOwnerUid().equals(request.getSenderUid())) {
                source = null;
            }
            return fail(request, fee, failure, now, DateUtils.toLocalDate(now), source);
        });
    }

    private TransferResult fail(TransferRequest request, long fee, TransferFailure failure, Instant now, LocalDate today,
                                @Nullable Account source) {
        String refCode = nextRefCode(today, request.getTxnId());
        if (source != null) {
            Transaction.Type type = request.getRecipient().isInternal()
                    ? Transaction.Type.TRANSFER_INTERNAL : Transaction.Type.TRANSFER_EXTERNAL;
            ledger.addTransaction(new Transaction.Builder(request.getTxnId() + "-out", source.getNumber(), type,
                    Transaction.Direction.OUT, "Chuyển cho " + request.getRecipient().getName(),
                    Math.max(request.getAmount(), 0), Transaction.Status.FAILED, now)
                    .txnId(request.getTxnId()).refCode(refCode).failure(failure).build());
        }
        TransferResult result = TransferResult.failed(request, failure, refCode, fee, now);
        ledger.saveResult(result);
        return result;
    }

    private String nextRefCode(LocalDate day, String txnId) {
        return ledger.newRefCode(day, txnId);
    }

    /** "3344345334" thành "3344 ••• 334". */
    private static String mask(String number) {
        if (number.length() < 8) {
            return number;
        }
        return number.substring(0, 4) + " ••• " + number.substring(number.length() - 3);
    }
}
