package com.example.mobilebanking.chatbot.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.map.domain.BranchDistance;
import com.example.mobilebanking.account.domain.Account;
import com.example.mobilebanking.saving.domain.InterestRate;
import com.example.mobilebanking.history.domain.Transaction;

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
