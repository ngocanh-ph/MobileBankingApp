package com.example.mobilebanking.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentOfficerHomeBinding;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.ui.dialog.LogoutConfirmDialog;

/**
 * Trang chủ tạm của cán bộ (Khối 5 sẽ làm thật: Tổng quan, tạo khách hàng, eKYC...).
 * Cán bộ đăng nhập vào đây, không vào Home của khách hàng. Có nút Đăng xuất để thoát phiên.
 */
public class OfficerHomePlaceholderFragment extends Fragment {

    private FragmentOfficerHomeBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOfficerHomeBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        User user = ServiceLocator.authRepository().getCurrentUser();
        binding.tvOfficerName.setText(user == null ? "" : user.getDisplayName());
        binding.btnLogout.setOnClickListener(v -> LogoutConfirmDialog.show(requireContext(), () -> {
            ServiceLocator.authRepository().logout();
            NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
        }));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
