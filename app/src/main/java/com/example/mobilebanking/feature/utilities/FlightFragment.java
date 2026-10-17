package com.example.mobilebanking.feature.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentFlightBinding;
import com.example.mobilebanking.domain.model.CatalogItem;
import com.example.mobilebanking.domain.model.ServiceType;
import com.example.mobilebanking.domain.model.UtilityRequest;
import com.example.mobilebanking.domain.provider.ProviderException;
import com.example.mobilebanking.ui.adapter.CatalogAdapters;
import com.google.android.material.chip.Chip;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Vé máy bay (Figma: Vé máy bay): tuyến SGN - HAN, chip chọn ngày bay và danh sách chuyến phù hợp (giờ bay, giá). Chọn
 * một chuyến còn chỗ thì sang màn Xác nhận.
 */
public class FlightFragment extends UtilityFragment {

    private static final String STATE_DATE = "dateIndex";

    private FragmentFlightBinding binding;
    private UtilitiesViewModel viewModel;
    private final CatalogAdapters.Flights adapter = new CatalogAdapters.Flights(this::onPick);
    private List<LocalDate> dates = new ArrayList<>();
    private List<CatalogItem> items = new ArrayList<>();
    private int dateIndex;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFlightBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        if (savedInstanceState != null) {
            dateIndex = savedInstanceState.getInt(STATE_DATE, 0);
        }
        binding.rvFlights.setAdapter(adapter);
        load();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_DATE, dateIndex);
    }

    /** Tải lại tồn kho mỗi khi quay lại màn (sau khi mua, số chỗ đã đổi). */
    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            load();
        }
    }

    private void load() {
        items = viewModel.catalogItems(ServiceType.FLIGHT);
        TreeSet<LocalDate> distinct = new TreeSet<>();
        for (CatalogItem item : items) {
            distinct.add(LocalDate.parse(item.detail(CatalogItem.DATE)));
        }
        dates = new ArrayList<>(distinct);
        if (dateIndex >= dates.size()) {
            dateIndex = 0;
        }
        binding.chipDates.setOnCheckedStateChangeListener(null);
        binding.chipDates.removeAllViews();
        for (int i = 0; i < dates.size(); i++) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_term, binding.chipDates, false);
            chip.setId(View.generateViewId());
            chip.setTag(i);
            chip.setText(dateLong(requireContext(), dates.get(i)));
            chip.setChecked(i == dateIndex);
            binding.chipDates.addView(chip);
        }
        binding.chipDates.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                Chip chip = group.findViewById(ids.get(0));
                if (chip != null && chip.getTag() instanceof Integer) {
                    dateIndex = (Integer) chip.getTag();
                    showFlights();
                }
            }
        });
        showFlights();
    }

    private void showFlights() {
        List<CatalogItem> shown = new ArrayList<>();
        if (!dates.isEmpty()) {
            String date = dates.get(dateIndex).toString();
            for (CatalogItem item : items) {
                if (date.equals(item.detail(CatalogItem.DATE))) {
                    shown.add(item);
                }
            }
        }
        adapter.submitList(shown);
        binding.rvFlights.setVisibility(shown.isEmpty() ? View.GONE : View.VISIBLE);
        binding.tvEmpty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void onPick(@NonNull CatalogItem item) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, item.getId());
        params.put(UtilityRequest.QTY, "1");
        ProviderException.Reason reason = viewModel.preparePurchase(new UtilityRequest(ServiceType.FLIGHT, params));
        if (reason != null) {
            snack(binding.getRoot(), messageFor(reason));
            load();
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_flight_to_checkout);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
