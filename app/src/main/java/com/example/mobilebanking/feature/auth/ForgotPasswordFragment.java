package com.example.mobilebanking.feature.auth;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ui.ButtonLoading;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentForgotPasswordBinding;
import com.google.android.material.snackbar.Snackbar;

/** Quên mật khẩu: nhập số điện thoại đã đăng ký để nhận OTP đặt lại mật khẩu. */
public class ForgotPasswordFragment extends AuthFragment {

    private FragmentForgotPasswordBinding binding;
    private AuthViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentForgotPasswordBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = authViewModel();

        binding.etForgotPhone.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                binding.tilForgotPhone.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        binding.btnSendOtp.setOnClickListener(v -> submit());
        binding.etForgotPhone.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });

        viewModel.getForgotPhoneError().observe(getViewLifecycleOwner(), error ->
                binding.tilForgotPhone.setError(phoneMessage(error)));
        viewModel.getLoading().observe(getViewLifecycleOwner(), loading ->
                ButtonLoading.set(binding.btnSendOtp, Boolean.TRUE.equals(loading),
                        R.string.forgot_submit, R.string.login_loading));
        viewModel.getResetEvents().observe(getViewLifecycleOwner(), this::onResetEvent);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void submit() {
        WindowCompat.getInsetsController(requireActivity().getWindow(), binding.getRoot())
                .hide(WindowInsetsCompat.Type.ime());
        Editable text = binding.etForgotPhone.getText();
        viewModel.requestPasswordReset(text == null ? "" : text.toString());
    }

    private void onResetEvent(Event<Resource<Boolean>> event) {
        Resource<Boolean> resource = event.getContentIfNotHandled();
        if (resource == null) {
            return;
        }
        if (resource.status == Resource.Status.ERROR) {
            binding.tilForgotPhone.setError(resource.message);
        } else if (resource.status == Resource.Status.SUCCESS) {
            // Chưa có màn đặt mật khẩu mới trong Figma: báo đã gửi OTP rồi quay lại Login
            Snackbar.make(requireActivity().findViewById(android.R.id.content),
                    R.string.forgot_sent, Snackbar.LENGTH_LONG).show();
            NavHostFragment.findNavController(this).popBackStack();
        }
    }
}
