package com.example.mobilebanking.data.payment;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.service.payment.GatewayReturnSimulator;

import java.util.Map;
import java.util.TreeMap;


public class MockVnPayServer implements GatewayReturnSimulator {

    private final String tmnCode;
    private final String hashSecret;

    public MockVnPayServer(@NonNull String tmnCode, @NonNull String hashSecret) {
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
