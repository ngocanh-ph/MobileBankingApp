package com.example.mobilebanking.presentation.feature.officer;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentOfficerProfileBinding;
import com.example.mobilebanking.domain.model.customer.OfficerProfile;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.usecase.customer.OfficerSelfEditUseCase;
import com.example.mobilebanking.presentation.common.component.InfoRowView;
import com.example.mobilebanking.presentation.common.dialog.ContactEditSheets;
import com.example.mobilebanking.presentation.common.dialog.LogoutConfirmDialog;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.profile.AvatarController;
import com.example.mobilebanking.presentation.feature.profile.AvatarStore;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

/**
 * Hồ sơ của tôi (Figma V3 · 06): họ tên, mã nhân viên, chi nhánh, số điện thoại do ngân hàng quản lý (chỉ đọc);
 * email và địa chỉ sửa được qua popup (mọi thay đổi ghi nhật ký); Đổi mật khẩu; Đăng xuất.
 */
public class OfficerProfileFragment extends Fragment {

    private FragmentOfficerProfileBinding binding;
    private OfficerProfileViewModel viewModel;
    private AvatarController avatar;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        avatar = new AvatarController(this, OfficerProfileFragment::currentUid, this::onAvatarSaved,
                this::onAvatarRemoved);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOfficerProfileBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(OfficerProfileViewModel.class);
        String uid = currentUid();
        if (uid != null) {
            AvatarStore.load(requireContext(), uid, this::onAvatarSaved);
        }
        binding.btnChangeAvatar.setOnClickListener(v -> avatar.showSheet());
        binding.rowChangePassword.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.changePasswordFragment));
        binding.btnLogout.setOnClickListener(v -> LogoutConfirmDialog.show(requireContext(), () -> {
            ServiceLocator.authRepository().logout();
            NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
        }));
        viewModel.getProfile().observe(getViewLifecycleOwner(), this::render);
        viewModel.getLoadFailed().observe(getViewLifecycleOwner(), failed -> {
            if (Boolean.TRUE.equals(failed)) {
                MavToast.make(binding.getRoot(), R.string.op_load_failed, Snackbar.LENGTH_LONG).show();
            }
        });
        viewModel.getSaveEvents().observe(getViewLifecycleOwner(), event -> {
            OfficerSelfEditUseCase.Result result = event.getContentIfNotHandled();
            if (result == null || binding == null) {
                return;
            }
            MavToast.make(binding.getRoot(), result.isSuccess() ? getString(R.string.op_saved)
                    : messageOf(result.getError()), Snackbar.LENGTH_LONG).show();
        });
        viewModel.load();
    }

    @Nullable
    private static String currentUid() {
        User user = ServiceLocator.authRepository().getCurrentUser();
        return user == null ? null : user.getId();
    }

    private void onAvatarSaved(@Nullable Bitmap bitmap) {
        if (binding != null && bitmap != null) {
            binding.ivAvatar.setImageDrawable(AvatarStore.circle(requireContext(), bitmap));
        }
    }

    private void onAvatarRemoved() {
        if (binding != null) {
            binding.ivAvatar.setImageResource(R.drawable.ic_avatar_default);
        }
    }

    private void render(@Nullable OfficerProfile profile) {
        if (profile == null || binding == null) {
            return;
        }
        row(binding.rowName, R.string.pe_name_label, profile.getFullName());
        row(binding.rowCode, R.string.op_code_label, profile.getEmployeeCode());
        row(binding.rowBranch, R.string.op_branch_label, profile.getBranchName());
        row(binding.rowPhone, R.string.pe_phone_label, profile.getPhone());
        row(binding.rowEmail, R.string.pe_email_label, profile.getEmail());
        row(binding.rowAddress, R.string.pe_address_label, profile.getAddress());
        binding.btnEditEmail.setOnClickListener(v -> ContactEditSheets.showEmail(requireContext(),
                getLayoutInflater(), profile.getEmail(), email -> viewModel.save(email, profile.getAddress())));
        binding.btnEditAddress.setOnClickListener(v -> ContactEditSheets.showAddress(requireContext(),
                getLayoutInflater(), profile.getAddress(), address -> viewModel.save(profile.getEmail(), address)));
    }

    private void row(@NonNull InfoRowView row, int label, @NonNull String value) {
        row.setLabel(getString(label));
        row.setValue(value.isEmpty() ? getString(R.string.op_empty_value) : value);
    }

    @NonNull
    private String messageOf(@Nullable OfficerSelfEditUseCase.Error error) {
        if (error == OfficerSelfEditUseCase.Error.NO_CHANGE) {
            return getString(R.string.pe_err_no_change);
        }
        if (error == OfficerSelfEditUseCase.Error.SERVICE_UNAVAILABLE) {
            return getString(R.string.pe_failed_unavailable);
        }
        return getString(R.string.pe_failed_generic);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
