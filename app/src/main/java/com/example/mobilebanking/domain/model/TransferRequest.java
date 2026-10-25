package com.example.mobilebanking.domain.model;

import androidx.annotation.NonNull;

/**
 * Yêu cầu chuyển tiền do giao diện gửi lên. {@code txnId} (UUID do client sinh) là idempotency key: gửi lại cùng
 * txnId không bao giờ trừ tiền hai lần. {@code otpVerified}/{@code faceVerified} là kết quả các bước xác thực đã làm.
 */
public final class TransferRequest {

    private final String txnId;
    private final String senderUid;
    private final String senderName;
    private final String fromAccountNumber;
    private final Recipient recipient;
    private final long amount;
    private final String note;
    private final boolean otpVerified;
    private final boolean faceVerified;
    private final boolean newDevice;
    private final boolean fingerprintVerified;

    public TransferRequest(@NonNull String txnId, @NonNull String senderUid, @NonNull String senderName,
                           @NonNull String fromAccountNumber, @NonNull Recipient recipient, long amount,
                           @NonNull String note, boolean otpVerified, boolean faceVerified, boolean newDevice) {
        this(txnId, senderUid, senderName, fromAccountNumber, recipient, amount, note, otpVerified, faceVerified,
                newDevice, false);
    }

    private TransferRequest(@NonNull String txnId, @NonNull String senderUid, @NonNull String senderName,
                            @NonNull String fromAccountNumber, @NonNull Recipient recipient, long amount,
                            @NonNull String note, boolean otpVerified, boolean faceVerified, boolean newDevice,
                            boolean fingerprintVerified) {
        this.fingerprintVerified = fingerprintVerified;
        this.txnId = txnId;
        this.senderUid = senderUid;
        this.senderName = senderName;
        this.fromAccountNumber = fromAccountNumber;
        this.recipient = recipient;
        this.amount = amount;
        this.note = note;
        this.otpVerified = otpVerified;
        this.faceVerified = faceVerified;
        this.newDevice = newDevice;
    }

    /**
     * Bản sao đánh dấu bước sinh trắc đã làm bằng vân tay (ghi OTP_FINGERPRINT thay vì OTP_FACE); chỉ có nghĩa khi
     * {@code faceVerified} (bước sinh trắc đạt) là true.
     */
    @NonNull
    public TransferRequest withFingerprint(boolean fingerprint) {
        return new TransferRequest(txnId, senderUid, senderName, fromAccountNumber, recipient, amount, note,
                otpVerified, faceVerified, newDevice, fingerprint);
    }

    public boolean isFingerprintVerified() {
        return fingerprintVerified;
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
    public String getSenderName() {
        return senderName;
    }

    @NonNull
    public String getFromAccountNumber() {
        return fromAccountNumber;
    }

    @NonNull
    public Recipient getRecipient() {
        return recipient;
    }

    public long getAmount() {
        return amount;
    }

    @NonNull
    public String getNote() {
        return note;
    }

    public boolean isOtpVerified() {
        return otpVerified;
    }

    public boolean isFaceVerified() {
        return faceVerified;
    }

    /** Thiết bị mới đối với việc chuyển tiền (lần đầu hoặc khác thiết bị lần trước). */
    public boolean isNewDevice() {
        return newDevice;
    }
}
