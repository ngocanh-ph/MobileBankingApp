package com.example.mobilebanking.feature.auth;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Background;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.ButtonLoading;
import com.example.mobilebanking.data.LoginPreferences;
import com.example.mobilebanking.data.firebase.FirebaseSeeder;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentLoginBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.example.mobilebanking.core.security.LoginGate;
import com.example.mobilebanking.domain.model.LoginResult;
import com.example.mobilebanking.domain.model.Role;

/**
 * Đăng nhập (Figma V3): đã nhớ người dùng thì chỉ nhập mật khẩu, lần đầu thì nhập số điện thoại và mật khẩu.
 * Có nút đăng nhập sinh trắc học. Khách không tự đăng ký nên không có đăng ký online và quên mật khẩu.
 */
public class LoginFragment extends AuthFragment {

    private FragmentLoginBinding binding;
    private AuthViewModel viewModel;
    private boolean passwordVisible;
    private boolean biometricAttempt;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLoginBinding.inflate(inflater, container, false);
        // Ảnh nền tràn viền, chỉ nội dung tấm đăng nhập chừa chỗ cho thanh hệ thống và bàn phím
        SystemBars.applyInsetsPadding(binding.loginSheetContent, false, true);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = authViewModel();

        // Ghi nhớ người dùng: chỉ số điện thoại và tên (không bao giờ có mật khẩu)
        LoginPreferences loginPrefs = ServiceLocator.loginPreferences();
        String rememberedPhone = loginPrefs.getRememberedPhone();
        if (savedInstanceState == null && rememberedPhone != null) {
            binding.etLoginId.setText(rememberedPhone);
        }
        showAccountState(loginPrefs);
        binding.tvSwitchAccount.setOnClickListener(v -> {
            loginPrefs.forgetAccount();
            binding.etLoginId.setText("");
            binding.etPassword.setText("");
            showAccountState(loginPrefs);
        });

        setupPasswordToggle();
        clearErrorOnEdit(binding.etLoginId, () -> binding.tilLoginId.setError(null));
        clearErrorOnEdit(binding.etPassword, () -> binding.tilPassword.setError(null));

        binding.btnLogin.setOnClickListener(v -> submit());
        binding.etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
        binding.btnFaceLogin.setOnClickListener(v -> loginWithBiometric());
        setupDebugSeed();
        if (savedInstanceState == null) {
            resumeSessionAfterColdStart();
        }

        viewModel.getLoginForm().observe(getViewLifecycleOwner(), form -> {
            binding.tilLoginId.setError(loginIdMessage(form.loginIdError));
            binding.tilPassword.setError(passwordMessage(form.passwordError));
        });
        viewModel.getLoading().observe(getViewLifecycleOwner(), loading ->
                ButtonLoading.set(binding.btnLogin, Boolean.TRUE.equals(loading),
                        R.string.login_submit, R.string.login_loading));
        viewModel.getLoginEvents().observe(getViewLifecycleOwner(), this::onLoginEvent);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /** Đã nhớ người dùng: hiện ảnh, tên, số điện thoại che bớt; chưa nhớ: hiện tiêu đề và ô số điện thoại. */
    private void showAccountState(@NonNull LoginPreferences prefs) {
        String phone = prefs.getRememberedPhone();
        boolean remembered = phone != null;
        binding.groupRemembered.setVisibility(remembered ? View.VISIBLE : View.GONE);
        binding.tvSwitchAccount.setVisibility(remembered ? View.VISIBLE : View.GONE);
        binding.groupFirstTime.setVisibility(remembered ? View.GONE : View.VISIBLE);
        binding.tilLoginId.setVisibility(remembered ? View.GONE : View.VISIBLE);
        if (remembered) {
            String name = prefs.getRememberedName();
            binding.tvRememberedName.setText(name == null ? "" : name.toUpperCase(java.util.Locale.ROOT));
            binding.tvRememberedName.setVisibility(name == null ? View.GONE : View.VISIBLE);
            binding.tvRememberedPhone.setText(maskPhone(phone));
            binding.etPassword.requestFocus();
        }
    }

