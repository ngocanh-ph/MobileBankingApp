package com.example.mobilebanking.presentation.feature.utilities.movie;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.data.mock.MockCatalogProvider;
import com.example.mobilebanking.databinding.FragmentMovieSeatsBinding;
import com.example.mobilebanking.domain.model.utility.CatalogItem;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.domain.model.utility.UtilityRequest;
import com.example.mobilebanking.domain.port.ProviderException;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.utilities.UtilitiesViewModel;
import com.example.mobilebanking.presentation.feature.utilities.UtilityFragment;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chọn ghế (Figma V3): sơ đồ 6 hàng A-F, mỗi hàng 2 dãy 4 ghế. Ghế đã bán không chọn được, ghế đang chọn tô tím; tối đa
 * {@link #MAX_SEATS} ghế mỗi lần. Tiếp tục báo giá theo ghế đã chọn rồi sang Xác nhận thanh toán.
 */
public class MovieSeatsFragment extends UtilityFragment {

    private static final int MAX_SEATS = 6;
    private static final String STATE_SELECTED = "selected";
    private static final int BLOCK = MockCatalogProvider.SEAT_COLUMNS / 2;

    private FragmentMovieSeatsBinding binding;
    private UtilitiesViewModel viewModel;
    private CatalogItem item;
    private Set<String> taken = new LinkedHashSet<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private final Map<String, TextView> seatViews = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMovieSeatsBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        String id = getArguments() == null ? null : getArguments().getString(MovieShowtimeFragment.ARG_ITEM_ID);
        item = find(id);
        if (item == null) {
            view.post(() -> NavHostFragment.findNavController(this).popBackStack());
            return;
        }
        if (savedInstanceState != null) {
            ArrayList<String> saved = savedInstanceState.getStringArrayList(STATE_SELECTED);
            if (saved != null) {
                selected.addAll(saved);
            }
        }
        binding.tvMovieTitle.setText(item.getTitle());
        binding.tvShowtime.setText(getString(R.string.seat_header_sub, item.detail(CatalogItem.CINEMA),
                dayMonth(LocalDate.parse(item.detail(CatalogItem.DATE))), item.detail(CatalogItem.TIME)));
        binding.btnContinue.setOnClickListener(v -> next());
        buildGrid();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putStringArrayList(STATE_SELECTED, new ArrayList<>(selected));
    }

    @Nullable
    private CatalogItem find(@Nullable String id) {
        if (id == null) {
            return null;
        }
        for (CatalogItem candidate : viewModel.catalogItems(ServiceType.MOVIE)) {
            if (id.equals(candidate.getId())) {
                return candidate;
            }
        }
        return null;
    }

    /** Dựng sơ đồ ghế theo tồn kho hiện tại: bỏ ghế đã bán khỏi phần đang chọn. */
    private void buildGrid() {
        taken = viewModel.takenSeats(item.getId());
        selected.removeAll(taken);
        binding.seatGrid.removeAllViews();
        seatViews.clear();
        int margin = getResources().getDimensionPixelSize(R.dimen.mav_space_2xs) / 2;
        for (int r = 0; r < MockCatalogProvider.SEAT_ROWS.length(); r++) {
            char row = MockCatalogProvider.SEAT_ROWS.charAt(r);
            LinearLayout line = new LinearLayout(requireContext());
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView label = new TextView(requireContext());
            label.setText(String.valueOf(row));
            label.setTextAppearance(R.style.MAV_TextAppearance_CaptionDefault);
            label.setTextColor(requireContext().getColor(R.color.mav_text_secondary));
            line.addView(label, new LinearLayout.LayoutParams(
                    getResources().getDimensionPixelSize(R.dimen.mav_space_md), ViewGroup.LayoutParams.WRAP_CONTENT));
            for (int c = 1; c <= MockCatalogProvider.SEAT_COLUMNS; c++) {
                if (c == BLOCK + 1) {
                    line.addView(new View(requireContext()), new LinearLayout.LayoutParams(
                            getResources().getDimensionPixelSize(R.dimen.mav_space_sm), 1));
                }
                String code = row + Integer.toString(c);
                TextView seat = new TextView(requireContext());
                seat.setContentDescription(code);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                        getResources().getDimensionPixelSize(R.dimen.mav_size_seat), 1f);
                params.setMargins(margin, margin, margin, margin);
                line.addView(seat, params);
                seatViews.put(code, seat);
                seat.setOnClickListener(v -> toggle(code));
            }
            binding.seatGrid.addView(line);
        }
        renderSeats();
    }

    private void toggle(@NonNull String code) {
        if (taken.contains(code)) {
            return;
        }
        if (selected.contains(code)) {
            selected.remove(code);
        } else if (selected.size() >= MAX_SEATS) {
            snack(binding.getRoot(), getString(R.string.seat_max, MAX_SEATS));
            return;
        } else {
            selected.add(code);
        }
        renderSeats();
    }

    private void renderSeats() {
        for (Map.Entry<String, TextView> entry : seatViews.entrySet()) {
            String code = entry.getKey();
            TextView seat = entry.getValue();
            boolean isTaken = taken.contains(code);
            seat.setBackgroundResource(isTaken ? R.drawable.bg_seat_taken
                    : selected.contains(code) ? R.drawable.bg_seat_selected : R.drawable.bg_seat_free);
            seat.setEnabled(!isTaken);
        }
        List<String> ordered = new ArrayList<>();
        for (String seat : MockCatalogProvider.allSeats()) {
            if (selected.contains(seat)) {
                ordered.add(seat);
            }
        }
        long total = Money.sum(0, item.getUnitPrice() * ordered.size());
        if (ordered.isEmpty()) {
            binding.tvSummary.setText(R.string.seat_summary_empty);
            binding.tvPriceLine.setText(Money.format(item.getUnitPrice()));
            binding.tvTotal.setText(Money.format(0));
        } else {
            binding.tvSummary.setText(getString(R.string.seat_summary, String.join(", ", ordered), ordered.size()));
            binding.tvPriceLine.setText(getString(R.string.seat_price_line, Money.format(item.getUnitPrice()),
                    ordered.size()));
            binding.tvTotal.setText(Money.format(total));
        }
        binding.btnContinue.setEnabled(!ordered.isEmpty());
    }

    private void next() {
        List<String> ordered = new ArrayList<>();
        for (String seat : MockCatalogProvider.allSeats()) {
            if (selected.contains(seat)) {
                ordered.add(seat);
            }
        }
        if (ordered.isEmpty()) {
            return;
        }
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, item.getId());
        params.put(UtilityRequest.SEATS, String.join(",", ordered));
        ProviderException.Reason reason = viewModel.preparePurchase(new UtilityRequest(ServiceType.MOVIE, params));
        if (reason != null) {
            snack(binding.getRoot(), reason == ProviderException.Reason.OUT_OF_STOCK
                    ? getString(R.string.seat_taken_meanwhile) : messageFor(reason));
            item = find(item.getId());
            if (item != null) {
                buildGrid();
            }
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_seats_to_checkout);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
