package com.example.mobilebanking.history.domain;

import com.example.mobilebanking.auth.domain.AuthMethod;
import com.example.mobilebanking.transfer.domain.TransferFailure;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;

/**
 * Một dòng giao dịch trong lịch sử của MỘT tài khoản. Bất biến. {@code amount} luôn dương (VND, long); chiều
 * vào/ra nằm ở {@code direction}. Một lần chuyển tiền nội bộ tạo hai dòng cùng {@code txnId}: dòng OUT ở tài khoản
 * gửi và dòng IN ở tài khoản nhận; chuyển liên ngân hàng chỉ có dòng OUT. Các trường mã tham chiếu, phí, phương thức
 * xác thực và số dư sau giao dịch lấy theo Security and Data Model B4.
 */
public final class Transaction {

    public enum Type { TRANSFER_INTERNAL, TRANSFER_EXTERNAL, DEPOSIT, WITHDRAW, BILL_PAYMENT, TOPUP, CHECKOUT, LOAN_REPAYMENT, INTEREST_CREDIT }

    public enum Direction { IN, OUT }

    public enum Status { PENDING, SUCCESS, FAILED, REVERSED }

    private final String id;
    private final String txnId;
    private final String accountNumber;
    private final Type type;
    private final Direction direction;
    private final String description;
    private final long amount;
    private final long fee;
    private final Status status;
    private final Instant createdAt;
    private final String refCode;
    private final AuthMethod authMethod;
    private final Long fromBalanceAfter;
    private final Long toBalanceAfter;
    private final TransferFailure failure;
    private final String orderId;

    private Transaction(@NonNull Builder b) {
        if (b.amount < 0) {
            throw new IllegalArgumentException("amount phải >= 0, chiều vào/ra đặt ở direction");
        }
        this.id = b.id;
        this.txnId = b.txnId == null ? b.id : b.txnId;
        this.accountNumber = b.accountNumber;
        this.type = b.type;
        this.direction = b.direction;
        this.description = b.description;
        this.amount = b.amount;
        this.fee = b.fee;
        this.status = b.status;
        this.createdAt = b.createdAt;
        this.refCode = b.refCode;
        this.authMethod = b.authMethod;
        this.fromBalanceAfter = b.fromBalanceAfter;
        this.toBalanceAfter = b.toBalanceAfter;
        this.failure = b.failure;
        this.orderId = b.orderId;
    }

    /** Dòng giao dịch đơn giản (dữ liệu có sẵn), không có thông tin xác thực/phí. */
    public Transaction(@NonNull String id, @NonNull String accountNumber, @NonNull Type type,
                       @NonNull Direction direction, @NonNull String description, long amount,
                       @NonNull Status status, @NonNull Instant createdAt) {
        this(new Builder(id, accountNumber, type, direction, description, amount, status, createdAt));
    }

    /** Id của dòng này (duy nhất trong lịch sử). */
    @NonNull
    public String getId() {
        return id;
    }

    /** Id giao dịch (idempotency key, UUID); hai dòng của một lần chuyển nội bộ dùng chung. */
    @NonNull
    public String getTxnId() {
        return txnId;
    }

    @NonNull
    public String getAccountNumber() {
        return accountNumber;
    }

    @NonNull
    public Type getType() {
        return type;
    }

    @NonNull
    public Direction getDirection() {
        return direction;
    }

    /** Nội dung hiển thị: "Chuyển cho Minh Khoa", "Tiền điện EVN". */
    @NonNull
    public String getDescription() {
        return description;
    }

    public long getAmount() {
        return amount;
    }

    /** Phí giao dịch (VND); 0 nếu miễn phí hoặc là dòng bên nhận. */
    public long getFee() {
        return fee;
    }

    @NonNull
    public Status getStatus() {
        return status;
    }

    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Mã tham chiếu hiển thị cho người dùng ("MAV20261014001"); null với dữ liệu cũ. */
    @Nullable
    public String getRefCode() {
        return refCode;
    }

    @Nullable
    public AuthMethod getAuthMethod() {
        return authMethod;
    }

    /** Số dư tài khoản gửi sau giao dịch (dùng cho sao kê). */
    @Nullable
    public Long getFromBalanceAfter() {
        return fromBalanceAfter;
    }

    /** Số dư tài khoản nhận sau giao dịch; null nếu bên nhận ngoài hệ thống. */
    @Nullable
    public Long getToBalanceAfter() {
        return toBalanceAfter;
    }

    /** Lý do thất bại khi status = FAILED. */
    @Nullable
    public TransferFailure getFailure() {
        return failure;
    }

    /** Id đơn tiện ích (orders) nếu đây là thanh toán hóa đơn, nạp điện thoại hoặc mua vé/hàng; null với loại khác. */
    @Nullable
    public String getOrderId() {
        return orderId;
    }

    /** Bộ dựng cho dòng giao dịch đầy đủ thông tin. */
    public static final class Builder {
        private final String id;
        private final String accountNumber;
        private final Type type;
        private final Direction direction;
        private final String description;
        private final long amount;
        private final Status status;
        private final Instant createdAt;
        private String txnId;
        private long fee;
        private String refCode;
        private AuthMethod authMethod;
        private Long fromBalanceAfter;
        private Long toBalanceAfter;
        private TransferFailure failure;
        private String orderId;

        public Builder(@NonNull String id, @NonNull String accountNumber, @NonNull Type type,
                       @NonNull Direction direction, @NonNull String description, long amount,
                       @NonNull Status status, @NonNull Instant createdAt) {
            this.id = id;
            this.accountNumber = accountNumber;
            this.type = type;
            this.direction = direction;
            this.description = description;
            this.amount = amount;
            this.status = status;
            this.createdAt = createdAt;
        }

        public Builder txnId(@NonNull String value) {
            txnId = value;
            return this;
        }

        public Builder fee(long value) {
            fee = value;
            return this;
        }

        public Builder refCode(@Nullable String value) {
            refCode = value;
            return this;
        }

        public Builder authMethod(@Nullable AuthMethod value) {
            authMethod = value;
            return this;
        }

        public Builder fromBalanceAfter(@Nullable Long value) {
            fromBalanceAfter = value;
            return this;
        }

        public Builder toBalanceAfter(@Nullable Long value) {
            toBalanceAfter = value;
            return this;
        }

        public Builder failure(@Nullable TransferFailure value) {
            failure = value;
            return this;
        }

        public Builder orderId(@Nullable String value) {
            orderId = value;
            return this;
        }

        public Transaction build() {
            return new Transaction(this);
        }
    }
}
