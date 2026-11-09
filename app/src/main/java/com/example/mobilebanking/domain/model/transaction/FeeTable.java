package com.example.mobilebanking.domain.model.transaction;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Bảng phí chuyển tiền (config, Officer chỉnh được). Chuyển nội bộ một mức phí cố định;
 * liên ngân hàng tính theo bậc thang: mỗi bậc có số tiền tối thiểu (tính cả mốc) và mức phí.
 * Tiền là long (VND).
 */
public final class FeeTable {

    /** Một bậc phí liên ngân hàng: áp dụng cho số tiền từ {@code minAmount} trở lên. */
    public static final class Tier {
        private final long minAmount;
        private final long fee;

        public Tier(long minAmount, long fee) {
            if (minAmount < 0 || fee < 0) {
                throw new IllegalArgumentException("Bậc phí không được âm");
            }
            this.minAmount = minAmount;
            this.fee = fee;
        }

        public long getMinAmount() {
            return minAmount;
        }

        public long getFee() {
            return fee;
        }
    }

    private final long internalFee;
    private final List<Tier> externalTiers;

    public FeeTable(long internalFee, @NonNull List<Tier> externalTiers) {
        if (internalFee < 0) {
            throw new IllegalArgumentException("Phí nội bộ không được âm");
        }
        if (externalTiers.isEmpty()) {
            throw new IllegalArgumentException("Cần ít nhất một bậc phí liên ngân hàng");
        }
        List<Tier> sorted = new ArrayList<>(externalTiers);
        Collections.sort(sorted, Comparator.comparingLong(Tier::getMinAmount));
        if (sorted.get(0).getMinAmount() != 0) {
            throw new IllegalArgumentException("Bậc phí đầu tiên phải bắt đầu từ 0");
        }
        this.internalFee = internalFee;
        this.externalTiers = Collections.unmodifiableList(sorted);
    }

    public long getInternalFee() {
        return internalFee;
    }

    /** Các bậc phí liên ngân hàng, sắp tăng dần theo số tiền tối thiểu. */
    @NonNull
    public List<Tier> getExternalTiers() {
        return externalTiers;
    }
}
