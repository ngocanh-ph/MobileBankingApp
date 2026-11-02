package com.example.mobilebanking.presentation.service.utilities;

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
import com.example.mobilebanking.databinding.FragmentUtilityFailBinding;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.model.banking.TransferFailure;
import com.example.mobilebanking.domain.usecase.service.PayUtilityUseCase;
import com.example.mobilebanking.presentation.banking.transfer.TransferFailureMessages;

/**
 * Thanh toán tiện ích thất bại: nêu rõ lý do và khẳng định tiền chưa bị trừ. Thử lại quay về màn Xác nhận khi lỗi do
 * xác thực hoặc số dư; với lỗi do hàng (không tìm thấy, hết hàng, đã thanh toán) thì quay về màn Tiện ích để chọn lại.
 */
public class UtilityFailFragment extends UtilityFragment {

    private FragmentUtilityFailBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentUtilityFailBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        UtilitiesViewModel viewModel = utilitiesViewModel();
        NavController nav = NavHostFragment.findNavController(this);
        PayUtilityUseCase.Outcome outcome = viewModel.getLastOutcome().getValue();
        UtilitiesViewModel.Purchase purchase = viewModel.getPurchase().getValue();
        if (outcome == null || outcome.isSuccess() || purchase == null) {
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

        TransferFailure failure = outcome.getFailure() == null ? TransferFailure.SYSTEM_ERROR : outcome.getFailure();
        Transaction tx = outcome.getTransaction();
        binding.tvAmount.setText(Money.format(purchase.quote.getAmount()));
        binding.tvMessage.setText(TransferFailureMessages.message(failure));
        binding.rowRef.setValue(tx == null || tx.getRefCode() == null ? "-" : tx.getRefCode());
        binding.rowService.setValue(purchase.quote.getTitle());
        binding.rowReason.setValue(getString(TransferFailureMessages.shortReason(failure)));

        boolean needsNewChoice = failure == TransferFailure.ITEM_NOT_FOUND || failure == TransferFailure.OUT_OF_STOCK
                || failure == TransferFailure.ALREADY_PAID;
        binding.btnRetry.setOnClickListener(v -> nav.popBackStack(
                needsNewChoice ? R.id.utilitiesFragment : R.id.checkoutFragment, false));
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
