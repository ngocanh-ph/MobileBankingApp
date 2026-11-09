package com.example.mobilebanking.presentation.feature.history;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentHistoryBinding;
import com.example.mobilebanking.domain.service.history.TransactionHistory;
import com.example.mobilebanking.presentation.common.util.SystemBars;

/**
 * Lịch sử giao dịch (Figma V3): tổng tiền vào, tiền ra tháng này, biểu đồ thu chi 6 tháng, chip lọc
 * (Tất cả, Tiền vào, Tiền ra) và danh sách nhóm theo ngày; bấm một dòng xem chi tiết kèm mã tham chiếu.
 */
public class HistoryFragment extends Fragment {

    /** Tên đối số tùy chọn: {@link TransactionHistory.RangeFilter#name()} để mở sẵn với khoảng thời gian đã lọc. */
    public static final String ARG_RANGE = "range";
    /** Số tài khoản cần xem riêng (mở từ thẻ tài khoản); vắng thì xem mọi tài khoản. */
    public static final String ARG_ACCOUNT = "accountNumber";

    private FragmentHistoryBinding binding;
    private HistoryViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHistoryBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(HistoryViewModel.class);
        HistoryAdapter adapter = new HistoryAdapter(tx -> TransactionDetailDialog.show(requireContext(), tx));
        adapter.setToday(viewModel.today());
        binding.rvHistory.setAdapter(adapter);

        applyRangeArgument(savedInstanceState);
        binding.chipTypes.check(typeChip(viewModel.getType()));
        binding.chipTypes.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                viewModel.setType(typeOf(ids.get(0)));
            }
        });

        viewModel.getItems().observe(getViewLifecycleOwner(), items -> {
            adapter.submitList(items);
            boolean empty = items.isEmpty();
            binding.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.rvHistory.setVisibility(empty ? View.INVISIBLE : View.VISIBLE);
        });
        viewModel.getReport().observe(getViewLifecycleOwner(), report -> {
            binding.statIncome.setAmount(Money.format(report.getIncome()));
            binding.statExpense.setAmount(Money.format(report.getExpense()));
            binding.chartMonthly.setData(report.getTrend());
        });
    }

    /** Mở từ chatbot ("xem giao dịch trong tháng"): chọn sẵn khoảng thời gian, chỉ ở lần tạo đầu tiên của màn. */
    private void applyRangeArgument(@Nullable Bundle savedInstanceState) {
        Bundle args = getArguments();
        String account = args == null ? null : args.getString(ARG_ACCOUNT);
        if (account != null && !account.isEmpty()) {
            viewModel.setAccount(account);
        }
        String name = args == null ? null : args.getString(ARG_RANGE);
        if (savedInstanceState != null || name == null) {
            return;
        }
        try {
            viewModel.setRange(TransactionHistory.RangeFilter.valueOf(name));
        } catch (IllegalArgumentException ignored) {
            // tên lạ: giữ mặc định Tất cả
        }
    }

    private static int typeChip(@NonNull TransactionHistory.TypeFilter type) {
        switch (type) {
            case OUTGOING:
                return R.id.chipOutgoing;
            case INCOMING:
                return R.id.chipIncoming;
            default:
                return R.id.chipAll;
        }
    }

    private static TransactionHistory.TypeFilter typeOf(int id) {
        if (id == R.id.chipOutgoing) {
            return TransactionHistory.TypeFilter.OUTGOING;
        } else if (id == R.id.chipIncoming) {
            return TransactionHistory.TypeFilter.INCOMING;
        }
        return TransactionHistory.TypeFilter.ALL;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
