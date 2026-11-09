package com.example.mobilebanking.presentation.feature.settings;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentChangePasswordBinding;
import com.example.mobilebanking.domain.model.customer.LoginResult;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.rules.PasswordPolicy;
import com.example.mobilebanking.domain.usecase.security.ChangePasswordUseCase;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.FormUtils;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.auth.AuthViewModel;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import java.util.Set;

/**
 * Đổi mật khẩu (Figma: Đổi mật khẩu): mật khẩu hiện tại, mật khẩu mới có thanh độ mạnh và danh sách điều kiện (tick khi
 * đạt), nhập lại. Cũng là màn BẮT BUỘC ở lần đăng nhập đầu của khách do cán bộ tạo (arg forced = true): không có nút
 * Back, Back hệ thống bị chặn, và chỉ đi tiếp (thiết bị mới, Smart OTP, Home) sau khi đổi mật khẩu thành công.
 * Màn chặn chụp màn hình (FLAG_SECURE).
 */
public class ChangePasswordFragment extends Fragment {

    public static final String ARG_FORCED = "forced";

    private FragmentChangePasswordBinding binding;
    private boolean forced;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentChangePasswordBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        forced = requireArguments().getBoolean(ARG_FORCED, false);
        NavController nav = NavHostFragment.findNavController(this);
        String userId = resolveUserId(nav);
        if (userId == null) {
            view.post(() -> nav.navigate(R.id.action_global_logout));
            return;
        }
        ChangePasswordUseCase useCase = ServiceLocator.changePasswordUseCase();

