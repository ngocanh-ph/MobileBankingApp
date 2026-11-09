package com.example.mobilebanking.presentation.feature.transfer;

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
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.databinding.FragmentTransferSuccessBinding;
import com.example.mobilebanking.domain.model.account.Recipient;
import com.example.mobilebanking.domain.model.transaction.TransferResult;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.google.android.material.snackbar.Snackbar;

/** Chuyển tiền thành công: biên nhận tóm tắt, tùy chọn lưu người nhận vào danh bạ, về trang chủ. */
public class TransferSuccessFragment extends TransferFragment {

    private FragmentTransferSuccessBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransferSuccessBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        TransferViewModel viewModel = transferViewModel();
        NavController nav = NavHostFragment.findNavController(this);
        TransferResult result = viewModel.getLastResult().getValue();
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

        Recipient recipient = result.getRecipient();
        binding.tvAmount.setText(Money.format(result.getAmount()));
        binding.rowRef.setValue(result.getRefCode());
        binding.rowTime.setValue(getString(R.string.success_time_value,
                DateUtils.formatDate(result.getCreatedAt()), DateUtils.formatTime(result.getCreatedAt())));
        binding.rowRecipient.setValue(recipient.getName());
        binding.rowStatus.setValue(getString(R.string.success_status_ok));
        binding.rowStatus.setValueColor(androidx.core.content.ContextCompat.getColor(requireContext(),
                R.color.mav_state_success));
        binding.btnHistory.setOnClickListener(v -> {
            goHome(nav);
            nav.navigate(R.id.historyFragment);
        });
        binding.btnHome.setOnClickListener(v -> goHome(nav));
    }

    private void goHome(@NonNull NavController nav) {
        // Home còn nằm dưới transfer_graph trong back stack: pop về đó là xóa cả luồng chuyển tiền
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
