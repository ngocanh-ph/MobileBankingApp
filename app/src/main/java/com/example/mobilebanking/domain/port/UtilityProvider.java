package com.example.mobilebanking.domain.port;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.transaction.Quote;
import com.example.mobilebanking.domain.model.transaction.Receipt;
import com.example.mobilebanking.domain.model.utility.Order;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.domain.model.utility.UtilityRequest;

/**
 * Strategy cho nhà cung cấp tiện ích (Architecture mục 2, nguyên tắc 3). Hiện là bản mock (dữ liệu giả, thanh toán vẫn
 * trừ tiền thật trong hệ thống); thay bằng API thật chỉ cần đổi lớp cài đặt. Hai bước:
 * <ol>
 *   <li>{@link #lookup}: tra cứu và báo giá, không đổi trạng thái gì;</li>
 *   <li>{@link #fulfill}: gọi SAU KHI đã kiểm tra thanh toán hợp lệ, để giữ chỗ/đánh dấu đã thanh toán và sinh mã.</li>
 * </ol>
 * Cả hai ném {@link ProviderException} khi từ chối.
 */
public interface UtilityProvider {

    boolean supports(@NonNull ServiceType type);

    @NonNull
    Quote lookup(@NonNull UtilityRequest request);

    @NonNull
    Receipt fulfill(@NonNull Order order);
}
