package com.example.mobilebanking.feature.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentUtilitiesBinding;
import com.example.mobilebanking.domain.model.ServiceType;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.example.mobilebanking.ui.components.IconTileView;

/**
 * Màn Tiện ích (Figma: Tiện ích): lưới 7 dịch vụ (điện, nước, nạp điện thoại, vé máy bay, vé phim, khách sạn, mua sắm),
 * ô tìm dịch vụ và lối vào Nạp tiền qua VNPay. Mở từ mục Tiện ích ở Trang chủ.
 */
public class UtilitiesFragment extends UtilityFragment {

    private FragmentUtilitiesBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentUtilitiesBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        UtilitiesViewModel viewModel = utilitiesViewModel();
        // Về màn gốc là bắt đầu lại: bỏ kết quả tra cứu hóa đơn cũ
        viewModel.resetBillLookup();

        binding.tileElectric.setOnClickListener(v -> openBill(ServiceType.ELECTRICITY));
        binding.tileWater.setOnClickListener(v -> openBill(ServiceType.WATER));
        binding.tilePhone.setOnClickListener(v -> go(R.id.action_utilities_to_topup));
        binding.tileFlight.setOnClickListener(v -> go(R.id.action_utilities_to_flight));
        binding.tileMovie.setOnClickListener(v -> go(R.id.action_utilities_to_movie));
        binding.tileHotel.setOnClickListener(v -> go(R.id.action_utilities_to_hotel));
        binding.tileShop.setOnClickListener(v -> go(R.id.action_utilities_to_shop));
        binding.bannerVnpay.setOnClickListener(v -> go(R.id.action_utilities_to_vnpay));
        binding.searchField.setOnQueryChangedListener(this::filter);
    }

    private void go(int actionId) {
        NavHostFragment.findNavController(this).navigate(actionId);
    }

    private void openBill(@NonNull ServiceType type) {
        Bundle args = new Bundle();
        args.putString(BillPaymentFragment.ARG_SERVICE_TYPE, type.name());
        NavHostFragment.findNavController(this).navigate(R.id.action_utilities_to_bill, args);
    }

    /** Lọc ô dịch vụ theo tên (không phân biệt hoa thường và dấu); ẩn nhóm không còn ô nào. */
    private void filter(@NonNull String query) {
        String q = TextNormalizer.forSearch(query);
        boolean bills = show(binding.tileElectric, R.string.mav_tile_electric, q)
                | show(binding.tileWater, R.string.mav_tile_water, q)
                | show(binding.tilePhone, R.string.mav_tile_phone, q);
        boolean shop = show(binding.tileFlight, R.string.mav_tile_flight, q)
                | show(binding.tileMovie, R.string.mav_tile_movie, q)
                | show(binding.tileHotel, R.string.mav_tile_hotel, q)
                | show(binding.tileShop, R.string.mav_tile_shop, q);
        binding.tvSectionBills.setVisibility(bills ? View.VISIBLE : View.GONE);
        binding.rowBills.setVisibility(bills ? View.VISIBLE : View.GONE);
        binding.tvSectionShop.setVisibility(shop ? View.VISIBLE : View.GONE);
        binding.rowShop.setVisibility(shop ? View.VISIBLE : View.GONE);
        binding.tvEmpty.setVisibility(bills || shop ? View.GONE : View.VISIBLE);
    }

    private boolean show(@NonNull IconTileView tile, @StringRes int label, @NonNull String query) {
        boolean match = query.isEmpty() || TextNormalizer.forSearch(getString(label)).contains(query);
        tile.setVisibility(match ? View.VISIBLE : View.GONE);
        return match;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
