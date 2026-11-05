package com.example.mobilebanking.data;

import androidx.annotation.NonNull;

import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.domain.payment.GatewayResult;
import com.example.mobilebanking.domain.payment.PaymentGateway;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Cổng nạp tiền VNPay sandbox thật: dựng URL tới {@link #PAYMENT_ENDPOINT} ký HMAC SHA512 theo tài liệu VNPay và kiểm
 * tra kết quả trả về ở {@link #RETURN_URL} (địa chỉ giả, WebView chặn lại nên không tải trang thật). Chỉ coi là thành
 * công khi chữ ký, mã TMN, số tiền hợp lệ và cả vnp_ResponseCode lẫn vnp_TransactionStatus đều là "00". Khóa đọc từ
 * local.properties qua BuildConfig, không hardcode và không bao giờ ghi log; thiếu khóa thì ném
 * {@link IllegalStateException}. Không có IPN (Security and Data Model, T13).
 */
public class VnPaySandboxGateway implements PaymentGateway {

    public static final String PAYMENT_ENDPOINT = "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html";
    public static final String RETURN_URL = "https://mavbank.app/vnpay-return";

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final long EXPIRE_SECONDS = 15 * 60;
    // VNPay bắt buộc có IP khách; app không có server nên dùng địa chỉ cố định hợp lệ
    private static final String CLIENT_IP = "127.0.0.1";

    private final String tmnCode;
    private final String hashSecret;
    private final Clock clock;

    public VnPaySandboxGateway(@NonNull String tmnCode, @NonNull String hashSecret, @NonNull Clock clock) {
        this.tmnCode = tmnCode;
        this.hashSecret = hashSecret;
        this.clock = clock;
    }

    public boolean isConfigured() {
        return !tmnCode.isEmpty() && !hashSecret.isEmpty();
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new IllegalStateException("Thiếu VNPAY_TMN_CODE hoặc VNPAY_HASH_SECRET trong local.properties");
        }
    }

    /** Hình thức thanh toán duy nhất của app: VNPAY QR (vnp_BankCode theo tài liệu VNPay) nên khách vào thẳng trang quét mã. */
    static final String BANK_CODE_VNPAY_QR = "VNPAYQR";

    /** vnp_TxnRef chính là txnId của use case nên cũng là khóa idempotent khi cộng tiền. */
    @NonNull
    @Override
    public String createPaymentUrl(long amount, @NonNull String txnId) {
        requireConfigured();
        Instant now = clock.instant();
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", tmnCode);
        params.put("vnp_Amount", Long.toString(Math.multiplyExact(amount, 100L)));
        params.put("vnp_BankCode", BANK_CODE_VNPAY_QR);
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnId);
        params.put("vnp_OrderInfo", "Nap tien vao tai khoan MAV Bank");
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", RETURN_URL);
        params.put("vnp_IpAddr", CLIENT_IP);
        params.put("vnp_CreateDate", DATE.format(now.atZone(DateUtils.VIETNAM)));
        params.put("vnp_ExpireDate", DATE.format(now.plusSeconds(EXPIRE_SECONDS).atZone(DateUtils.VIETNAM)));
        return PAYMENT_ENDPOINT + "?" + VnPaySigner.hashData(params) + "&" + VnPaySigner.SECURE_HASH + "="
                + VnPaySigner.sign(hashSecret, params);
    }

    @NonNull
    @Override
    public GatewayResult verifyReturn(@NonNull Map<String, String> params) {
        requireConfigured();
        String received = params.get(VnPaySigner.SECURE_HASH);
        if (received == null || received.isEmpty()) {
            return GatewayResult.invalid();
        }
        // hashData đã bỏ vnp_SecureHash và vnp_SecureHashType khỏi chuỗi tính
        if (!VnPaySigner.matches(VnPaySigner.sign(hashSecret, new LinkedHashMap<>(params)), received)
                || !tmnCode.equals(params.get("vnp_TmnCode"))) {
            return GatewayResult.invalid();
        }
        String txnRef = params.get("vnp_TxnRef");
        String code = params.get("vnp_ResponseCode");
        long amountX100;
        try {
            amountX100 = Long.parseLong(params.get("vnp_Amount"));
        } catch (NumberFormatException e) {
            return GatewayResult.invalid();
        }
        if (txnRef == null || code == null || amountX100 % 100 != 0) {
            return GatewayResult.invalid();
        }
        String status = params.get("vnp_TransactionStatus");
        if ("00".equals(code) && !"00".equals(status)) {
            // Mã phản hồi 00 nhưng trạng thái giao dịch không phải 00 (hoặc thiếu): không coi là thành công
            code = status == null || status.isEmpty() ? "99" : status;
        }
        return GatewayResult.verified(code, txnRef, amountX100 / 100, params.get("vnp_TransactionNo"),
                params.get("vnp_BankCode"));
    }
}
