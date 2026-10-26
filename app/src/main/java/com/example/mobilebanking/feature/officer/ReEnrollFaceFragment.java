package com.example.mobilebanking.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentReEnrollFaceBinding;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.usecase.ReEnrollFaceUseCase;

/**
 * Cán bộ đăng ký lại khuôn mặt cho khách (Figma Section 09: Officer · Đăng ký lại khuôn mặt): hiện khuôn mặt đang có
 * (đăng ký ngày nào), bắt buộc nhập lý do rồi "Bắt đầu quét khuôn mặt" sang màn quét thật.
 */
public class ReEnrollFaceFragment extends OfficerFragment {

    private FragmentReEnrollFaceBinding binding;
    private ReEnrollFaceViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentReEnrollFaceBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Customer customer = officerViewModel().getSelectedCustomer().getValue();
        if (customer == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        viewModel = reEnrollViewModel();
        viewModel.load(customer);
        binding.customerCard.bind(customer);
        binding.customerCard.setClickable(false);
        if (savedInstanceState == null) {
            binding.etReason.setText(viewModel.getReason());
        }
        clearErrorOnEdit(binding.etReason, binding.tilReason);
        viewModel.getInfo().observe(getViewLifecycleOwner(), info -> {
            if (info == null) {
                return;
            }
            binding.etCurrent.setText(info.enrolledAt == null ? getString(R.string.re_enroll_current_none)
                    : getString(R.string.re_enroll_current_value, DateUtils.formatDate(info.enrolledAt)));
        });
        binding.btnStart.setOnClickListener(v -> start());
        binding.etReason.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                start();
                return true;
            }
            return false;
        });
    }

    private void start() {
        hideKeyboard();
        String reason = textOf(binding.etReason);
        ReEnrollFaceUseCase.Error error = viewModel.validate(reason);
        if (error == null) {
            viewModel.setReason(reason);
            NavHostFragment.findNavController(this).navigate(R.id.action_re_enroll_to_scan);
            return;
        }
        switch (error) {
            case REASON_REQUIRED:
                binding.tilReason.setError(getString(R.string.re_enroll_error_reason_empty));
                break;
            case REASON_TOO_LONG:
                binding.tilReason.setError(getString(R.string.re_enroll_error_reason_long));
                break;
            case FORBIDDEN:
                Toast.makeText(requireContext(), R.string.officer_error_forbidden, Toast.LENGTH_SHORT).show();
                break;
            default:
                Toast.makeText(requireContext(), R.string.officer_error_customer_not_found, Toast.LENGTH_SHORT).show();
                break;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
