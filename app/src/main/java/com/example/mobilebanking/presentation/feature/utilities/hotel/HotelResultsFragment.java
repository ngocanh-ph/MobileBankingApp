package com.example.mobilebanking.presentation.feature.utilities.hotel;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentHotelResultsBinding;
import com.example.mobilebanking.databinding.ItemHotelResultBinding;
import com.example.mobilebanking.domain.model.utility.CatalogItem;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.domain.model.utility.UtilityRequest;
import com.example.mobilebanking.domain.port.ProviderException;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.utilities.UtilitiesViewModel;
import com.example.mobilebanking.presentation.feature.utilities.UtilityFragment;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Kết quả khách sạn (Figma V3): theo thành phố đã tìm, lọc Đề xuất / Rẻ nhất / Đắt nhất; chạm để sang Xác nhận. */
public class HotelResultsFragment extends UtilityFragment {

    private FragmentHotelResultsBinding binding;
    private UtilitiesViewModel viewModel;
    private String city = "";
    private LocalDate checkIn;
    private int nights = 1;
    private int rooms = 1;
    private int adults = 2;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHotelResultsBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        Bundle args = requireArguments();
        city = args.getString(HotelFragment.ARG_CITY, "");
        String in = args.getString(HotelFragment.ARG_CHECK_IN);
        checkIn = in == null ? viewModel.today() : LocalDate.parse(in);
        nights = Math.max(1, args.getInt(HotelFragment.ARG_NIGHTS, 1));
        rooms = Math.max(1, args.getInt(HotelFragment.ARG_ROOMS, 1));
        adults = Math.max(1, args.getInt(HotelFragment.ARG_ADULTS, 2));
        binding.header.setTitle(city);
        binding.tvSub.setText(getString(R.string.hotel_results_sub, dayMonth(checkIn),
                dayMonth(checkIn.plusDays(nights)), adults, nights));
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
        List<CatalogItem> list = new ArrayList<>();
        for (CatalogItem item : viewModel.catalogItems(ServiceType.HOTEL)) {
            if (city.equals(item.detail(CatalogItem.AREA))) {
                list.add(item);
            }
        }
        int checked = binding.chipFilters.getCheckedChipId();
        if (checked == R.id.chipCheap) {
            Collections.sort(list, Comparator.comparingLong(CatalogItem::getUnitPrice));
        } else if (checked == R.id.chipExpensive) {
            Collections.sort(list, Comparator.comparingLong(CatalogItem::getUnitPrice).reversed());
        }
        binding.listHotels.removeAllViews();
        for (CatalogItem item : list) {
            ItemHotelResultBinding row = ItemHotelResultBinding.inflate(getLayoutInflater(), binding.listHotels, false);
            boolean available = item.getStock() >= rooms;
            row.ivPhoto.setImageResource(HotelPhotos.of(item.getId()));
            row.tvName.setText(item.getTitle());
            row.tvArea.setText(item.getSubtitle());
            row.tvPrice.setText(Money.format(item.getUnitPrice()));
            row.tvRating.setText(item.detail(CatalogItem.RATING));
            row.getRoot().setAlpha(available ? 1f : 0.4f);
            row.getRoot().setOnClickListener(v -> onPick(item));
            binding.listHotels.addView(row.getRoot());
        }
        binding.tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void onPick(@NonNull CatalogItem item) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, item.getId());
        params.put(UtilityRequest.ROOMS, Integer.toString(rooms));
        params.put(UtilityRequest.NIGHTS, Integer.toString(nights));
        params.put(UtilityRequest.CHECK_IN, checkIn.toString());
        ProviderException.Reason reason = viewModel.preparePurchase(new UtilityRequest(ServiceType.HOTEL, params));
        if (reason != null) {
            snack(binding.getRoot(), messageFor(reason));
            show();
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_results_to_checkout);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
