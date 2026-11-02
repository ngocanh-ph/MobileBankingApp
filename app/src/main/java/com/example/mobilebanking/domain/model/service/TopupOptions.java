package com.example.mobilebanking.domain.model.service;

import androidx.annotation.NonNull;

import java.util.List;

/** Nhà mạng và mệnh giá nạp điện thoại mà nhà cung cấp hỗ trợ, để giao diện dựng chip và ô mệnh giá. */
public interface TopupOptions {

    /** Mã nhà mạng theo thứ tự hiển thị ("VIETTEL", "VINAPHONE", "MOBIFONE"). */
    @NonNull
    List<String> carriers();

    /** Mệnh giá (VND) theo thứ tự hiển thị. */
    @NonNull
    List<Long> denominations();

    /** Chiết khấu (VND) khi nạp mệnh giá này. */
    long discountFor(long denomination);
}
