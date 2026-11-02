package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Kết quả thống kê: tổng thu, tổng chi của kỳ, chi tiêu theo nhóm và xu hướng thu chi 6 tháng. Bất biến; tiền là long. */
public final class StatsReport {

    /** Một nhóm chi tiêu: số tiền và phần trăm (nguyên) trên tổng chi; tổng các phần trăm luôn bằng 100 khi có chi. */
    public static final class CategoryShare {
        private final SpendingCategory category;
        private final long amount;
        private final int percent;

      public   CategoryShare(@NonNull SpendingCategory category, long amount, int percent) {
            this.category = category;
            this.amount = amount;
            this.percent = percent;
        }

        @NonNull
        public SpendingCategory getCategory() {
            return category;
        }

        public long getAmount() {
            return amount;
        }

        public int getPercent() {
            return percent;
        }
    }

    /** Thu và chi của một tháng (cho biểu đồ cột). */
    public static final class MonthPoint {
        private final YearMonth month;
        private final long income;
        private final long expense;

      public   MonthPoint(@NonNull YearMonth month, long income, long expense) {
            this.month = month;
            this.income = income;
            this.expense = expense;
        }

        @NonNull
        public YearMonth getMonth() {
            return month;
        }

        public long getIncome() {
            return income;
        }

        public long getExpense() {
            return expense;
        }
    }

    private final long income;
    private final long expense;
    private final List<CategoryShare> categories;
    private final List<MonthPoint> trend;

    public StatsReport(long income, long expense, @NonNull List<CategoryShare> categories, @NonNull List<MonthPoint> trend) {
        this.income = income;
        this.expense = expense;
        this.categories = Collections.unmodifiableList(new ArrayList<>(categories));
        this.trend = Collections.unmodifiableList(new ArrayList<>(trend));
    }

    public long getIncome() {
        return income;
    }

    public long getExpense() {
        return expense;
    }

    /** Các nhóm có chi, lớn nhất trước. */
    @NonNull
    public List<CategoryShare> getCategories() {
        return categories;
    }

    /** 6 tháng gần nhất, cũ trước, tháng hiện tại cuối. */
    @NonNull
    public List<MonthPoint> getTrend() {
        return trend;
    }
}
