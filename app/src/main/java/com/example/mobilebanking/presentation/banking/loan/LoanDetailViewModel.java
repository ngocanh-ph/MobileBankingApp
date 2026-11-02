package com.example.mobilebanking.presentation.banking.loan;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountType;
import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.banking.InstallmentStatus;
import com.example.mobilebanking.domain.model.banking.LoanStatus;
import com.example.mobilebanking.domain.model.banking.RepaymentMethod;
import com.example.mobilebanking.domain.repository.banking.AccountRepository;
import com.example.mobilebanking.domain.usecase.banking.LoanRepaymentUseCase;

import java.util.List;

/** Chi tiết khoản vay: dư nợ, kỳ tới và lịch trả nợ; tự cập nhật sau khi trả nợ hoặc khi kỳ bị đánh dấu quá hạn. */
public class LoanDetailViewModel extends ViewModel {

    /** Trạng thái hiển thị của một khoản vay. */
    public static final class State {
        public final Account account;
        public final List<Installment> schedule;
        public final int paid;
        public final int total;
        @Nullable
        public final Installment next;
        public final boolean overdue;
        public final boolean paidOff;
        @Nullable
        public final RepaymentMethod method;

        State(@NonNull Account account, @NonNull List<Installment> schedule, int paid, int total,
              @Nullable Installment next, boolean overdue, boolean paidOff, @Nullable RepaymentMethod method) {
            this.account = account;
            this.schedule = schedule;
            this.paid = paid;
            this.total = total;
            this.next = next;
            this.overdue = overdue;
            this.paidOff = paidOff;
            this.method = method;
        }

        public int progressPercent() {
            return total == 0 ? 0 : paid * 100 / total;
        }
    }

    private final MutableLiveData<String> number = new MutableLiveData<>();
    private final LiveData<Resource<Account>> account;
    private final LiveData<Resource<List<Installment>>> schedule;
    private final MediatorLiveData<Resource<State>> state = new MediatorLiveData<>();

    public LoanDetailViewModel(@NonNull AccountRepository accounts) {
        account = Transformations.switchMap(number, accounts::getAccount);
        // Lịch trả nợ tải lại mỗi khi tài khoản khoản vay đổi (trả nợ xong, quá hạn)
        schedule = Transformations.switchMap(account, resource -> {
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                return accounts.getInstallments(resource.data.getNumber());
            }
            return new MutableLiveData<>(Resource.<List<Installment>>loading());
        });
        state.addSource(schedule, r -> recompute());
    }

    public void load(@NonNull String loanNumber) {
        if (!loanNumber.equals(number.getValue())) {
            number.setValue(loanNumber);
        }
    }

    @NonNull
    public LiveData<Resource<State>> getState() {
        return state;
    }

    private void recompute() {
        Resource<Account> accountResource = account.getValue();
        Resource<List<Installment>> scheduleResource = schedule.getValue();
        if (accountResource == null || scheduleResource == null || scheduleResource.status == Resource.Status.LOADING) {
            return;
        }
        if (accountResource.status != Resource.Status.SUCCESS || accountResource.data == null
                || accountResource.data.getType() != AccountType.MORTGAGE || scheduleResource.data == null) {
            state.setValue(Resource.error("not-found"));
            return;
        }
        Account loan = accountResource.data;
        List<Installment> list = scheduleResource.data;
        Installment next = LoanRepaymentUseCase.nextUnpaid(list);
        boolean overdue = false;
        for (Installment installment : list) {
            overdue |= installment.getStatus() == InstallmentStatus.OVERDUE;
        }
        boolean paidOff = loan.getLoanStatus() == LoanStatus.PAID_OFF;
        state.setValue(Resource.success(new State(loan, list, LoanRepaymentUseCase.paidCount(list), list.size(), next,
                overdue, paidOff, loan.getLoanTerms() == null ? null : loan.getLoanTerms().getMethod())));
    }
}
