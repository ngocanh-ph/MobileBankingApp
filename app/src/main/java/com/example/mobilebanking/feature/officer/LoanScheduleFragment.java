package com.example.mobilebanking.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentLoanScheduleBinding;
import com.example.mobilebanking.ui.adapter.InstallmentAdapter;

/** Bảng lịch trả nợ xem trước khi giải ngân: danh sách các kỳ theo phương pháp và kỳ trả đã chọn. */
public class LoanScheduleFragment extends OfficerFragment {

    private FragmentLoanScheduleBinding binding;
    private final InstallmentAdapter adapter = new InstallmentAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLoanScheduleBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.rvSchedule.setAdapter(adapter);
        officerViewModel().getLoanPreview().observe(getViewLifecycleOwner(), preview -> {
            boolean empty = preview == null;
            binding.rvSchedule.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.tvSummary.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            if (!empty) {
                adapter.submitList(preview.schedule);
                binding.tvSummary.setText(getString(R.string.schedule_summary, preview.schedule.size(),
                        Money.format(preview.totalInterest)));
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
