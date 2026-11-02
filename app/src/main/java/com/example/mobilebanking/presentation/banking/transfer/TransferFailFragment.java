package com.example.mobilebanking.presentation.banking.transfer;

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
import com.example.mobilebanking.databinding.FragmentTransferFailBinding;
import com.example.mobilebanking.domain.model.banking.TransferFailure;
import com.example.mobilebanking.domain.model.banking.TransferResult;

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
        binding.tvMessage.setText(getString(TransferFailureMessages.shortReason(failure)));
        binding.rowAmount.setValue(Money.format(result.getAmount()));
        binding.rowStatus.setValue(getString(R.string.fail_status_failed));
        binding.rowStatus.setValueColor(androidx.core.content.ContextCompat.getColor(requireContext(),
                R.color.mav_state_danger));
        binding.rowRef.setValue(result.getRefCode());

        // Về màn Xác nhận; txnId mới được sinh khi bấm Xác nhận lần nữa
        binding.btnRetry.setOnClickListener(v -> nav.popBackStack(R.id.confirmFragment, false));
        binding.btnHome.setOnClickListener(v -> goHome(nav));
    }

    private void goHome(@NonNull NavController nav) {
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
