package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Kết quả kiểm tra tham số cổng trả về. {@code signatureValid} false nghĩa là kết quả có thể bị giả mạo hoặc sửa:
 * mọi trường còn lại bị bỏ qua. {@code success} chỉ true khi chữ ký đúng và mã phản hồi là "00".
 */
public final class GatewayResult {

    private final boolean signatureValid;
    private final String responseCode;
    private final String txnRef;
    private final long amount;
    private final String transactionNo;
    private final String bankCode;

    private GatewayResult(boolean signatureValid, @Nullable String responseCode, @Nullable String txnRef, long amount,
                          @Nullable String transactionNo, @Nullable String bankCode) {
        this.signatureValid = signatureValid;
        this.responseCode = responseCode;
        this.txnRef = txnRef;
        this.amount = amount;
        this.transactionNo = transactionNo;
        this.bankCode = bankCode;
    }

    @NonNull
    public static GatewayResult invalid() {
        return new GatewayResult(false, null, null, 0, null, null);
    }

    @NonNull
    public static GatewayResult verified(@NonNull String responseCode, @NonNull String txnRef, long amount,
                                         @Nullable String transactionNo, @Nullable String bankCode) {
        return new GatewayResult(true, responseCode, txnRef, amount, transactionNo, bankCode);
    }

    public boolean isSignatureValid() {
        return signatureValid;
    }

    /** Chữ ký đúng và cổng báo thanh toán thành công (mã "00"). */
    public boolean isSuccess() {
        return signatureValid && "00".equals(responseCode);
    }

    /** Mã phản hồi của cổng ("00" thành công, "24" khách hủy...); null nếu chữ ký sai. */
    @Nullable
    public String getResponseCode() {
        return responseCode;
    }

    /** Mã tham chiếu giao dịch (txnId) cổng trả lại; null nếu chữ ký sai. */
    @Nullable
    public String getTxnRef() {
        return txnRef;
    }

    /** Số tiền theo VND (đã đổi từ đơn vị x100 của cổng); 0 nếu chữ ký sai. */
    public long getAmount() {
        return amount;
    }

    @Nullable
    public String getTransactionNo() {
        return transactionNo;
    }

    @Nullable
    public String getBankCode() {
        return bankCode;
    }
}