    /** 0901234567 thành "090 **** 567". */
    private static String maskPhone(@NonNull String phone) {
        if (phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + " **** " + phone.substring(phone.length() - 3);
    }

    /** Nạp dữ liệu mẫu lên Firebase: chỉ bản debug đang chạy bằng Firebase mới thấy. */
    private void setupDebugSeed() {
        if (!BuildConfig.DEBUG || !ServiceLocator.useFirebase()) {
            return;
        }
        binding.tvSeedFirebase.setVisibility(View.VISIBLE);
        binding.tvSeedFirebase.setOnClickListener(v -> {
            binding.tvSeedFirebase.setEnabled(false);
            Toast.makeText(requireContext(), R.string.login_debug_seed_running, Toast.LENGTH_SHORT).show();
            Context appContext = requireContext().getApplicationContext();
            Background.run(() -> FirebaseSeeder.run(appContext),
                    report -> showSeedResult(report), error -> showSeedResult(
                            getString(R.string.login_debug_seed_failed, String.valueOf(error.getMessage()))));
        });
    }

    private void showSeedResult(@NonNull String message) {
        if (binding == null) {
            return;
        }
        binding.tvSeedFirebase.setEnabled(true);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.login_debug_seed_title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void submit() {
        hideKeyboard();
        viewModel.login(textOf(binding.etLoginId), textOf(binding.etPassword));
    }

    private void onLoginEvent(Event<Resource<LoginResult>> event) {
        Resource<LoginResult> resource = event.getContentIfNotHandled();
        if (resource == null) {
            return;
        }
        switch (resource.status) {
            case ERROR:
                if (biometricAttempt) {
                    biometricAttempt = false;
                    Toast.makeText(requireContext(), resource.message, Toast.LENGTH_LONG).show();
                } else {
                    binding.tilPassword.setError(resource.message);
                }
                break;
            case SUCCESS:
                if (!biometricAttempt) {
                    ServiceLocator.loginPreferences().onLoginSucceeded(
                            true, textOf(binding.etLoginId),
                            resource.data == null ? null : resource.data.getUser().getDisplayName());
                }
                biometricAttempt = false;
                navigateAfterLogin(resource.data);
                break;
            default:
                break;
        }
    }

    /**
     * Thiết bị mới thì xác thực OTP trước, chưa có PIN thì thiết lập Smart OTP; xong thì khách hàng vào
     * Home, cán bộ vào trang cán bộ.
     */
    private void navigateAfterLogin(@Nullable LoginResult result) {
        if (result == null) {
            return;
        }
        ServiceLocator.refreshLockPolicy(); // ngưỡng khóa Smart OTP lấy từ policy/main
        // Áp dụng mở khóa của cán bộ và gửi lại phần bộ đếm chưa đồng bộ (nếu có)
        ServiceLocator.smartOtpManager().syncLockState(result.getUser().getId());
        int action;
        if (result.requiresPasswordChange()) {
            // Khách dùng mật khẩu tạm: BẮT BUỘC đổi mật khẩu trước mọi bước khác, không vào được Home khi chưa đổi
            action = R.id.action_login_to_forced_password;
        } else if (result.requiresDeviceVerification()) {
            action = R.id.action_login_to_new_device;
        } else if (result.requiresSmartOtpSetup()) {
            action = R.id.action_login_to_smart_otp_setup;
        } else if (result.getUser().getRole() == Role.OFFICER) {
            action = R.id.action_login_to_officer_home;
        } else {
            action = R.id.action_login_to_home;
        }
        NavHostFragment.findNavController(this).navigate(action);
    }

    /** Đăng nhập sinh trắc học: cần đã bật ở mục Cá nhân, có số điện thoại đã nhớ và thiết bị có sinh trắc học. */
    private void loginWithBiometric() {
        String phone = ServiceLocator.loginPreferences().getRememberedPhone();
        if (phone == null || !ServiceLocator.securityPreferences().isBiometricLoginEnabled(phone)
                || !LoginGate.isEnrolled(requireContext(), phone)) {
            Toast.makeText(requireContext(), R.string.login_bio_unavailable, Toast.LENGTH_LONG).show();
            return;
        }
        openGate(phone, false);
    }

    /**
     * Vừa mở lại app sau khi tắt hẳn mà token đăng nhập còn trên máy (khách đã bật đăng nhập sinh trắc): phải qua cổng
     * Keystore trước khi vào lại. Thất bại hoặc hủy thì hủy token cục bộ, khách đăng nhập bằng mật khẩu.
     */
    private void resumeSessionAfterColdStart() {
        if (!LoginGate.consumeColdStart() || !ServiceLocator.authRepository().hasResumableSession()) {
            return;
        }
        String phone = ServiceLocator.loginPreferences().getRememberedPhone();
        if (phone == null || !ServiceLocator.securityPreferences().isBiometricLoginEnabled(phone)
                || !LoginGate.isEnrolled(requireContext(), phone)) {
            ServiceLocator.authRepository().signOutLocal();
            return;
        }
        binding.getRoot().post(() -> {
            if (binding != null) {
                openGate(phone, true);
            }
        });
    }

    /** {@code coldStart}: hủy hoặc lỗi thì đăng xuất cục bộ; mở từ nút thì chỉ báo lỗi. */
    private void openGate(@NonNull String phone, boolean coldStart) {
        LoginGate.unlock(requireActivity(), phone, new LoginGate.Callback() {
            @Override
            public void onOpened() {
                if (binding == null) {
                    return;
                }
                biometricAttempt = true;
                viewModel.loginWithBiometric(phone);
            }

            @Override
            public void onInvalidated() {
                ServiceLocator.securityPreferences().setBiometricLoginEnabled(phone, false);
                ServiceLocator.authRepository().signOutLocal();
                if (isAdded()) {
                    Toast.makeText(requireContext(), R.string.login_bio_invalidated, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure() {
                if (coldStart) {
                    ServiceLocator.authRepository().signOutLocal();
                }
                if (isAdded()) {
                    Toast.makeText(requireContext(), coldStart ? R.string.login_bio_signed_out : R.string.bio_failed,
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void setupPasswordToggle() {
        binding.tilPassword.setEndIconContentDescription(R.string.login_show_password);
        binding.tilPassword.setEndIconOnClickListener(v -> {
            passwordVisible = !passwordVisible;
            int selection = binding.etPassword.getSelectionEnd();
            binding.etPassword.setTransformationMethod(
                    passwordVisible ? null : PasswordTransformationMethod.getInstance());
            if (selection >= 0) {
                binding.etPassword.setSelection(selection);
            }
            binding.tilPassword.setEndIconDrawable(passwordVisible ? R.drawable.ic_eye_off : R.drawable.ic_eye);
            binding.tilPassword.setEndIconContentDescription(
                    passwordVisible ? R.string.login_hide_password : R.string.login_show_password);
        });
    }

    private void hideKeyboard() {
        View root = binding.getRoot();
        WindowCompat.getInsetsController(requireActivity().getWindow(), root)
                .hide(WindowInsetsCompat.Type.ime());
    }

    private static String textOf(com.google.android.material.textfield.TextInputEditText editText) {
        Editable text = editText.getText();
        return text == null ? "" : text.toString();
    }

    private static void clearErrorOnEdit(com.google.android.material.textfield.TextInputEditText editText,
                                         Runnable clear) {
        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                clear.run();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }
}