        if (forced) {
            binding.header.setTitle(getString(R.string.pw_forced_title));
            binding.header.setBackVisible(false);
            binding.forcedNote.setVisibility(View.VISIBLE);
            // Vừa đăng nhập bằng mật khẩu tạm nên không hỏi lại mật khẩu cũ
            binding.tvOldLabel.setVisibility(View.GONE);
            binding.tilOld.setVisibility(View.GONE);
            binding.ruleDifferent.setVisibility(View.GONE);
            binding.btnSubmit.setText(R.string.pw_forced_submit);
            requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                    new OnBackPressedCallback(true) {
                        @Override
                        public void handleOnBackPressed() {
                            // Chưa đổi mật khẩu thì không được thoát tới Home
                        }
                    });
        }
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                binding.tilOld.setError(null);
                binding.tilNew.setError(null);
                binding.tilConfirm.setError(null);
                renderRules();
            }
        };
        binding.etOld.addTextChangedListener(watcher);
        binding.etNew.addTextChangedListener(watcher);
        binding.etConfirm.addTextChangedListener(watcher);
        renderRules();
        binding.btnSubmit.setOnClickListener(v -> submit(nav, userId, useCase));
    }

    @Nullable
    private String resolveUserId(@NonNull NavController nav) {
        if (forced) {
            AuthViewModel authViewModel = authViewModel(nav);
            LoginResult pending = authViewModel.getPendingLogin();
            return pending == null ? null : pending.getUser().getId();
        }
        User user = ServiceLocator.authRepository().getCurrentUser();
        return user == null ? null : user.getId();
    }

    @NonNull
    private AuthViewModel authViewModel(@NonNull NavController nav) {
        return new ViewModelProvider(nav.getViewModelStoreOwner(R.id.nav_graph), ServiceLocator.viewModelFactory())
                .get(AuthViewModel.class);
    }

    private String text(@NonNull com.google.android.material.textfield.TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }

    /** Tick từng điều kiện, vẽ thanh độ mạnh theo mật khẩu mới đang gõ. */
    private void renderRules() {
        String newPassword = text(binding.etNew);
        String old = text(binding.etOld);
        Set<PasswordPolicy.Rule> unmet = PasswordPolicy.unmet(newPassword, old.isEmpty() ? null : old);
        boolean typed = !newPassword.isEmpty();
        setRule(binding.dotLength, binding.tickLength, typed && !unmet.contains(PasswordPolicy.Rule.MIN_LENGTH));
        setRule(binding.dotCase, binding.tickCase, typed && !unmet.contains(PasswordPolicy.Rule.UPPER_AND_LOWER));
        setRule(binding.dotDigit, binding.tickDigit, typed && !unmet.contains(PasswordPolicy.Rule.DIGIT));
        setRule(binding.dotSpecial, binding.tickSpecial, typed && !unmet.contains(PasswordPolicy.Rule.SPECIAL));
        setRule(binding.dotDifferent, binding.tickDifferent,
                typed && !old.isEmpty() && !unmet.contains(PasswordPolicy.Rule.DIFFERENT_FROM_OLD));

        int strength = PasswordPolicy.strength(newPassword);
        @ColorRes int color = strength <= 1 ? R.color.mav_state_danger : strength == 2 ? R.color.mav_state_warning
                : strength == 3 ? R.color.mav_accent_info : R.color.mav_state_success;
        binding.strengthBar.setIndicatorColor(ContextCompat.getColor(requireContext(), color));
        binding.strengthBar.setProgress(strength);
        String[] labels = {getString(R.string.pw_strength_0), getString(R.string.pw_strength_1),
                getString(R.string.pw_strength_2), getString(R.string.pw_strength_3), getString(R.string.pw_strength_4)};
        binding.tvStrength.setText(typed ? getString(R.string.pw_strength_label, labels[strength]) : "");
    }

    private void setRule(@NonNull View dot, @NonNull View tick, boolean ok) {
        dot.setBackgroundResource(ok ? R.drawable.bg_circle_state_success : R.drawable.bg_rule_off);
        tick.setVisibility(ok ? View.VISIBLE : View.GONE);
        dot.setContentDescription(getString(ok ? R.string.pw_cd_rule_ok : R.string.pw_cd_rule_missing));
    }

    private void submit(@NonNull NavController nav, @NonNull String userId, @NonNull ChangePasswordUseCase useCase) {
        FormUtils.hideKeyboard(requireActivity());
        String old = text(binding.etOld);
        String newPassword = text(binding.etNew);
        String confirm = text(binding.etConfirm);
        if (forced) {
            submitForced(nav, userId, newPassword, confirm);
            return;
        }
        if (old.isEmpty()) {
            binding.tilOld.setError(getString(R.string.pw_empty));
            return;
        }
        if (!PasswordPolicy.isValid(newPassword, old)) {
            Set<PasswordPolicy.Rule> unmet = PasswordPolicy.unmet(newPassword, old);
            binding.tilNew.setError(getString(unmet.size() == 1 && unmet.contains(PasswordPolicy.Rule.DIFFERENT_FROM_OLD)
                    ? R.string.pw_same_old : R.string.pw_weak));
            return;
        }
        if (!newPassword.equals(confirm)) {
            binding.tilConfirm.setError(getString(R.string.pw_mismatch));
            return;
        }
        execute(nav, userId, useCase, old, newPassword);
    }

    private void execute(@NonNull NavController nav, @NonNull String userId,
                         @NonNull ChangePasswordUseCase useCase, @NonNull String old, @NonNull String newPassword) {
        binding.btnSubmit.setEnabled(false);
        Background.run(() -> useCase.execute(userId, old, newPassword), result -> {
            if (binding == null) {
                return;
            }
            binding.btnSubmit.setEnabled(true);
            handleResult(nav, userId, result);
        }, error -> {
            if (binding == null) {
                return;
            }
            binding.btnSubmit.setEnabled(true);
            binding.tilOld.setError(getString(R.string.pw_service_error));
        });
    }

    /**
     * Hoàn tất đổi mật khẩu lần đầu: mật khẩu mới hợp lệ và nhập lại khớp thì đổi, không hỏi mật khẩu cũ (khách vừa đăng
     * nhập bằng mật khẩu tạm). Mật khẩu mới trùng mật khẩu tạm bị use case từ chối.
     */
    private void submitForced(@NonNull NavController nav, @NonNull String userId, @NonNull String newPassword,
                              @NonNull String confirm) {
        if (!PasswordPolicy.unmet(newPassword, null).isEmpty()) {
            binding.tilNew.setError(getString(R.string.pw_weak));
            return;
        }
        if (!newPassword.equals(confirm)) {
            binding.tilConfirm.setError(getString(R.string.pw_mismatch));
            return;
        }
        binding.btnSubmit.setEnabled(false);
        ChangePasswordUseCase useCase = ServiceLocator.changePasswordUseCase();
        Background.run(() -> useCase.executeForced(userId, newPassword), result -> {
            if (binding == null) {
                return;
            }
            binding.btnSubmit.setEnabled(true);
            handleResult(nav, userId, result);
        }, error -> {
            if (binding == null) {
                return;
            }
            binding.btnSubmit.setEnabled(true);
            binding.tilNew.setError(getString(R.string.pw_service_error));
        });
    }

    private void handleResult(@NonNull NavController nav, @NonNull String userId,
                              @NonNull ChangePasswordUseCase.Result result) {
        if (result.isSuccess()) {
            onChanged(nav, userId);
            return;
        }
        switch (result.getError()) {
            case WRONG_OLD_PASSWORD:
                binding.tilOld.setError(getString(R.string.pw_wrong_old));
                break;
            case SAME_AS_OLD:
                binding.tilNew.setError(getString(forced ? R.string.pw_same_temp : R.string.pw_same_old));
                break;
            case WEAK_PASSWORD:
                binding.tilNew.setError(getString(R.string.pw_weak));
                break;
            default:
                (forced ? binding.tilNew : binding.tilOld).setError(getString(R.string.pw_unknown_user));
                break;
        }
    }

    private void onChanged(@NonNull NavController nav, @NonNull String userId) {
        if (!forced) {
            MavToast.make(requireActivity().findViewById(android.R.id.content),
                    R.string.pw_done, com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
            nav.popBackStack();
            return;
        }
        LoginResult next = authViewModel(nav).onPasswordChanged();
        if (next == null) {
            nav.navigate(R.id.action_global_logout);
        } else if (next.requiresSmartOtpSetup()) {
            nav.navigate(R.id.action_forced_pw_to_smart_otp_setup);
        } else {
            ServiceLocator.authRepository().completeLogin(userId);
            nav.navigate(R.id.action_forced_pw_to_home);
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
