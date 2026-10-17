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
import com.example.mobilebanking.databinding.FragmentHotelBinding;
import com.example.mobilebanking.domain.model.CatalogItem;
import com.example.mobilebanking.domain.model.ServiceType;
import com.example.mobilebanking.domain.model.UtilityRequest;
import com.example.mobilebanking.domain.provider.ProviderException;
import com.example.mobilebanking.ui.adapter.CatalogAdapters;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Khách sạn (Figma: Đặt khách sạn): Đà Nẵng, 1 đêm, 2 khách. Ba bộ lọc: Phổ biến (tất cả), Giá tốt (giá tăng dần) và Gần
 * biển. Chọn một khách sạn còn phòng thì sang màn Xác nhận (giá một đêm).
 */
public class HotelFragment extends UtilityFragment {

    private static final String TAG_SEA = "sea";

    private FragmentHotelBinding binding;
    private UtilitiesViewModel viewModel;
    private final CatalogAdapters.Hotels adapter = new CatalogAdapters.Hotels(this::onPick);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHotelBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        binding.rvHotels.setAdapter(adapter);
        binding.chipFilters.setOnCheckedStateChangeListener((group, ids) -> show());
        show();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            show();
        }
    }

    private void show() {
        List<CatalogItem> list = new ArrayList<>(viewModel.catalogItems(ServiceType.HOTEL));
        int checked = binding.chipFilters.getCheckedChipId();
        if (checked == R.id.chipDeal) {
            Collections.sort(list, Comparator.comparingLong(CatalogItem::getUnitPrice));
        } else if (checked == R.id.chipSea) {
            List<CatalogItem> sea = new ArrayList<>();
            for (CatalogItem item : list) {
                if (item.detail(CatalogItem.TAGS).contains(TAG_SEA)) {
                    sea.add(item);
                }
            }
            list = sea;
        }
        adapter.submitList(list);
        binding.rvHotels.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
        binding.tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void onPick(@NonNull CatalogItem item) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, item.getId());
        params.put(UtilityRequest.QTY, "1");
        ProviderException.Reason reason = viewModel.preparePurchase(new UtilityRequest(ServiceType.HOTEL, params));
        if (reason != null) {
            snack(binding.getRoot(), messageFor(reason));
            show();
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_hotel_to_checkout);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
