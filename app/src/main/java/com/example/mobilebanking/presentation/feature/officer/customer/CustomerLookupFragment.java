package com.example.mobilebanking.presentation.feature.officer.customer;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.FragmentCustomerLookupBinding;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.example.mobilebanking.presentation.common.adapter.CustomerLookupAdapter;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;

import java.util.ArrayList;
import java.util.List;

/**
 * Tra cứu khách hàng của cán bộ (Figma: Officer · Tra cứu khách hàng): tìm theo tên (không phân biệt dấu), CIF, CCCD
 * hoặc số điện thoại trên mọi khách; bấm một khách để mở màn Sửa thông tin khách.
 */
public class CustomerLookupFragment extends OfficerFragment {

    private FragmentCustomerLookupBinding binding;
    private final CustomerLookupAdapter adapter = new CustomerLookupAdapter();
    private List<OfficerViewModel.RecentCustomer> all = new ArrayList<>();
    private String query = "";
    /** true khi mở để chọn khách cho Mở tài khoản / Tạo khoản vay thay vì để sửa thông tin. */
    private boolean pickMode;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCustomerLookupBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        OfficerViewModel viewModel = officerViewModel();
        pickMode = getArguments() != null && getArguments().getBoolean("pick", false);
        if (pickMode) {
            binding.header.setTitle(getString(R.string.officer_pick_customer_title));
        }
        binding.rvCustomers.setAdapter(adapter);
        adapter.setOnItemClickListener(customer -> {
            viewModel.selectCustomer(customer);
            if (pickMode) {
                // Chọn khách để mở tài khoản hoặc lập khoản vay: quay về màn trước với khách đã chọn
                NavHostFragment.findNavController(this).popBackStack();
            } else {
                NavHostFragment.findNavController(this).navigate(R.id.action_lookup_to_edit_customer);
            }
        });
        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = TextNormalizer.forSearch(s.toString());
                render();
            }
        });
        viewModel.getAllCustomers().observe(getViewLifecycleOwner(), list -> {
            all = list == null ? new ArrayList<>() : list;
            render();
        });
    }

    private void render() {
        List<Customer> shown = new ArrayList<>();
        for (OfficerViewModel.RecentCustomer item : all) {
            Customer customer = item.customer;
            if (pickMode && !customer.isEligibleForAccounts()) {
                continue; // chỉ khách đang hoạt động mới mở được tài khoản hoặc vay
            }
            String haystack = TextNormalizer.forSearch(customer.getFullName() + " " + customer.getPhone() + " "
                    + customer.getNationalId() + " " + customer.getCif());
            if (query.isEmpty() || haystack.contains(query)) {
                shown.add(customer);
            }
        }
        adapter.submitList(shown);
        binding.tilSearch.setHelperText(getString(R.string.lookup_found, shown.size()));
        binding.tvEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
