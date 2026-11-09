package com.example.mobilebanking.presentation.feature.history;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.transaction.Transaction;

import java.time.LocalDate;

/** Một dòng của danh sách lịch sử: tiêu đề ngày hoặc một giao dịch. */
final class HistoryItem {

    final LocalDate date;
    @Nullable
    final Transaction transaction;

    private HistoryItem(@NonNull LocalDate date, @Nullable Transaction transaction) {
        this.date = date;
        this.transaction = transaction;
    }

    static HistoryItem header(@NonNull LocalDate date) {
        return new HistoryItem(date, null);
    }

    static HistoryItem transaction(@NonNull Transaction transaction) {
        return new HistoryItem(LocalDate.MIN, transaction);
    }

    boolean isHeader() {
        return transaction == null;
    }
}
