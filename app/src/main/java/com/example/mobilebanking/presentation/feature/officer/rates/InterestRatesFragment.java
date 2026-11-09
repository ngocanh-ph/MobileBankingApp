package com.example.mobilebanking.presentation.feature.officer.rates;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.FragmentInterestRatesBinding;
import com.example.mobilebanking.databinding.ItemRateRowBinding;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.system.OfficerError;
import com.example.mobilebanking.domain.model.system.OfficerResult;
import com.example.mobilebanking.presentation.common.adapter.AccountAdapter;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lãi suất tiết kiệm (Figma: Officer · Lãi suất tiết kiệm): bảng 5 kỳ hạn, mỗi kỳ một ô %/năm, lưu một lần.
 * Lãi suất mới chỉ áp cho sổ mở sau khi lưu; khách có sổ nhận thông báo và mỗi kỳ hạn đổi được ghi audit.
 */
public class InterestRatesFragment extends OfficerFragment {

    private FragmentInterestRatesBinding binding;
    private OfficerViewModel viewModel;
    private final Map<Integer, EditText> cells = new LinkedHashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentInterestRatesBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();
        cells.clear();
        // Dựng hàng một lần từ lãi suất hiện hành; không dựng lại khi đang gõ dở
        viewModel.getRates().observe(getViewLifecycleOwner(), rates -> {
            if (rates != null && cells.isEmpty()) {
                buildRows(rates);
            }
        });
        binding.btnSave.setOnClickListener(v -> save());
        viewModel.getBusy().observe(getViewLifecycleOwner(),
                busy -> binding.btnSave.setEnabled(!Boolean.TRUE.equals(busy)));
        viewModel.getRateEvents().observe(getViewLifecycleOwner(), event -> {
            OfficerResult<List<InterestRate>> result = event.getContentIfNotHandled();
            if (result != null) {
                onResult(result);
            }
        });
    }

    private void buildRows(@NonNull List<InterestRate> rates) {
        for (InterestRate rate : rates) {
            ItemRateRowBinding row = ItemRateRowBinding.inflate(getLayoutInflater(), binding.rateRows, false);
            String term = termLabel(rate.getTermMonths());
            row.tvTerm.setText(term);
            row.etRate.setContentDescription(getString(R.string.rates_cd_cell, term));
            row.etRate.setId(View.generateViewId());
            row.etRate.setText(AccountAdapter.formatRate(rate.getAnnualRatePercent()));
            row.etRate.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(android.text.Editable s) {
                    binding.tvError.setVisibility(View.GONE);
                }
            });
            binding.rateRows.addView(row.getRoot());
            cells.put(rate.getTermMonths(), row.etRate);
        }
    }

    @NonNull
    private String termLabel(int termMonths) {
        return termMonths == 0 ? getString(R.string.rates_term_none) : getString(R.string.rates_term_months, termMonths);
    }

    private void save() {
        hideKeyboard();
        Map<Integer, Double> table = new LinkedHashMap<>();
        for (Map.Entry<Integer, EditText> entry : cells.entrySet()) {
            Double value = parse(textOf(entry.getValue()));
            if (value == null) {
                binding.tvError.setVisibility(View.VISIBLE);
                entry.getValue().requestFocus();
                return;
            }
            table.put(entry.getKey(), value);
        }
        viewModel.saveRates(table);
    }

    /** "5,2" hoặc "5.2" thành 5.2; null nếu không phải số. */
    @Nullable
    private static Double parse(@NonNull String text) {
        try {
            return Double.valueOf(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void onResult(@NonNull OfficerResult<List<InterestRate>> result) {
        if (!result.isSuccess()) {
            OfficerError error = result.getError();
            if (error == OfficerError.INVALID_RATE) {
                binding.tvError.setVisibility(View.VISIBLE);
            } else if (error != null) {
                MavToast.show(requireContext(), messageFor(error));
            }
            return;
        }
        List<InterestRate> changed = result.getValue() == null ? new ArrayList<>() : result.getValue();
        if (changed.isEmpty()) {
            MavToast.show(requireContext(), R.string.rates_no_change);
            return;
        }
        MavToast.show(requireContext(), R.string.rates_saved);
        NavHostFragment.findNavController(this).popBackStack();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        cells.clear();
        binding = null;
    }
}
