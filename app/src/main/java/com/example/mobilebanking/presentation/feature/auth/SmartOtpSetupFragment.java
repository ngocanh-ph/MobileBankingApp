package com.example.mobilebanking.presentation.feature.auth;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.databinding.FragmentSmartOtpSetupBinding;
import com.example.mobilebanking.domain.rules.PinPolicy;
import com.example.mobilebanking.presentation.common.util.Event;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

/**
 * Thiết lập PIN Smart OTP 6 số: nhập hai lần, khớp mới qua. Dùng ô số và bàn phím số hệ thống (giống màn Xác thực
 * OTP) và bật FLAG_SECURE vì màn có PIN.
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

        // Ô số mặc định che bằng dấu chấm; con mắt cạnh ô đổi sang hiện số. Đủ 6 số thì tự sang bước kế tiếp.
        binding.otpInput.setMasked(true);
        binding.otpInput.setOnCodeChangedListener((code, complete) -> viewModel.onPinTyped(code));
        binding.otpInput.requestInputFocus();

        viewModel.getPinState().observe(getViewLifecycleOwner(), state -> {
            // Đổi bước hoặc nhập lại: ViewModel đã xóa bộ đệm thì xóa luôn các ô trên màn
            if (!binding.otpInput.getCode().equals(state.digits)) {
                binding.otpInput.clear();
            }
            binding.tvPinTitle.setText(state.step == AuthViewModel.PinStep.ENTER
                    ? R.string.smart_otp_title_enter : R.string.smart_otp_title_confirm);
            if (state.filled > 0) {
                binding.tvPinError.setVisibility(View.INVISIBLE);
                binding.otpInput.setError(false);
            }
        });
        viewModel.getPinMismatch().observe(getViewLifecycleOwner(), event -> {
            if (event.getContentIfNotHandled() != null) {
                binding.tvPinError.setText(R.string.smart_otp_mismatch);
                binding.tvPinError.setVisibility(View.VISIBLE);
                binding.otpInput.setError(true);
            }
        });
        viewModel.getPinWeak().observe(getViewLifecycleOwner(), event -> {
            PinPolicy.Error weak = event.getContentIfNotHandled();
            if (weak != null) {
                binding.tvPinError.setText(weak == PinPolicy.Error.ALL_SAME_DIGITS ? R.string.pin_err_same_digits
                        : weak == PinPolicy.Error.SEQUENTIAL ? R.string.pin_err_sequential : R.string.pin_err_invalid);
                binding.tvPinError.setVisibility(View.VISIBLE);
                binding.otpInput.setError(true);
            }
        });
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
            // Vào Trang chủ ngay, báo thành công bằng thông báo tự tắt; không chờ khách bấm gì
            NavHostFragment.findNavController(this).navigate(R.id.action_smart_otp_setup_to_home);
            MavToast.make(requireActivity().findViewById(android.R.id.content), R.string.pin_done_toast,
                    Snackbar.LENGTH_LONG).show();
        } else if (resource.status == Resource.Status.ERROR && resource.message != null) {
            MavToast.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
        }
    }
}
