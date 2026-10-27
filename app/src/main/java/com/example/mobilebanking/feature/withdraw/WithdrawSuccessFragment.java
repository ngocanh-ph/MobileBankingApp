package com.example.mobilebanking.feature.withdraw;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentWithdrawSuccessBinding;
import com.example.mobilebanking.domain.model.Transaction;

/** Rút tiền thành công (Figma: Rút tiền thành công): mã giao dịch, hình thức, tài khoản, số dư còn lại. */
public class WithdrawSuccessFragment extends WithdrawBaseFragment {

    private FragmentWithdrawSuccessBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentWithdrawSuccessBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        NavController nav = NavHostFragment.findNavController(this);
        WithdrawViewModel.Result result = withdrawViewModel().getLastResult().getValue();
        if (result == null || !result.isSuccess()) {
            view.post(() -> goHome(nav));
            return;
        }
        // Giao dịch đã xong: Back về trang chủ, không quay lại màn OTP
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        goHome(nav);
                    }
                });

        Transaction transaction = result.transaction;
        binding.tvAmount.setText(Money.format(result.amount));
        binding.tvTime.setText(getString(R.string.withdraw_success_time,
                DateUtils.formatTime(transaction.getCreatedAt()), DateUtils.formatDate(transaction.getCreatedAt())));
        binding.rowRef.setValue(transaction.getRefCode());
        binding.rowMethod.setValue(getString(R.string.withdraw_method_value));
        binding.rowAccount.setValue(result.accountName);
        Long balanceAfter = transaction.getFromBalanceAfter();
        binding.rowBalance.setValue(balanceAfter == null ? "" : Money.format(balanceAfter));

        binding.btnHistory.setOnClickListener(v -> {
            // Thoát luồng rồi mở Lịch sử: Back từ Lịch sử về màn đã mở Rút tiền, không quay lại màn thành công
            nav.popBackStack(R.id.withdraw_graph, true);
            nav.navigate(R.id.historyFragment);
        });
        binding.btnHome.setOnClickListener(v -> goHome(nav));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
