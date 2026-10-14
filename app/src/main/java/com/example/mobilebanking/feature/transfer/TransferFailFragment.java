package com.example.mobilebanking.feature.transfer;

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
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentTransferFailBinding;
import com.example.mobilebanking.domain.model.TransferFailure;
import com.example.mobilebanking.domain.model.TransferResult;

/** Chuyển tiền thất bại: nêu rõ lý do và khẳng định tiền chưa bị trừ; Thử lại quay về màn Xác nhận. */
public class TransferFailFragment extends TransferFragment {

    private FragmentTransferFailBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransferFailBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        TransferViewModel viewModel = transferViewModel();
        NavController nav = NavHostFragment.findNavController(this);
        TransferResult result = viewModel.getLastResult().getValue();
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

        TransferFailure failure = result.getFailure() == null ? TransferFailure.SYSTEM_ERROR : result.getFailure();
        binding.tvAmount.setText(Money.format(result.getAmount()));
        binding.tvMessage.setText(TransferFailureMessages.message(failure));
        binding.rowRef.setValue(result.getRefCode());
        binding.rowRecipient.setValue(result.getRecipient().getName());
        binding.rowReason.setValue(getString(TransferFailureMessages.shortReason(failure)));

        // Về màn Xác nhận; txnId mới được sinh khi bấm Xác nhận lần nữa
        binding.btnRetry.setOnClickListener(v -> nav.popBackStack(R.id.confirmFragment, false));
        binding.btnHome.setOnClickListener(v -> goHome(nav));
    }

    private void goHome(@NonNull NavController nav) {
        if (!nav.popBackStack(R.id.homeFragment, false)) {
            nav.navigate(R.id.homeFragment);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
