package com.example.mobilebanking.data.simulation;

import com.example.mobilebanking.data.banking.VnPaySigner;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.banking.GatewayReturnSimulator;

import java.util.Map;
import java.util.TreeMap;

/**
 * Phần "máy chủ VNPay" của mock: trang thanh toán giả chạy ngoài app nên không giữ được khóa; khi khách bấm Thanh toán
 * ở trang giả, app chuyển các tham số kết quả (chưa ký) cho lớp này để ký bằng hashSecret như máy chủ VNPay thật làm
 * rồi mới đưa vào {@link SimulatedPaymentGateway#verifyReturn}. Lớp này CHỈ tồn tại cho mock, bản VNPay thật không có.
 */
public class SimulatedVnPayServer implements GatewayReturnSimulator {

    private final String tmnCode;
    private final String hashSecret;

    public SimulatedVnPayServer(@NonNull String tmnCode, @NonNull String hashSecret) {
        this.tmnCode = tmnCode;
        this.hashSecret = hashSecret;
    }

    /** Thêm mã TMN, bỏ chữ ký cũ nếu có và ký lại toàn bộ tham số vnp_. */
    @NonNull
    @Override
    public Map<String, String> signReturn(@NonNull Map<String, String> params) {
        if (tmnCode.isEmpty() || hashSecret.isEmpty()) {
            throw new IllegalStateException("Thiếu VNPAY_TMN_CODE hoặc VNPAY_HASH_SECRET trong local.properties");
        }
        Map<String, String> signed = new TreeMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (entry.getKey().startsWith("vnp_") && !VnPaySigner.SECURE_HASH.equals(entry.getKey())
                    && !VnPaySigner.SECURE_HASH_TYPE.equals(entry.getKey())) {
                signed.put(entry.getKey(), entry.getValue());
            }
        }
        signed.put("vnp_TmnCode", tmnCode);
        signed.put(VnPaySigner.SECURE_HASH, VnPaySigner.sign(hashSecret, signed));
        return signed;
    }
}
