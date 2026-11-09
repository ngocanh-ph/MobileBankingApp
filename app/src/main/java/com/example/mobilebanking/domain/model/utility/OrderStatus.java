package com.example.mobilebanking.domain.model.utility;

/** Trạng thái đơn tiện ích. Đơn chỉ được tạo sau khi thanh toán thành công nên hiện chỉ dùng SUCCESS; để sẵn cho hoàn tiền. */
public enum OrderStatus {
    PENDING,
    SUCCESS,
    FAILED,
    REFUNDED
}
