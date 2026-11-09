package com.example.mobilebanking.domain.service.payment;

import androidx.annotation.NonNull;

import java.util.Map;

/**
 * Chỉ dành cho cổng mock: trang thanh toán giả không giữ được khóa nên phần "máy chủ cổng" ký kết quả giùm. Cổng thật
 * (VNPay sandbox) tự ký ở phía VNPay nên không cần interface này.
 */
public interface GatewayReturnSimulator {

    /** Ký tham số kết quả (chưa ký) như máy chủ cổng sẽ làm. */
    @NonNull
    Map<String, String> signReturn(@NonNull Map<String, String> params);
}
