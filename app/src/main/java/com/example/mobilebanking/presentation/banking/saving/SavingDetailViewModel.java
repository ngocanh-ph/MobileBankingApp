package com.example.mobilebanking.presentation.banking.saving;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountType;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.repository.banking.AccountRepository;
import com.example.mobilebanking.domain.repository.banking.InterestRateRepository;
import com.example.mobilebanking.domain.repository.banking.PolicyRepository;
import com.example.mobilebanking.domain.rules.banking.DemandRate;
import com.example.mobilebanking.domain.rules.banking.InterestCalculator;
import com.example.mobilebanking.domain.rules.banking.MonthlyInterestSchedule;

import java.util.List;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Chi tiết sổ tiết kiệm: mọi số tính từ công thức lãi (không lưu), cập nhật khi sổ đổi (ví dụ vừa tất toán). */
public class SavingDetailViewModel extends ViewModel {

    /** Trạng thái hiển thị của một sổ tiết kiệm. */
    public static final class State {
        public final Account account;
        public final long principal;
        public final double annualRatePercent;
        public final LocalDate start;
        public final LocalDate maturity;
        public final long monthlyInterest;
        public final long totalInterest;
        public final long daysLeft;
        public final int progressPercent;
        public final boolean settled;
        public final boolean matured;
        /** Số tiền nhận khi tất toán trước hạn hôm nay (gốc + lãi không kỳ hạn); null nếu chưa có policy hoặc đã tất toán. */
        @Nullable
        public final Long earlyInterest;
        public final long daysHeld;
        public final double demandRatePercent;
        /** Lãi từng tháng đến đáo hạn (tính từ công thức, không lưu). */
        public final List<MonthlyInterestSchedule.Row> months;
        public final LocalDate today;

        State(@NonNull Account account, long principal, double rate, @NonNull LocalDate start,
              @NonNull LocalDate maturity, long monthlyInterest, long totalInterest, long daysLeft, int progress,
              boolean settled, boolean matured, @Nullable Long earlyInterest, long daysHeld, double demandRate,
              @NonNull List<MonthlyInterestSchedule.Row> months, @NonNull LocalDate today) {
            this.account = account;
            this.principal = principal;
            this.annualRatePercent = rate;
            this.start = start;
            this.maturity = maturity;
            this.monthlyInterest = monthlyInterest;
            this.totalInterest = totalInterest;
            this.daysLeft = daysLeft;
            this.progressPercent = progress;
            this.settled = settled;
            this.matured = matured;
            this.earlyInterest = earlyInterest;
            this.daysHeld = daysHeld;
            this.demandRatePercent = demandRate;
            this.months = months;
            this.today = today;
        }

        public long totalAtMaturity() {
            return principal + totalInterest;
        }
    }

    private final MutableLiveData<String> number = new MutableLiveData<>();
    private final LiveData<Resource<Account>> account;
    private final LiveData<Resource<Policy>> policy;
    private final InterestRateRepository interestRates;
    private final MediatorLiveData<Resource<State>> state = new MediatorLiveData<>();

    public SavingDetailViewModel(@NonNull AccountRepository accounts, @NonNull PolicyRepository policyRepository,
                                 @NonNull InterestRateRepository interestRates) {
        this.interestRates = interestRates;
        account = Transformations.switchMap(number, accounts::getAccount);
        policy = policyRepository.getPolicy();
        state.addSource(account, r -> recompute());
        state.addSource(policy, r -> recompute());
    }

    /** Bỏ qua nếu đã tải đúng sổ này (xoay màn hình không tải lại). */
    public void load(@NonNull String savingNumber) {
        if (!savingNumber.equals(number.getValue())) {
            number.setValue(savingNumber);
        }
    }

    @NonNull
    public LiveData<Resource<State>> getState() {
        return state;
    }

    private void recompute() {
        Resource<Account> resource = account.getValue();
        if (resource == null || resource.status == Resource.Status.LOADING) {
            return;
        }
        if (resource.status == Resource.Status.ERROR || resource.data == null
                || resource.data.getType() != AccountType.SAVING) {
            state.setValue(Resource.error("not-found"));
            return;
        }
        Account saving = resource.data;
        LocalDate today = LocalDate.now(DateUtils.VIETNAM);
        LocalDate start = saving.getSavingStartDate();
        LocalDate maturity = saving.getMaturityDate();
        double rate = saving.getAnnualRatePercent() == null ? 0 : saving.getAnnualRatePercent();
        int term = saving.getTermMonths() == null ? 0 : saving.getTermMonths();
        if (start == null || maturity == null) {
            state.setValue(Resource.error("not-found"));
            return;
        }
        long principal = saving.getSavingPrincipal();
        long totalDays = Math.max(1, ChronoUnit.DAYS.between(start, maturity));
        long held = InterestCalculator.daysHeld(start, maturity, today);
        int progress = saving.isSettled() ? 100 : (int) Math.min(100, held * 100 / totalDays);
        Resource<Policy> policyResource = policy.getValue();
        Policy p = policyResource != null && policyResource.status == Resource.Status.SUCCESS
                ? policyResource.data : null;
        Long early = null;
        double demand = DemandRate.resolve(interestRates,
                p == null ? Policy.SIMULATED_DEMAND_RATE_PERCENT : p.getDemandRatePercent());
        if (p != null && !saving.isSettled()) {
            early = InterestCalculator.earlyWithdrawalInterest(principal, demand, rate, start, maturity, today);
        }
        state.setValue(Resource.success(new State(saving, principal, rate, start, maturity,
                InterestCalculator.estimatedPerMonth(principal, rate, start, term),
                InterestCalculator.interestAtMaturity(principal, rate, start, term),
                ChronoUnit.DAYS.between(today, maturity), progress, saving.isSettled(), !today.isBefore(maturity),
                early, held, demand, MonthlyInterestSchedule.build(principal, rate, start, term), today)));
    }
}
