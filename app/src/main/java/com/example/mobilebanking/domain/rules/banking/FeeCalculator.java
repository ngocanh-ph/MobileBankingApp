package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.model.banking.FeeTable;
import androidx.annotation.NonNull;

/**
 * Tính phí chuyển tiền từ bảng phí trong Policy. Thuần Java, không phụ thuộc Android.
 * Lưu ý: số phí trong bản mock là số mô phỏng, không phải biểu phí của ngân hàng thật.
 */
public final class FeeCalculator {

    private final FeeTable table;

    public FeeCalculator(@NonNull FeeTable table) {
        this.table = table;
    }

    /**
     * Phí cho một giao dịch. Nội bộ MAV dùng phí nội bộ; liên ngân hàng dùng bậc có mốc tối thiểu
     * lớn nhất không vượt quá số tiền (mốc tính cả chính nó: đúng 10.000.000 thuộc bậc từ 10 triệu).
     */
    public long calculate(boolean internal, long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Số tiền không được âm");
        }
        if (internal) {
            return table.getInternalFee();
        }
        long fee = table.getExternalTiers().get(0).getFee();
        for (FeeTable.Tier tier : table.getExternalTiers()) {
            if (amount >= tier.getMinAmount()) {
                fee = tier.getFee();
            }
        }
        return fee;
    }

    /** Phí liên ngân hàng thấp nhất (dùng để hiển thị "Từ ... ₫" khi chưa biết số tiền). */
    public long minExternalFee() {
        long min = Long.MAX_VALUE;
        for (FeeTable.Tier tier : table.getExternalTiers()) {
            min = Math.min(min, tier.getFee());
        }
        return min;
    }
}
