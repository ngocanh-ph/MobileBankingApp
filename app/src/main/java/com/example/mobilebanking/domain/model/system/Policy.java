package com.example.mobilebanking.domain.model.system;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.transaction.FeeTable;
import com.example.mobilebanking.domain.service.face.FaceMath;

/**
 * Chính sách MAV Bank (document policy/main trong Firestore, Officer chỉnh được): ngưỡng sinh trắc,
 * hạn mức mặc định, hạn mức liên ngân hàng, bảng phí và cấu hình khóa tạm. Bất biến; tiền là long (VND).
 */
public final class Policy {

    private final long biometricPerTxn;
    private final long biometricDaily;
    private final long defaultPerTxnLimit;
    private final long defaultDailyLimit;
    private final long interbankMaxPerTxn;
    private final FeeTable feeTable;
    private final int otpMaxAttempts;
    private final int lockMinutes;
    private final double demandRatePercent;
    private final double faceMatchThreshold;

    /** Lãi suất không kỳ hạn mô phỏng (%/năm), dùng khi rút sổ tiết kiệm trước hạn. */
    public static final double SIMULATED_DEMAND_RATE_PERCENT = 0.5;

    public Policy(long biometricPerTxn, long biometricDaily, long defaultPerTxnLimit, long defaultDailyLimit,
                  long interbankMaxPerTxn, @NonNull FeeTable feeTable, int otpMaxAttempts, int lockMinutes) {
        this(biometricPerTxn, biometricDaily, defaultPerTxnLimit, defaultDailyLimit, interbankMaxPerTxn, feeTable,
                otpMaxAttempts, lockMinutes, SIMULATED_DEMAND_RATE_PERCENT);
    }

    public Policy(long biometricPerTxn, long biometricDaily, long defaultPerTxnLimit, long defaultDailyLimit,
                  long interbankMaxPerTxn, @NonNull FeeTable feeTable, int otpMaxAttempts, int lockMinutes,
                  double demandRatePercent) {
        this(biometricPerTxn, biometricDaily, defaultPerTxnLimit, defaultDailyLimit, interbankMaxPerTxn, feeTable,
                otpMaxAttempts, lockMinutes, demandRatePercent, FaceMath.DEFAULT_MATCH_THRESHOLD);
    }

    public Policy(long biometricPerTxn, long biometricDaily, long defaultPerTxnLimit, long defaultDailyLimit,
                  long interbankMaxPerTxn, @NonNull FeeTable feeTable, int otpMaxAttempts, int lockMinutes,
                  double demandRatePercent, double faceMatchThreshold) {
        this.biometricPerTxn = biometricPerTxn;
        this.biometricDaily = biometricDaily;
        this.defaultPerTxnLimit = defaultPerTxnLimit;
        this.defaultDailyLimit = defaultDailyLimit;
        this.interbankMaxPerTxn = interbankMaxPerTxn;
        this.feeTable = feeTable;
        this.otpMaxAttempts = otpMaxAttempts;
        this.lockMinutes = lockMinutes;
        this.demandRatePercent = demandRatePercent;
        this.faceMatchThreshold = FaceMath.sanitizeThreshold(faceMatchThreshold);
    }

    /**
     * Chính sách mặc định dùng cho dữ liệu mock và test. CÁC SỐ PHÍ LÀ SỐ MÔ PHỎNG (liên ngân hàng 1.100 ₫
     * dưới 10 triệu, 5.500 ₫ từ 10 triệu; nội bộ miễn phí), không phải biểu phí ngân hàng thật. Ngưỡng sinh trắc
     * theo QĐ 2345/QĐ-NHNN: 10 triệu một lần, 20 triệu một ngày.
     */
    @NonNull
    public static Policy simulatedDefault() {
        java.util.List<FeeTable.Tier> tiers = java.util.Arrays.asList(
                new FeeTable.Tier(0L, 1_100L),
                new FeeTable.Tier(10_000_000L, 5_500L));
        return new Policy(10_000_000L, 20_000_000L, 500_000_000L, 1_000_000_000L, 500_000_000L,
                new FeeTable(0L, tiers), 5, 15);
    }

    /** Giao dịch lớn hơn mức này (một lần) cần sinh trắc học. */
    public long getBiometricPerTxn() {
        return biometricPerTxn;
    }

    /** Tổng giao dịch trong ngày lớn hơn mức này cần sinh trắc học. */
    public long getBiometricDaily() {
        return biometricDaily;
    }

    public long getDefaultPerTxnLimit() {
        return defaultPerTxnLimit;
    }

    public long getDefaultDailyLimit() {
        return defaultDailyLimit;
    }

    /** Tối đa một giao dịch liên ngân hàng (Napas mô phỏng). */
    public long getInterbankMaxPerTxn() {
        return interbankMaxPerTxn;
    }

    @NonNull
    public FeeTable getFeeTable() {
        return feeTable;
    }

    public int getOtpMaxAttempts() {
        return otpMaxAttempts;
    }

    public int getLockMinutes() {
        return lockMinutes;
    }

    /** Lãi suất không kỳ hạn (%/năm) áp cho sổ tiết kiệm rút trước hạn (Product Definition mục 7). */
    public double getDemandRatePercent() {
        return demandRatePercent;
    }

    /**
     * Ngưỡng cosine để coi hai khuôn mặt là cùng một người (eKYC). Cấu hình ở policy/main.faceMatchThreshold; giá trị
     * ngoài (0, 1] bị thay bằng {@link FaceMath#DEFAULT_MATCH_THRESHOLD}.
     */
    public double getFaceMatchThreshold() {
        return faceMatchThreshold;
    }
}
