package com.example.mobilebanking.domain.repository.banking;

import com.example.mobilebanking.domain.model.banking.InterestRate;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import java.time.Instant;
import java.util.List;

/** Lãi suất tiết kiệm theo kỳ hạn (interestRates). Cán bộ chỉnh được; mỗi lần chỉnh phải ghi audit log. */
public interface InterestRateRepository {

    /** Các kỳ hạn đang có, sắp theo số tháng tăng dần; phát lại khi có chỉnh sửa. */
    @NonNull
    LiveData<List<InterestRate>> ratesLive();

    @NonNull
    List<InterestRate> getRates();

    @Nullable
    InterestRate find(int termMonths);

    /** Đặt lãi suất mới cho một kỳ hạn đã có; trả false nếu kỳ hạn không tồn tại. */
    boolean update(int termMonths, double annualRatePercent, @NonNull String updatedBy, @NonNull Instant at);
}
