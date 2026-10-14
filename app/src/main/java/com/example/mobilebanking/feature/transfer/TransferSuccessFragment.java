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
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentTransferSuccessBinding;
import com.example.mobilebanking.domain.model.Recipient;
import com.example.mobilebanking.domain.model.TransferResult;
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
        binding.tvTime.setText(getString(R.string.success_time,
                DateUtils.formatTime(result.getCreatedAt()), DateUtils.formatDate(result.getCreatedAt())));
        binding.rowRef.setValue(result.getRefCode());
        binding.rowRecipient.setValue(recipient.getName());
        binding.rowAccount.setValue(recipient.getFormattedNumber());
        binding.rowNote.setValue(result.getNote());

        binding.btnSaveContact.setVisibility(viewModel.isInContacts(recipient) ? View.GONE : View.VISIBLE);
        binding.btnSaveContact.setOnClickListener(v -> viewModel.saveToContacts(recipient));
        viewModel.getSaveEvents().observe(getViewLifecycleOwner(), event -> {
            Resource<?> saved = event.getContentIfNotHandled();
            if (saved == null) {
                return;
            }
            if (saved.status == Resource.Status.SUCCESS) {
                binding.btnSaveContact.setVisibility(View.GONE);
                Snackbar.make(binding.getRoot(), getString(R.string.success_saved, recipient.getName()),
                        Snackbar.LENGTH_SHORT).show();
            } else if (saved.message != null) {
                Snackbar.make(binding.getRoot(), saved.message, Snackbar.LENGTH_LONG).show();
            }
        });
        binding.btnHome.setOnClickListener(v -> goHome(nav));
    }

    private void goHome(@NonNull NavController nav) {
        // Home còn nằm dưới transfer_graph trong back stack: pop về đó là xóa cả luồng chuyển tiền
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
