package com.example.mobilebanking.presentation.identity.auth;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentSplashBinding;

/** Màn khởi động: tự chuyển sang Login sau khoảng 2 giây, hoặc ngay khi chạm vào màn hình. */
public class SplashFragment extends Fragment {

    private static final long AUTO_NAVIGATE_DELAY_MS = 2000;

    private FragmentSplashBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoNavigate = this::goToLogin;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSplashBinding.inflate(inflater, container, false);
        // Ảnh nền tràn viền, chỉ nội dung bên trên chừa chỗ cho thanh hệ thống
        SystemBars.applyInsetsPadding(binding.splashContent);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.tvVersion.setText(getString(R.string.splash_version, versionName()));
        binding.getRoot().setOnClickListener(v -> goToLogin());
    }

    @Override
    public void onStart() {
        super.onStart();
        handler.postDelayed(autoNavigate, AUTO_NAVIGATE_DELAY_MS);
    }

    @Override
    public void onStop() {
        super.onStop();
        handler.removeCallbacks(autoNavigate);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void goToLogin() {
        handler.removeCallbacks(autoNavigate);
        if (!isAdded() || getView() == null) {
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_splash_to_login);
    }

    @SuppressWarnings("deprecation")
    private String versionName() {
        try {
            PackageManager pm = requireContext().getPackageManager();
            String pkg = requireContext().getPackageName();
            PackageInfo info = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ? pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    : pm.getPackageInfo(pkg, 0);
            return info.versionName == null ? "" : info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}
