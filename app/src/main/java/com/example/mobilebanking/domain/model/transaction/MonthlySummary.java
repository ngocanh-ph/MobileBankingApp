package com.example.mobilebanking.domain.model.transaction;

/** Tổng thu và chi trong tháng của một tài khoản (VND, long). */
public final class MonthlySummary {

    private final long income;
    private final long expense;

    public MonthlySummary(long income, long expense) {
        this.income = income;
        this.expense = expense;
    }

    public long getIncome() {
        return income;
    }

    public long getExpense() {
        return expense;
    }
}
