package com.example.mobilebanking.data.simulation;

import com.example.mobilebanking.data.banking.VnPaySigner;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.banking.GatewayResult;
import com.example.mobilebanking.domain.repository.banking.PaymentGateway;

import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Cổng nạp tiền giả lập VNPay (phía ứng dụng): {@link #createPaymentUrl} dựng URL tới trang thanh toán giả đặt trong
 * assets, ký bằng HMAC SHA512 như VNPay; {@link #verifyReturn} kiểm tra chữ ký kết quả trả về bằng cùng hashSecret.
 * Khóa (tmnCode, hashSecret) đọc từ local.properties qua BuildConfig, không hardcode trong mã; thiếu khóa thì ném
 * {@link IllegalStateException}. Số tiền theo đơn vị x100 như VNPay (vnp_Amount).
 */
public class SimulatedPaymentGateway implements PaymentGateway {

    public static final String RETURN_URL = "mavbank://vnpay/return";
    public static final String PAYMENT_PAGE = "file:///android_asset/mock_vnpay/pay.html";

    private static final DateTimeFormatter CREATE_DATE = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final String tmnCode;
    private final String hashSecret;
    private final Clock clock;

    public SimulatedPaymentGateway(@NonNull String tmnCode, @NonNull String hashSecret, @NonNull Clock clock) {
        this.tmnCode = tmnCode;
        this.hashSecret = hashSecret;
        this.clock = clock;
    }

    private void requireConfigured() {
        if (tmnCode.isEmpty() || hashSecret.isEmpty()) {
            throw new IllegalStateException("Thiếu VNPAY_TMN_CODE hoặc VNPAY_HASH_SECRET trong local.properties");
        }
    }

    @NonNull
    @Override
    public String createPaymentUrl(long amount, @NonNull String txnId) {
        requireConfigured();
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", tmnCode);
        params.put("vnp_Amount", Long.toString(Math.multiplyExact(amount, 100L)));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnId);
        params.put("vnp_OrderInfo", "Nap tien vao tai khoan MAV Bank");
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", RETURN_URL);
        params.put("vnp_CreateDate", CREATE_DATE.format(clock.instant().atZone(DateUtils.VIETNAM)));
        params.put(VnPaySigner.SECURE_HASH, VnPaySigner.sign(hashSecret, params));
        StringBuilder url = new StringBuilder(PAYMENT_PAGE).append('?');
        boolean first = true;
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (!first) {
                url.append('&');
            }
            first = false;
            url.append(entry.getKey()).append('=').append(VnPaySigner.encode(entry.getValue()));
        }
        return url.toString();
    }

    @NonNull
    @Override
    public GatewayResult verifyReturn(@NonNull Map<String, String> params) {
        requireConfigured();
        String received = params.get(VnPaySigner.SECURE_HASH);
        if (received == null || received.isEmpty()) {
            return GatewayResult.invalid();
        }
        Map<String, String> copy = new LinkedHashMap<>(params);
        if (!VnPaySigner.matches(VnPaySigner.sign(hashSecret, copy), received)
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
        return GatewayResult.verified(code, txnRef, amountX100 / 100, params.get("vnp_TransactionNo"),
                params.get("vnp_BankCode"));
    }
}
