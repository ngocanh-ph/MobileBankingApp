package com.example.mobilebanking.domain.repository.banking;

import com.example.mobilebanking.domain.model.banking.GatewayResult;
import androidx.annotation.NonNull;

import java.util.Map;

/**
 * Strategy cho cổng nạp tiền (Architecture mục 2, nguyên tắc 3). Hiện là mock giả lập VNPay; bản thật (VNPay sandbox)
 * cài đặt cùng interface. Cổng không bao giờ tự cộng tiền: chỉ tạo URL thanh toán và kiểm tra kết quả trả về; việc
 * cộng tiền do use case làm sau khi {@link #verifyReturn} xác nhận chữ ký (Security and Data Model, T13).
 */
public interface PaymentGateway {

    /** URL trang thanh toán của cổng cho khoản nạp {@code amount} (VND) với mã tham chiếu {@code txnId}. */
    @NonNull
    String createPaymentUrl(long amount, @NonNull String txnId);

    /**
     * Kiểm tra tham số cổng trả về qua return URL: chữ ký HMAC SHA512, mã TMN và các trường bắt buộc. Chữ ký sai thì
     * {@link GatewayResult#isSignatureValid()} là false và các trường khác không được tin.
     */
    @NonNull
    GatewayResult verifyReturn(@NonNull Map<String, String> params);
}
