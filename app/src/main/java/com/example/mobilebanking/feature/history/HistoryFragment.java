package com.example.mobilebanking.feature.history;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentHistoryBinding;
import com.example.mobilebanking.domain.history.TransactionHistory;

/**
 * Lịch sử giao dịch (Figma: Lịch sử giao dịch): chip lọc loại (Tất cả, Chuyển đi, Nhận, Hóa đơn), lọc khoảng thời gian,
 * tìm kiếm, danh sách nhóm theo ngày; bấm một dòng xem chi tiết kèm mã tham chiếu. Nút Xuất sao kê mở màn xuất sao kê.
 */
public class HistoryFragment extends Fragment {

    /** Tên đối số tùy chọn: {@link TransactionHistory.RangeFilter#name()} để mở sẵn với khoảng thời gian đã lọc. */
    public static final String ARG_RANGE = "range";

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
        binding.chipRanges.check(rangeChip(viewModel.getRange()));
        binding.chipRanges.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                viewModel.setRange(rangeOf(ids.get(0)));
            }
        });
        binding.searchField.setOnQueryChangedListener(viewModel::setQuery);
        binding.btnExport.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.statement_graph));

        viewModel.getItems().observe(getViewLifecycleOwner(), items -> {
            adapter.submitList(items);
            boolean empty = items.isEmpty();
            binding.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.rvHistory.setVisibility(empty ? View.INVISIBLE : View.VISIBLE);
        });
    }

    /** Mở từ chatbot ("xem giao dịch trong tháng"): chọn sẵn khoảng thời gian, chỉ ở lần tạo đầu tiên của màn. */
    private void applyRangeArgument(@Nullable Bundle savedInstanceState) {
        Bundle args = getArguments();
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
            case BILLS:
                return R.id.chipBills;
            default:
                return R.id.chipAll;
        }
    }

    private static TransactionHistory.TypeFilter typeOf(int id) {
        if (id == R.id.chipOutgoing) {
            return TransactionHistory.TypeFilter.OUTGOING;
        } else if (id == R.id.chipIncoming) {
            return TransactionHistory.TypeFilter.INCOMING;
        } else if (id == R.id.chipBills) {
            return TransactionHistory.TypeFilter.BILLS;
        }
        return TransactionHistory.TypeFilter.ALL;
    }

    private static int rangeChip(@NonNull TransactionHistory.RangeFilter range) {
        switch (range) {
            case LAST_7_DAYS:
                return R.id.chipRange7;
            case LAST_30_DAYS:
                return R.id.chipRange30;
            case THIS_MONTH:
                return R.id.chipRangeMonth;
            default:
                return R.id.chipRangeAll;
        }
    }

    private static TransactionHistory.RangeFilter rangeOf(int id) {
        if (id == R.id.chipRange7) {
            return TransactionHistory.RangeFilter.LAST_7_DAYS;
        } else if (id == R.id.chipRange30) {
            return TransactionHistory.RangeFilter.LAST_30_DAYS;
        } else if (id == R.id.chipRangeMonth) {
            return TransactionHistory.RangeFilter.THIS_MONTH;
        }
        return TransactionHistory.RangeFilter.ALL;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
