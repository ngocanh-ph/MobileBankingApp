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
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentWithdrawFailBinding;
import com.example.mobilebanking.domain.model.banking.TransferFailure;
import com.example.mobilebanking.presentation.banking.transfer.TransferFailureMessages;

/** Rút tiền thất bại: nêu rõ lý do và khẳng định tiền chưa bị trừ; Thử lại quay về màn Rút tiền. */
public class WithdrawFailFragment extends WithdrawBaseFragment {

    private FragmentWithdrawFailBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentWithdrawFailBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        NavController nav = NavHostFragment.findNavController(this);
        WithdrawViewModel.Result result = withdrawViewModel().getLastResult().getValue();
        if (result == null || result.isSuccess()) {
            view.post(() -> goHome(nav));
            return;
        }
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        goHome(nav);
                    }
                });

        TransferFailure failure = result.failure == null ? TransferFailure.SYSTEM_ERROR : result.failure;
        binding.tvMessage.setText(getString(TransferFailureMessages.shortReason(failure)));
        binding.rowAmount.setValue(Money.format(result.amount));
        binding.rowStatus.setValue(getString(R.string.fail_status_failed));
        binding.rowStatus.setValueColor(androidx.core.content.ContextCompat.getColor(requireContext(),
                R.color.mav_state_danger));
        String refCode = result.transaction == null ? null : result.transaction.getRefCode();
        binding.rowRef.setValue(refCode == null ? "—" : refCode);

        // Về màn Rút tiền; txnId mới được sinh khi bấm Tiếp tục lần nữa (giữ nguyên nếu lỗi mạng)
        binding.btnRetry.setOnClickListener(v -> nav.popBackStack(R.id.withdrawFragment, false));
        binding.btnHome.setOnClickListener(v -> goHome(nav));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
