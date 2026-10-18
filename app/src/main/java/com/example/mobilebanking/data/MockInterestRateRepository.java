package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.domain.model.InterestRate;
import com.example.mobilebanking.domain.repository.InterestRateRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Lãi suất tiết kiệm mock trong bộ nhớ, 5 kỳ hạn khớp Figma: không kỳ hạn (0) 0,5%, 1 tháng 3,6%, 3 tháng 4,6%,
 * 6 tháng 5,2%, 12 tháng 5,8%. Kỳ hạn 0 chỉ để cán bộ chỉnh, chưa mở được sổ không kỳ hạn (xem BACKLOG).
 */
public class MockInterestRateRepository implements InterestRateRepository {

    private final Object lock = new Object();
    private final List<InterestRate> rates = new ArrayList<>();
    private final MutableLiveData<List<InterestRate>> live;

    public MockInterestRateRepository(@NonNull Clock clock) {
        Instant now = clock.instant();
        rates.add(new InterestRate(0, 0.5, MockCustomerRepository.SEED_OFFICER_UID, now));
        rates.add(new InterestRate(1, 3.6, MockCustomerRepository.SEED_OFFICER_UID, now));
        rates.add(new InterestRate(3, 4.6, MockCustomerRepository.SEED_OFFICER_UID, now));
        rates.add(new InterestRate(6, 5.2, MockCustomerRepository.SEED_OFFICER_UID, now));
        rates.add(new InterestRate(12, 5.8, MockCustomerRepository.SEED_OFFICER_UID, now));
        live = new MutableLiveData<>(new ArrayList<>(rates));
    }

    @NonNull
    @Override
    public LiveData<List<InterestRate>> ratesLive() {
        return live;
    }

    @NonNull
    @Override
    public List<InterestRate> getRates() {
        synchronized (lock) {
            return new ArrayList<>(rates);
        }
    }

    @Nullable
    @Override
    public InterestRate find(int termMonths) {
        synchronized (lock) {
            for (InterestRate rate : rates) {
                if (rate.getTermMonths() == termMonths) {
                    return rate;
                }
            }
            return null;
        }
    }

    @Override
    public boolean update(int termMonths, double annualRatePercent, @NonNull String updatedBy, @NonNull Instant at) {
        synchronized (lock) {
            for (int i = 0; i < rates.size(); i++) {
                if (rates.get(i).getTermMonths() == termMonths) {
                    rates.set(i, new InterestRate(termMonths, annualRatePercent, updatedBy, at));
                    live.postValue(new ArrayList<>(rates));
                    return true;
                }
            }
            return false;
        }
    }
}
