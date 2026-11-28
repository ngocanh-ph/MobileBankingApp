package com.example.mobilebanking.presentation.feature.utilities.flight;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentFlightBinding;
import com.example.mobilebanking.databinding.ItemFlightOptionBinding;
import com.example.mobilebanking.domain.model.utility.CatalogItem;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.domain.model.utility.UtilityRequest;
import com.example.mobilebanking.domain.port.ProviderException;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.utilities.UtilitiesViewModel;
import com.example.mobilebanking.presentation.feature.utilities.UtilityFragment;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.CompositeDateValidator;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Vé máy bay (Figma V3): chip Một chiều / Khứ hồi, tuyến SGN - HAN, ngày đi (và ngày về) và danh sách chuyến phù hợp.
 * Một chiều: chạm một chuyến sang Xác nhận. Khứ hồi: chọn một chuyến đi và một chuyến về, footer hiện tổng hai chặng.
 */
public class FlightFragment extends UtilityFragment {

    private static final String STATE_ROUND = "round";
    private static final String STATE_DEPART = "depart";
    private static final String STATE_RETURN = "return";
    private static final String STATE_OUT = "outId";
    private static final String STATE_BACK = "backId";
    private static final String STATE_LEG_BACK = "legBack";

    private FragmentFlightBinding binding;
    private UtilitiesViewModel viewModel;
    private boolean round;
    /** Khứ hồi: đang xem tab Chuyến về (false là tab Chuyến đi). */
    private boolean legBack;
    private LocalDate depart;
    private LocalDate back;
    private String outId;
    private String backId;
    private List<CatalogItem> flights = new ArrayList<>();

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
            round = savedInstanceState.getBoolean(STATE_ROUND);
            String d = savedInstanceState.getString(STATE_DEPART);
            String r = savedInstanceState.getString(STATE_RETURN);
            depart = d == null ? null : LocalDate.parse(d);
            back = r == null ? null : LocalDate.parse(r);
            outId = savedInstanceState.getString(STATE_OUT);
            backId = savedInstanceState.getString(STATE_BACK);
            legBack = savedInstanceState.getBoolean(STATE_LEG_BACK);
        }
        binding.chipOneWay.setChecked(!round);
        binding.chipRound.setChecked(round);
        binding.chipTrip.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            round = ids.get(0) == R.id.chipRound;
            outId = null;
            backId = null;
            legBack = false;
            render();
        });
        binding.chipLegs.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty() || (ids.get(0) == R.id.chipLegBack) == legBack) {
                return;
            }
            legBack = ids.get(0) == R.id.chipLegBack;
            render();
        });
        binding.etDepart.setOnClickListener(v -> pickDate(true));
        binding.etReturn.setOnClickListener(v -> pickDate(false));
        binding.btnContinue.setOnClickListener(v -> nextRound());
        load();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_ROUND, round);
        outState.putString(STATE_DEPART, depart == null ? null : depart.toString());
        outState.putString(STATE_RETURN, back == null ? null : back.toString());
        outState.putString(STATE_OUT, outId);
        outState.putString(STATE_BACK, backId);
        outState.putBoolean(STATE_LEG_BACK, legBack);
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
        flights = viewModel.catalogItems(ServiceType.FLIGHT);
        TreeSet<LocalDate> dates = new TreeSet<>();
        for (CatalogItem item : flights) {
            dates.add(LocalDate.parse(item.detail(CatalogItem.DATE)));
        }
        if (dates.isEmpty()) {
            binding.tvEmpty.setVisibility(View.VISIBLE);
            return;
        }
        if (depart == null || !dates.contains(depart)) {
            depart = dates.first().plusDays(Math.min(14, dates.size() - 1));
        }
        if (back == null || back.isBefore(depart) || !dates.contains(back)) {
            LocalDate candidate = depart.plusDays(3);
            back = dates.contains(candidate) ? candidate : dates.last();
        }
        render();
    }

    private void render() {
        binding.groupReturn.setVisibility(round ? View.VISIBLE : View.GONE);
        binding.tvDepartLabel.setText(round ? R.string.flight_date_go : R.string.flight_date_fly);
        binding.etDepart.setText(dateText(depart));
        binding.etReturn.setText(dateText(back));
        binding.footerRound.setVisibility(round ? View.VISIBLE : View.GONE);
        binding.chipLegs.setVisibility(round ? View.VISIBLE : View.GONE);
        // Một chiều giữ nhãn "Chuyến bay"; khứ hồi đã có tab nên chỉ hiện tuyến của chặng đang xem
        binding.tvOutBadge.setVisibility(round ? View.GONE : View.VISIBLE);
        binding.tvOutBadge.setText(R.string.flight_leg_one);
        boolean outbound = !round || !legBack;
        binding.tvOutRoute.setText(outbound
                ? getString(R.string.flight_leg_route, "SGN", "HAN", dateText(depart))
                : getString(R.string.flight_leg_route, "HAN", "SGN", dateText(back)));
        if (round) {
            binding.chipLegs.check(legBack ? R.id.chipLegBack : R.id.chipLegOut);
            showLegTick(binding.chipLegOut, outId != null);
            showLegTick(binding.chipLegBack, backId != null);
        }
        fill(binding.listOut, outbound ? "SGN" : "HAN", outbound ? depart : back, outbound);
        updateFooter();
    }

    /** Dấu tick nhỏ trên tab của chặng đã chọn chuyến. */
    private void showLegTick(@NonNull com.google.android.material.chip.Chip chip, boolean picked) {
        chip.setChipIconResource(R.drawable.ic_check);
        chip.setChipIconTint(chip.getTextColors());
        chip.setChipIconVisible(picked);
    }

    @NonNull
    private String dateText(@Nullable LocalDate date) {
        return date == null ? "" : com.example.mobilebanking.common.DateUtils.formatDate(date);
    }

    private void fill(@NonNull LinearLayout list, @NonNull String from, @Nullable LocalDate date, boolean outbound) {
        list.removeAllViews();
        int shown = 0;
        List<CatalogItem> matches = new ArrayList<>();
        long cheapest = Long.MAX_VALUE;
        for (CatalogItem item : flights) {
            if (date == null || !date.toString().equals(item.detail(CatalogItem.DATE))
                    || !from.equals(item.detail(CatalogItem.FROM))) {
                continue;
            }
            matches.add(item);
            if (item.getStock() > 0) {
                cheapest = Math.min(cheapest, item.getUnitPrice());
            }
        }
        for (CatalogItem item : matches) {
            shown++;
            ItemFlightOptionBinding row = ItemFlightOptionBinding.inflate(getLayoutInflater(), list, false);
            boolean available = item.getStock() > 0;
            String flightNo = item.detail(CatalogItem.FLIGHT_NO);
            boolean vietjet = flightNo != null && flightNo.startsWith("VJ");
            row.tvDepart.setText(item.detail(CatalogItem.DEPART));
            row.tvArrive.setText(item.detail(CatalogItem.ARRIVE));
            row.tvDuration.setText(item.detail(CatalogItem.DURATION));
            row.tvBadge.setText(item.detail(CatalogItem.BADGE));
            row.tvFrom.setText(item.detail(CatalogItem.FROM));
            row.tvTo.setText(item.detail(CatalogItem.TO));
            row.tvAirline.setText(item.getTitle());
            row.tvFlightNo.setText(flightNo);
            row.tvLogo.setText(vietjet ? "VJ" : "VN");
            row.tvLogo.setBackgroundResource(vietjet ? R.drawable.bg_icon_tile_danger : R.drawable.bg_icon_tile_brand);
            row.tvLogo.setTextColor(ContextCompat.getColor(requireContext(),
                    vietjet ? R.color.mav_state_danger : R.color.mav_text_brand));
            row.tvPrice.setText(Money.format(item.getUnitPrice()));
            row.tvCheapest.setVisibility(available && item.getUnitPrice() == cheapest ? View.VISIBLE : View.GONE);
            row.getRoot().setAlpha(available ? 1f : 0.4f);
            boolean picked = round && item.getId().equals(outbound ? outId : backId);
            row.ivPicked.setVisibility(picked ? View.VISIBLE : View.GONE);
            if (picked) {
                row.getRoot().setStrokeColor(ContextCompat.getColor(requireContext(), R.color.mav_bg_brand));
                row.getRoot().setStrokeWidth(getResources().getDimensionPixelSize(R.dimen.mav_stroke_active));
                row.getRoot().setCardBackgroundColor(ContextCompat.getColor(requireContext(),
                        R.color.mav_bg_brand_tint));
            }
            row.getRoot().setOnClickListener(v -> onPick(item, outbound));
            list.addView(row.getRoot());
        }
        binding.tvEmpty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private void onPick(@NonNull CatalogItem item, boolean outbound) {
        if (item.getStock() < 1) {
            snack(binding.getRoot(), messageFor(ProviderException.Reason.OUT_OF_STOCK));
            return;
        }
        if (!round) {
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
            return;
        }
        if (outbound) {
            outId = item.getId();
            // Chọn xong chuyến đi mà chưa chọn chuyến về thì tự chuyển sang tab Chuyến về
            if (backId == null) {
                legBack = true;
            }
        } else {
            backId = item.getId();
        }
        render();
    }

    private void updateFooter() {
        CatalogItem out = byId(outId);
        CatalogItem ret = byId(backId);
        long total = (out == null ? 0 : out.getUnitPrice()) + (ret == null ? 0 : ret.getUnitPrice());
        binding.tvLegs.setText(getString(R.string.flight_total_legs, (out == null ? 0 : 1) + (ret == null ? 0 : 1)));
        binding.tvTotal.setText(Money.format(total));
        binding.btnContinue.setEnabled(out != null && ret != null);
    }

    @Nullable
    private CatalogItem byId(@Nullable String id) {
        if (id == null) {
            return null;
        }
        for (CatalogItem item : flights) {
            if (id.equals(item.getId())) {
                return item;
            }
        }
        return null;
    }

    private void nextRound() {
        if (outId == null || backId == null) {
            snack(binding.getRoot(), getString(R.string.flight_pick_both));
            return;
        }
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, outId);
        params.put(UtilityRequest.RETURN_ITEM_ID, backId);
        params.put(UtilityRequest.QTY, "1");
        ProviderException.Reason reason = viewModel.preparePurchase(new UtilityRequest(ServiceType.FLIGHT, params));
        if (reason != null) {
            snack(binding.getRoot(), messageFor(reason));
            load();
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_flight_to_checkout);
    }

    /** Lịch chọn ngày bay trong các ngày có chuyến; ngày về không sớm hơn ngày đi. */
    private void pickDate(boolean forDepart) {
        if (flights.isEmpty() || depart == null) {
            return;
        }
        TreeSet<LocalDate> dates = new TreeSet<>();
        for (CatalogItem item : flights) {
            dates.add(LocalDate.parse(item.detail(CatalogItem.DATE)));
        }
        LocalDate first = forDepart ? dates.first() : depart;
        long start = first.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
        long end = dates.last().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
        LocalDate current = forDepart ? depart : back;
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.flight_pick_date)
                .setCalendarConstraints(new CalendarConstraints.Builder().setStart(start).setEnd(end)
                        .setValidator(CompositeDateValidator.allOf(Arrays.asList(
                                DateValidatorPointForward.from(start), DateValidatorPointBackward.before(end + 1))))
                        .build())
                .setSelection(current.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
                .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            LocalDate picked = Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate();
            if (forDepart) {
                depart = picked;
                if (back.isBefore(depart)) {
                    back = depart;
                }
            } else {
                back = picked;
            }
            outId = null;
            backId = null;
            render();
        });
        picker.show(getChildFragmentManager(), "flight_date");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
