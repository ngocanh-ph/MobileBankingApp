package com.example.mobilebanking.feature.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.rules.PinPolicy;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentSmartOtpSetupBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/**
 * Thiết lập PIN Smart OTP 6 số: nhập hai lần, khớp mới qua. Dùng bàn phím số tự vẽ
 * và bật FLAG_SECURE vì màn có PIN.
 */
public class SmartOtpSetupFragment extends AuthFragment {

    private FragmentSmartOtpSetupBinding binding;
    private AuthViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSmartOtpSetupBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = authViewModel();
        if (viewModel.getPendingLogin() == null) {
            view.post(() -> NavHostFragment.findNavController(this).popBackStack(R.id.loginFragment, false));
            return;
        }
        if (savedInstanceState == null) {
            viewModel.resetPin();
        }

        binding.pinKeypad.setOnPinKeyListener(new com.example.mobilebanking.ui.components.PinKeypadView.OnKeyListener() {
            @Override
            public void onDigit(int digit) {
                viewModel.onPinDigit(digit);
            }

            @Override
            public void onDelete() {
                viewModel.onPinDelete();
            }
        });

        viewModel.getPinState().observe(getViewLifecycleOwner(), state -> {
            binding.pinDots.setFilledCount(state.filled);
            binding.tvPinTitle.setText(state.step == AuthViewModel.PinStep.ENTER
                    ? R.string.smart_otp_title_enter : R.string.smart_otp_title_confirm);
            if (state.filled > 0) {
                binding.tvPinError.setVisibility(View.INVISIBLE);
            }
        });
        viewModel.getPinMismatch().observe(getViewLifecycleOwner(), event -> {
            if (event.getContentIfNotHandled() != null) {
                binding.tvPinError.setVisibility(View.VISIBLE);
            }
        });
        viewModel.getPinWeak().observe(getViewLifecycleOwner(), event -> {
            PinPolicy.Error weak = event.getContentIfNotHandled();
            if (weak != null) {
                binding.tvPinError.setText(weak == PinPolicy.Error.ALL_SAME_DIGITS ? R.string.pin_err_same_digits
                        : weak == PinPolicy.Error.SEQUENTIAL ? R.string.pin_err_sequential : R.string.pin_err_invalid);
                binding.tvPinError.setVisibility(View.VISIBLE);
            }
        });
        viewModel.getPinMismatch().observe(getViewLifecycleOwner(), event -> binding.tvPinError.setText(R.string.smart_otp_mismatch));
        viewModel.getPinSetupEvents().observe(getViewLifecycleOwner(), this::onPinSetupEvent);
    }

    @Override
    public void onStart() {
        super.onStart();
        SecureWindow.enable(requireActivity());
    }

    @Override
    public void onStop() {
        super.onStop();
        SecureWindow.disable(requireActivity());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void onPinSetupEvent(Event<Resource<Boolean>> event) {
        Resource<Boolean> resource = event.getContentIfNotHandled();
        if (resource == null) {
            return;
        }
        if (resource.status == Resource.Status.SUCCESS) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.pin_done_title)
                    .setMessage(R.string.pin_done_body)
                    .setCancelable(false)
                    .setPositiveButton(R.string.pin_done_home, (d, w) ->
                            NavHostFragment.findNavController(this).navigate(R.id.action_smart_otp_setup_to_home))
                    .show();
        } else if (resource.status == Resource.Status.ERROR && resource.message != null) {
            Snackbar.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
        }
    }
}
