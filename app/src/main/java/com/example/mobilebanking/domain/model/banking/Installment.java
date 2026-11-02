package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;

import java.time.LocalDate;

/** Một kỳ trả nợ trong lịch trả nợ. Bất biến; mọi số tiền là long (VND). */
public final class Installment {

    private final int no;
    private final LocalDate dueDate;
    private final long principalPart;
    private final long interestPart;
    private final long balanceAfter;
    private final InstallmentStatus status;

    public Installment(int no, @NonNull LocalDate dueDate, long principalPart, long interestPart, long balanceAfter,
                       @NonNull InstallmentStatus status) {
        this.no = no;
        this.dueDate = dueDate;
        this.principalPart = principalPart;
        this.interestPart = interestPart;
        this.balanceAfter = balanceAfter;
        this.status = status;
    }

    /** Bản sao với trạng thái mới (PAID khi đã trả, OVERDUE khi quá hạn). */
    @NonNull
    public Installment withStatus(@NonNull InstallmentStatus newStatus) {
        return new Installment(no, dueDate, principalPart, interestPart, balanceAfter, newStatus);
    }

    /** Số thứ tự kỳ, bắt đầu từ 1. */
    public int getNo() {
        return no;
    }

    @NonNull
    public LocalDate getDueDate() {
        return dueDate;
    }

    public long getPrincipalPart() {
        return principalPart;
    }

    public long getInterestPart() {
        return interestPart;
    }

    /** Tổng phải trả kỳ này = gốc + lãi. */
    public long getTotal() {
        return Math.addExact(principalPart, interestPart);
    }

    /** Dư nợ gốc còn lại sau khi trả kỳ này. */
    public long getBalanceAfter() {
        return balanceAfter;
    }

    @NonNull
    public InstallmentStatus getStatus() {
        return status;
    }
}
