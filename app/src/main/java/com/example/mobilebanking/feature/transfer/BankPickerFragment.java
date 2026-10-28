package com.example.mobilebanking.feature.transfer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentBankPickerBinding;
import com.example.mobilebanking.domain.model.Bank;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.example.mobilebanking.ui.adapter.BankAdapter;

import java.util.ArrayList;
import java.util.List;

/** Chọn ngân hàng nhận: tìm theo tên hoặc mã, bấm một dòng để chọn và quay lại. */
public class BankPickerFragment extends TransferFragment {

    private FragmentBankPickerBinding binding;
    private TransferViewModel viewModel;
    private BankAdapter adapter;
    private String query = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentBankPickerBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = transferViewModel();

        adapter = new BankAdapter(bank -> {
            viewModel.selectBank(bank);
            NavHostFragment.findNavController(this).popBackStack();
        });
        binding.rvBanks.setAdapter(adapter);
        binding.btnClose.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
        binding.searchField.setOnQueryChangedListener(text -> {
            query = text;
            render();
        });

        viewModel.getBanks().observe(getViewLifecycleOwner(), banks -> render());
        viewModel.getSelectedBank().observe(getViewLifecycleOwner(), bank ->
                adapter.setSelectedCode(bank == null ? null : bank.getCode()));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void render() {
        List<Bank> all = viewModel.getBanks().getValue();
        List<Bank> shown = new ArrayList<>();
        String q = TextNormalizer.forSearch(query);
        if (all != null) {
            for (Bank bank : all) {
                if (bank.isInternal()) {
                    continue;
                }
                if (q.isEmpty() || TextNormalizer.forSearch(bank.getName()).contains(q)
                        || TextNormalizer.forSearch(bank.getCode()).contains(q)) {
                    shown.add(bank);
                }
            }
        }
        adapter.submitList(shown);
        binding.tvEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
