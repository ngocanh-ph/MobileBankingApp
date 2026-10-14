package com.example.mobilebanking.feature.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentHomeBinding;
import com.example.mobilebanking.domain.model.Role;
import com.example.mobilebanking.domain.model.User;

/** Placeholder: sẽ làm màn Home thật ở khối sau. Hiện chỉ chào người dùng đã đăng nhập. */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        User user = ServiceLocator.authRepository().getCurrentUser();
        if (user == null) {
            binding.tvHome.setText(R.string.home_placeholder);
        } else {
            int roleLabel = user.getRole() == Role.OFFICER ? R.string.role_officer : R.string.role_customer;
            binding.tvHome.setText(getString(R.string.home_placeholder_user, user.getDisplayName(),
                    getString(roleLabel)));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
