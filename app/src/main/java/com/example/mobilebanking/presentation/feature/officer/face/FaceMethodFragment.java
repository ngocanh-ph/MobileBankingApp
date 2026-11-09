package com.example.mobilebanking.presentation.feature.officer.face;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.FragmentFaceMethodBinding;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.system.OfficerError;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;

/**
 * Xác thực sinh trắc học, tùy chọn sau khi tạo khách (Figma: Officer Xác thực sinh trắc học). Hai cách đăng ký khuôn mặt:
 * "Hỗ trợ quét tại quầy" (cán bộ quét hộ sau khi khách đồng ý) hoặc "Khách tự đăng ký trên app" (gửi yêu cầu, khách nhận
 * thông báo và tự quét; cán bộ không chờ, xem kết quả ở màn Sửa thông tin khách). Khách đã có khuôn mặt thì không đăng ký lại ở đây.
 */
public class FaceMethodFragment extends OfficerFragment {

    private FragmentFaceMethodBinding binding;
    private OfficerViewModel viewModel;
    private boolean enrolled;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFaceMethodBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();
        Customer customer = viewModel.getSelectedCustomer().getValue();
        if (customer == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        binding.tvCustomerName.setText(getString(R.string.cf_method_customer, customer.getFullName(), customer.getCif()));
        binding.tvFaceStatus.setText(R.string.cf_status_not_enrolled);
        binding.optionCounter.setOnClickListener(v -> {
            if (blockedByEnrolled()) {
                return;
            }
            NavHostFragment.findNavController(this).navigate(R.id.action_face_method_to_counter_scan);
        });
        binding.optionApp.setOnClickListener(v -> {
            if (blockedByEnrolled()) {
                return;
            }
            viewModel.sendFaceRequest();
        });
        viewModel.getFaceState().observe(getViewLifecycleOwner(), state -> {
            if (state == null || binding == null) {
                return;
            }
            enrolled = state.enrolled;
            binding.tvFaceStatus.setText(enrolled ? R.string.cf_status_enrolled : R.string.cf_status_not_enrolled);
            float alpha = enrolled ? 0.4f : 1f;
            binding.optionCounter.setAlpha(alpha);
            binding.optionApp.setAlpha(alpha);
        });
        viewModel.getFaceRequestSent().observe(getViewLifecycleOwner(), event -> {
            if (event.getContentIfNotHandled() != null && binding != null) {
                NavHostFragment.findNavController(this).navigate(R.id.action_face_method_to_request_sent);
            }
        });
        viewModel.getFaceErrors().observe(getViewLifecycleOwner(), event -> {
            OfficerError error = event.getContentIfNotHandled();
            if (error != null && binding != null) {
                MavToast.show(requireContext(), messageFor(error));
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        // Quay lại sau khi quét hộ: đọc lại để thấy "Đã đăng ký"
        viewModel = officerViewModel();
        viewModel.loadFaceState();
    }

    private boolean blockedByEnrolled() {
        if (enrolled) {
            MavToast.show(requireContext(), R.string.officer_error_face_enrolled);
        }
        return enrolled;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
