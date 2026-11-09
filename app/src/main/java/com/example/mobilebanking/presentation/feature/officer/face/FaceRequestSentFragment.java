package com.example.mobilebanking.presentation.feature.officer.face;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.FragmentFaceRequestSentBinding;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;

/**
 * Đã gửi yêu cầu đăng ký khuôn mặt (Figma: officer Gửi yêu cầu). Khách nhận thông báo có sẵn, bấm vào là mở thẳng màn
 * đăng ký của khách; cán bộ không chờ ở đây mà xem kết quả ở màn Sửa thông tin khách.
 */
public class FaceRequestSentFragment extends OfficerFragment {

    private FragmentFaceRequestSentBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFaceRequestSentBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Customer customer = officerViewModel().getSelectedCustomer().getValue();
        binding.tvSentCustomer.setText(customer == null ? ""
                : getString(R.string.cf_method_customer, customer.getFullName(), customer.getCif()));
        // Xong thì bỏ luôn màn chọn cách đăng ký, về nơi cán bộ đã đến từ đó
        binding.btnDone.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .popBackStack(R.id.faceMethodFragment, true));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
