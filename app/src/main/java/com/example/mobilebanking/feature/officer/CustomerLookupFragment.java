package com.example.mobilebanking.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentCustomerLookupBinding;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.example.mobilebanking.ui.adapter.OfficerCustomerAdapter;

import java.util.ArrayList;
import java.util.List;

/**
 * Tra cứu khách hàng của cán bộ: tìm theo tên (không phân biệt dấu), số điện thoại, CCCD hoặc mã CIF trên mọi khách;
 * bấm một khách để chọn rồi mở tài khoản cho khách đó.
 */
public class CustomerLookupFragment extends OfficerFragment {

    private FragmentCustomerLookupBinding binding;
    private final OfficerCustomerAdapter adapter = new OfficerCustomerAdapter();
    private List<OfficerViewModel.RecentCustomer> all = new ArrayList<>();
    private String query = "";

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
        binding.rvCustomers.setAdapter(adapter);
        adapter.setOnItemClickListener(item -> {
            viewModel.selectCustomer(item.customer);
            NavHostFragment.findNavController(this).navigate(R.id.action_lookup_to_open_account);
        });
        binding.searchField.setOnQueryChangedListener(text -> {
            query = TextNormalizer.forSearch(text);
            render();
        });
        viewModel.getAllCustomers().observe(getViewLifecycleOwner(), list -> {
            all = list == null ? new ArrayList<>() : list;
            render();
        });
    }

    private void render() {
        List<OfficerViewModel.RecentCustomer> shown = new ArrayList<>();
        for (OfficerViewModel.RecentCustomer item : all) {
            Customer customer = item.customer;
            String haystack = TextNormalizer.forSearch(customer.getFullName() + " " + customer.getPhone() + " "
                    + customer.getNationalId() + " " + customer.getCif());
            if (query.isEmpty() || haystack.contains(query)) {
                shown.add(item);
            }
        }
        adapter.submitList(shown);
        binding.tvEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
