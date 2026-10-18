package com.example.mobilebanking.feature.stats;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentStatsBinding;
import com.example.mobilebanking.databinding.ItemLegendBinding;
import com.example.mobilebanking.domain.stats.SpendingCategory;
import com.example.mobilebanking.domain.stats.StatsReport;
import com.example.mobilebanking.domain.stats.StatsUseCase;

import java.util.ArrayList;
import java.util.List;

/**
 * Thống kê chi tiêu (Figma: Thống kê): chip kỳ (tháng này, tháng trước, quý trước), biểu đồ tròn theo nhóm kèm chú
 * giải, thẻ thu nhập và chi tiêu, biểu đồ cột thu chi 6 tháng. Biểu đồ tự vẽ bằng Canvas; số liệu tính từ giao dịch thật.
 */
public class StatsFragment extends Fragment {

    private static final int[] CHART_COLORS = {R.color.mav_chart_1, R.color.mav_chart_2, R.color.mav_chart_3,
            R.color.mav_chart_4, R.color.mav_chart_5, R.color.mav_chart_6};

    private FragmentStatsBinding binding;
    private StatsViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentStatsBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(StatsViewModel.class);
        binding.chipThisMonth.setText(getString(R.string.stats_period_month, viewModel.thisMonthNumber()));
        binding.chipLastMonth.setText(getString(R.string.stats_period_month, viewModel.lastMonthNumber()));
        binding.chipLastQuarter.setText(getString(R.string.stats_period_quarter, viewModel.lastQuarterNumber()));
        binding.chipPeriods.check(chipFor(viewModel.getOption()));
        binding.chipPeriods.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                viewModel.setOption(optionFor(ids.get(0)));
            }
        });
        viewModel.getReport().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(@NonNull StatsReport report) {
        binding.statIncome.setAmount(Money.format(report.getIncome()));
        binding.statExpense.setAmount(Money.format(report.getExpense()));
        binding.tvTotal.setText(report.getExpense() == 0 ? Money.format(0) : Money.formatCompact(report.getExpense()));

        List<Long> values = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        binding.legend.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        List<StatsReport.CategoryShare> shares = report.getCategories();
        for (int i = 0; i < shares.size(); i++) {
            StatsReport.CategoryShare share = shares.get(i);
            @ColorInt int color = ContextCompat.getColor(requireContext(), CHART_COLORS[i % CHART_COLORS.length]);
            values.add(share.getAmount());
            colors.add(color);
            ItemLegendBinding row = ItemLegendBinding.inflate(inflater, binding.legend, false);
            ViewCompat.setBackgroundTintList(row.dot, android.content.res.ColorStateList.valueOf(color));
            row.tvName.setText(labelOf(share.getCategory()));
            row.tvPercent.setText(getString(R.string.stats_percent, share.getPercent()));
            binding.legend.addView(row.getRoot());
        }
        if (shares.isEmpty()) {
            ItemLegendBinding empty = ItemLegendBinding.inflate(inflater, binding.legend, false);
            empty.dot.setVisibility(View.GONE);
            empty.tvPercent.setVisibility(View.GONE);
            empty.tvName.setText(R.string.stats_empty);
            binding.legend.addView(empty.getRoot());
        }
        binding.donut.setSegments(values, colors);

        List<Long> incomes = new ArrayList<>();
        List<Long> expenses = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (StatsReport.MonthPoint point : report.getTrend()) {
            incomes.add(point.getIncome());
            expenses.add(point.getExpense());
            labels.add(getString(R.string.stats_month_short, point.getMonth().getMonthValue()));
        }
        binding.barChart.setData(incomes, expenses, labels);
    }

    @StringRes
    private static int labelOf(@NonNull SpendingCategory category) {
        switch (category) {
            case TRANSFER:
                return R.string.stats_cat_transfer;
            case BILL:
                return R.string.stats_cat_bill;
            case TOPUP:
                return R.string.stats_cat_topup;
            case SHOPPING:
                return R.string.stats_cat_shopping;
            case LOAN:
                return R.string.stats_cat_loan;
            default:
                return R.string.stats_cat_other;
        }
    }

    private static int chipFor(@NonNull StatsUseCase.PeriodOption option) {
        switch (option) {
            case LAST_MONTH:
                return R.id.chipLastMonth;
            case LAST_QUARTER:
                return R.id.chipLastQuarter;
            default:
                return R.id.chipThisMonth;
        }
    }

    private static StatsUseCase.PeriodOption optionFor(int chipId) {
        if (chipId == R.id.chipLastMonth) {
            return StatsUseCase.PeriodOption.LAST_MONTH;
        } else if (chipId == R.id.chipLastQuarter) {
            return StatsUseCase.PeriodOption.LAST_QUARTER;
        }
        return StatsUseCase.PeriodOption.THIS_MONTH;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
