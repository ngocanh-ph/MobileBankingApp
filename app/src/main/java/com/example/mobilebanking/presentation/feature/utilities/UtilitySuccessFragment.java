package com.example.mobilebanking.presentation.feature.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentUtilitySuccessBinding;
import com.example.mobilebanking.domain.model.transaction.Quote;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.model.utility.Order;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.domain.usecase.transaction.PayUtilityUseCase;
import com.example.mobilebanking.presentation.common.component.InfoRowView;
import com.example.mobilebanking.presentation.common.util.SystemBars;

/**
 * Thanh toán tiện ích thành công: số tiền, mã tham chiếu, dịch vụ, mã vé hoặc mã đơn (và ghế với vé phim), tài khoản
 * nguồn, số dư còn lại; nút về Trang chủ (Trang chủ tự cập nhật số dư và giao dịch mới).
 */
public class UtilitySuccessFragment extends UtilityFragment {

    private FragmentUtilitySuccessBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentUtilitySuccessBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        NavController nav = NavHostFragment.findNavController(this);
        PayUtilityUseCase.Outcome outcome = utilitiesViewModel().getLastOutcome().getValue();
        if (outcome == null || !outcome.isSuccess() || outcome.getOrder() == null || outcome.getTransaction() == null) {
            view.post(() -> goHome(nav));
            return;
        }
        // Giao dịch đã xong: Back về Trang chủ, không quay lại màn OTP
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        goHome(nav);
                    }
                });

        Order order = outcome.getOrder();
        Transaction tx = outcome.getTransaction();
        binding.tvAmount.setText(Money.format(tx.getAmount()));
        binding.tvTime.setText(getString(R.string.success_time, DateUtils.formatTime(tx.getCreatedAt()),
                DateUtils.formatDate(tx.getCreatedAt())));
        addRow(R.string.util_success_ref, tx.getRefCode() == null ? "" : tx.getRefCode());
        addRow(R.string.util_success_service, tx.getDescription());
        if (order.getTicketCode() != null) {
            addRow(R.string.util_success_code, order.getTicketCode());
        }
        String seats = order.getPayload().get("seats");
        if (seats != null) {
            addRow(R.string.util_success_seats, seats);
        }
        addRow(R.string.util_success_source, AccountNumberRule.format(tx.getAccountNumber()));
        if (tx.getFromBalanceAfter() != null) {
            addRow(R.string.util_success_balance, Money.format(tx.getFromBalanceAfter()));
        }
        binding.btnHome.setOnClickListener(v -> goHome(nav));
    }

    private void addRow(@StringRes int label, @NonNull String value) {
        InfoRowView row = new InfoRowView(requireContext());
        row.setLabel(getString(label));
        row.setValue(value);
        binding.rowsContainer.addView(row, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void goHome(@NonNull NavController nav) {
        // Home còn nằm dưới utilities_graph trong back stack: pop về đó là xóa cả luồng tiện ích
        if (!nav.popBackStack(R.id.homeFragment, false)) {
            nav.navigate(R.id.tab_home);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
