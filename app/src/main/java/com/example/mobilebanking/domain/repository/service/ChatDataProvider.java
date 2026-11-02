package com.example.mobilebanking.domain.repository.service;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.rules.service.BranchDistance;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.InterestRate;
import com.example.mobilebanking.domain.model.banking.Transaction;

import java.util.List;

/**
 * Nguồn số liệu cho câu trả lời. App tự lấy từ repository của chính mình; dữ liệu này CHỈ dùng để ghép câu trả lời hiển
 * thị trên máy, không bao giờ gửi ra ngoài (kể cả lớp LLM).
 */
public interface ChatDataProvider {

    /** Tên gọi của người dùng ("Ngọc Anh"), rỗng nếu chưa biết. */
    @NonNull
    String userGivenName();

    @NonNull
    List<Account> accounts();

    /** Giao dịch gần nhất của các tài khoản của người dùng, mới nhất trước. */
    @NonNull
    List<Transaction> recentTransactions(int limit);

    @NonNull
    List<InterestRate> savingRates();

    /** Chi nhánh gần nhất tính từ vị trí đã biết (hoặc vị trí mặc định); null nếu không có chi nhánh. */
    @Nullable
    BranchDistance nearestBranch();
}
