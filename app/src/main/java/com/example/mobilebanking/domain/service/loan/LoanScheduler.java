package com.example.mobilebanking.domain.service.loan;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.model.loan.LoanTerms;

import java.util.List;

/**
 * Strategy sinh lịch trả nợ. Mỗi phương pháp tính (dư nợ giảm dần, niên kim) là một cài đặt; chọn qua
 * {@link LoanSchedulers#forMethod}. Tiền là long (VND), làm tròn HALF_UP; kỳ cuối điều chỉnh để tổng gốc đúng bằng
 * số tiền vay và dư nợ cuối bằng 0.
 */
public interface LoanScheduler {

    @NonNull
    List<Installment> generate(@NonNull LoanTerms terms);
}
