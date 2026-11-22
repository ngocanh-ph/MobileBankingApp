package com.example.mobilebanking.presentation.feature.face;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import android.content.res.ColorStateList;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentFaceEnrollStatusBinding;
import com.example.mobilebanking.domain.usecase.face.SelfEnrollFaceUseCase;
import com.example.mobilebanking.presentation.common.util.SystemBars;

/**
 * Trạng thái đăng ký khuôn mặt của khách (Figma V3 · 07): chưa được mở quyền (đến quầy), đã được mở quyền (bắt đầu quét),
 * đã đăng ký xong, hoặc không tải được hồ sơ. Việc quét nằm ở {@link FaceEnrollScanFragment}.
 */
public class FaceEnrollStatusFragment extends Fragment {

    private FragmentFaceEnrollStatusBinding binding;
    private FaceEnrollViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFaceEnrollStatusBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        // Ẩn cho tới khi biết trạng thái: được quét thì chuyển thẳng sang màn quét, khỏi nháy màn trống
        binding.getRoot().setVisibility(View.INVISIBLE);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(FaceEnrollViewModel.class);
        viewModel.getStatus().observe(getViewLifecycleOwner(), this::render);
        viewModel.refresh();
    }

    private void render(@Nullable SelfEnrollFaceUseCase.Status status) {
        if (binding == null || status == null) {
            return;
        }
        NavController nav = NavHostFragment.findNavController(this);
        if (status == SelfEnrollFaceUseCase.Status.OPEN) {
            // Khách bấm Đăng ký khuôn mặt là vào quét luôn, không qua màn trạng thái
            nav.navigate(R.id.action_face_status_to_scan);
            return;
        }
        binding.getRoot().setVisibility(View.VISIBLE);
        switch (status) {
            case ENROLLED:
                show(R.drawable.bg_circle_state_success, R.drawable.ic_check, R.color.mav_state_success,
                        R.string.face_enroll_status_done_title, 0,
                        R.string.face_enroll_status_done, () -> backToSettings(nav),
                        R.string.face_enroll_status_back_settings, () -> backToSettings(nav));
                break;
            case UNAVAILABLE:
                show(R.drawable.bg_icon_tile_warning, R.drawable.ic_lock, R.color.mav_icon_brand,
                        R.string.face_enroll_status_error_title, R.string.face_enroll_status_error_body,
                        R.string.face_enroll_status_retry, viewModel::refresh,
                        R.string.face_enroll_status_understood, nav::popBackStack);
                break;
            default:
                show(R.drawable.bg_icon_tile_warning, R.drawable.ic_lock, R.color.mav_icon_brand,
                        R.string.face_enroll_status_not_allowed_title, R.string.face_enroll_status_not_allowed_body,
                        R.string.face_enroll_status_find_branch, () -> nav.navigate(R.id.branchMapFragment),
                        R.string.face_enroll_status_understood, nav::popBackStack);
                break;
        }
    }

    /** Về Cài đặt xác thực giao dịch (bỏ qua màn mời đăng ký ở giữa); không có trong ngăn xếp thì lùi một bước. */
    private static void backToSettings(@NonNull NavController nav) {
        if (!nav.popBackStack(R.id.securitySettingsFragment, false)) {
            nav.popBackStack();
        }
    }

    private void show(@DrawableRes int wrapBackground, @DrawableRes int icon, int iconTint, @StringRes int title,
                      @StringRes int body, @StringRes int primary, @NonNull Runnable onPrimary,
                      @StringRes int secondary, @NonNull Runnable onSecondary) {
        binding.iconWrap.setBackgroundResource(wrapBackground);
        binding.ivStatus.setImageResource(icon);
        ImageViewCompat.setImageTintList(binding.ivStatus,
                ColorStateList.valueOf(requireContext().getColor(iconTint)));
        binding.tvStatusTitle.setText(title);
        binding.tvStatusBody.setVisibility(body == 0 ? View.GONE : View.VISIBLE);
        if (body != 0) {
            binding.tvStatusBody.setText(body);
        }
        binding.btnPrimary.setText(primary);
        binding.btnPrimary.setOnClickListener(v -> onPrimary.run());
        binding.btnSecondary.setText(secondary);
        binding.btnSecondary.setOnClickListener(v -> onSecondary.run());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
