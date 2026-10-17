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
import com.example.mobilebanking.databinding.FragmentShopBinding;
import com.example.mobilebanking.domain.model.CatalogItem;
import com.example.mobilebanking.domain.model.ServiceType;
import com.example.mobilebanking.domain.model.UtilityRequest;
import com.example.mobilebanking.domain.provider.ProviderException;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.example.mobilebanking.ui.adapter.CatalogAdapters;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mua sắm (Figma: Mua sắm): lưới sản phẩm, ô tìm theo tên và chip nhóm hàng (Tất cả, Phụ kiện, Gia dụng). Chọn một sản
 * phẩm còn hàng thì sang màn Xác nhận đơn hàng.
 */
public class ShopFragment extends UtilityFragment {

    private FragmentShopBinding binding;
    private UtilitiesViewModel viewModel;
    private final CatalogAdapters.Products adapter = new CatalogAdapters.Products(this::onPick);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentShopBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        binding.rvProducts.setAdapter(adapter);
        binding.chipCategories.setOnCheckedStateChangeListener((group, ids) -> show());
        binding.searchField.setOnQueryChangedListener(query -> show());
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
        String category = null;
        int checked = binding.chipCategories.getCheckedChipId();
        if (checked == R.id.chipAccessories) {
            category = getString(R.string.shop_chip_accessories);
        } else if (checked == R.id.chipHome) {
            category = getString(R.string.shop_chip_home);
        }
        String query = TextNormalizer.forSearch(binding.searchField.getQuery());
        List<CatalogItem> list = new ArrayList<>();
        for (CatalogItem item : viewModel.catalogItems(ServiceType.ECOMMERCE)) {
            boolean categoryOk = category == null || category.equals(item.detail(CatalogItem.CATEGORY));
            boolean queryOk = query.isEmpty() || TextNormalizer.forSearch(item.getTitle()).contains(query);
            if (categoryOk && queryOk) {
                list.add(item);
            }
        }
        adapter.submitList(list);
        binding.rvProducts.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
        binding.tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void onPick(@NonNull CatalogItem item) {
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, item.getId());
        params.put(UtilityRequest.QTY, "1");
        ProviderException.Reason reason = viewModel.preparePurchase(new UtilityRequest(ServiceType.ECOMMERCE, params));
        if (reason != null) {
            snack(binding.getRoot(), messageFor(reason));
            show();
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_shop_to_checkout);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
