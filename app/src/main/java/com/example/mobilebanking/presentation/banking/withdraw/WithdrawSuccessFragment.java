package com.example.mobilebanking.presentation.banking.withdraw;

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
import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentWithdrawSuccessBinding;
import com.example.mobilebanking.domain.model.banking.Transaction;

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
        binding.rowRef.setValue(transaction.getRefCode());
        binding.rowTime.setValue(getString(R.string.success_time_value,
                DateUtils.formatDate(transaction.getCreatedAt()), DateUtils.formatTime(transaction.getCreatedAt())));
        binding.rowAccount.setValue(result.accountName);
        binding.rowStatus.setValue(getString(R.string.success_status_ok));
        binding.rowStatus.setValueColor(androidx.core.content.ContextCompat.getColor(requireContext(),
                R.color.mav_state_success));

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
