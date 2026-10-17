package com.example.mobilebanking.feature.authstep;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentSmartOtpBinding;
import com.example.mobilebanking.data.MockOtpVerifier;
import com.example.mobilebanking.ui.components.PinKeypadView;
import com.google.android.material.snackbar.Snackbar;

/**
 * Nhập PIN Smart OTP 6 số để xác nhận một giao dịch (chuyển tiền hoặc thanh toán tiện ích, qua {@link AuthStepHost}).
 * Đúng thì gửi giao dịch (hiện loading, khóa Back); sai quá số lần cho phép thì sang màn Thất bại.
 */
public class SmartOtpFragment extends AuthStepFragment {

    private static final int PIN_LENGTH = 6;

    private FragmentSmartOtpBinding binding;
    private AuthStepHost viewModel;
    private final StringBuilder pin = new StringBuilder();
    private boolean processing;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSmartOtpBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = authHost();
        if (!viewModel.isReadyForAuthentication()) {
            int fallback = viewModel.fallbackDestination();
            view.post(() -> NavHostFragment.findNavController(this).popBackStack(fallback, false));
            return;
        }
        binding.tvOtpBody.setText(viewModel.otpPrompt(requireContext()));

        // Đang xử lý thì chặn Back để tránh bỏ dở giữa chừng
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (!processing) {
                            setEnabled(false);
                            requireActivity().getOnBackPressedDispatcher().onBackPressed();
                        }
                    }
                });

        binding.pinKeypad.setOnPinKeyListener(new PinKeypadView.OnKeyListener() {
            @Override
            public void onDigit(int digit) {
                if (!processing && pin.length() < PIN_LENGTH) {
                    pin.append(digit);
                    binding.tvOtpError.setVisibility(View.INVISIBLE);
                    binding.pinDots.setFilledCount(pin.length());
                    if (pin.length() == PIN_LENGTH) {
                        submit();
                    }
                }
            }

            @Override
            public void onDelete() {
                if (!processing && pin.length() > 0) {
                    pin.deleteCharAt(pin.length() - 1);
                    binding.pinDots.setFilledCount(pin.length());
                }
            }
        });

        viewModel.getProcessing().observe(getViewLifecycleOwner(), value -> {
            processing = Boolean.TRUE.equals(value);
            binding.processingOverlay.setVisibility(processing ? View.VISIBLE : View.GONE);
        });
        viewModel.getAuthResultEvents().observe(getViewLifecycleOwner(), event -> {
            Boolean success = event.getContentIfNotHandled();
            if (success != null) {
                NavHostFragment.findNavController(this).navigate(success
                        ? R.id.action_smart_otp_to_success : R.id.action_smart_otp_to_fail);
            }
        });

        if (BuildConfig.DEBUG && savedInstanceState == null) {
            Snackbar.make(binding.getRoot(),
                    getString(R.string.transfer_otp_debug_hint, MockOtpVerifier.ACCEPTED_CODE),
                    Snackbar.LENGTH_INDEFINITE).setAction(android.R.string.ok, v -> { }).show();
        }
    }

    private void submit() {
        String code = pin.toString();
        pin.setLength(0);
        AuthStepHost.OtpOutcome outcome = viewModel.onOtpEntered(code);
        binding.pinDots.setFilledCount(0);
        if (outcome == AuthStepHost.OtpOutcome.WRONG) {
            binding.tvOtpError.setText(getString(R.string.transfer_otp_wrong, viewModel.remainingOtpAttempts()));
            binding.tvOtpError.setVisibility(View.VISIBLE);
        }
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
}
