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
import com.example.mobilebanking.databinding.FragmentHotelBinding;
import com.example.mobilebanking.databinding.ItemHotelSuggestBinding;
import com.example.mobilebanking.domain.model.utility.CatalogItem;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.presentation.common.dialog.ListPickerDialog;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.utilities.UtilitiesViewModel;
import com.example.mobilebanking.presentation.feature.utilities.UtilityFragment;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

/**
 * Đặt khách sạn (Figma V3): thẻ tìm kiếm (thành phố, ngày nhận và trả phòng, số phòng và khách) và gợi ý. Tìm kiếm sang màn
 * kết quả; chạm một gợi ý cũng mở kết quả của thành phố đó.
 */
public class HotelFragment extends UtilityFragment {

    public static final String ARG_CITY = "city";
    public static final String ARG_CHECK_IN = "checkIn";
    public static final String ARG_NIGHTS = "nights";
    public static final String ARG_ROOMS = "rooms";
    public static final String ARG_ADULTS = "adults";

    private static final List<String> CITIES = Arrays.asList("Hà Nội", "Đà Nẵng");
    private static final int[][] GUEST_PRESETS = {{1, 1}, {1, 2}, {1, 3}, {2, 4}, {3, 6}};

    private FragmentHotelBinding binding;
    private UtilitiesViewModel viewModel;
    private String city = CITIES.get(0);
    private LocalDate checkIn;
    private LocalDate checkOut;
    private int guestPreset = 1;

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
        if (checkIn == null) {
            checkIn = viewModel.today();
            checkOut = checkIn.plusDays(1);
        }
        binding.rowCity.setOnClickListener(v -> pickCity());
        binding.rowDates.setOnClickListener(v -> pickDates());
        binding.rowGuests.setOnClickListener(v -> pickGuests());
        binding.btnSearch.setOnClickListener(v -> openResults(city));
        renderSearch();
        renderSuggestions();
    }

    private void renderSearch() {
        binding.tvCity.setText(city);
        binding.tvDates.setText(getString(R.string.hotel_stay_line, dateShort(requireContext(), checkIn),
                dateShort(requireContext(), checkOut), nights()));
        binding.tvGuests.setText(getString(R.string.hotel_guests_line, GUEST_PRESETS[guestPreset][0],
                GUEST_PRESETS[guestPreset][1]));
    }

    private int nights() {
        return (int) ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    private void pickCity() {
        ListPickerDialog.show(requireContext(), R.string.hotel_pick_city, CITIES, index -> {
            city = CITIES.get(index);
            renderSearch();
        });
    }

    private void pickGuests() {
        String[] labels = new String[GUEST_PRESETS.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = getString(R.string.hotel_guests_line, GUEST_PRESETS[i][0], GUEST_PRESETS[i][1]);
        }
        ListPickerDialog.show(requireContext(), R.string.hotel_pick_guests, Arrays.asList(labels), index -> {
            guestPreset = index;
            renderSearch();
        });
    }

    /** Lịch chọn khoảng ngày nhận và trả phòng (từ hôm nay trở đi). */
    private void pickDates() {
        long todayMillis = viewModel.today().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli();
        MaterialDatePicker<androidx.core.util.Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.hotel_pick_dates)
                .setCalendarConstraints(new CalendarConstraints.Builder()
                        .setStart(todayMillis)
                        .setValidator(DateValidatorPointForward.from(todayMillis)).build())
                .setSelection(androidx.core.util.Pair.create(
                        checkIn.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
                        checkOut.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()))
                .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            LocalDate in = Instant.ofEpochMilli(selection.first).atZone(ZoneOffset.UTC).toLocalDate();
            LocalDate out = Instant.ofEpochMilli(selection.second).atZone(ZoneOffset.UTC).toLocalDate();
            if (!out.isAfter(in)) {
                snack(binding.getRoot(), getString(R.string.hotel_one_night_error));
                return;
            }
            checkIn = in;
            checkOut = out;
            renderSearch();
        });
        picker.show(getChildFragmentManager(), "hotel_dates");
    }

    private void renderSuggestions() {
        binding.listSuggest.removeAllViews();
        for (CatalogItem item : viewModel.catalogItems(ServiceType.HOTEL)) {
            if (!"Đà Nẵng".equals(item.detail(CatalogItem.AREA))) {
                continue;
            }
            ItemHotelSuggestBinding row = ItemHotelSuggestBinding.inflate(getLayoutInflater(), binding.listSuggest,
                    false);
            row.ivPhoto.setImageResource(HotelPhotos.of(item.getId()));
            row.tvName.setText(item.getTitle());
            row.tvArea.setText(item.getSubtitle());
            row.tvPrice.setText(Money.format(item.getUnitPrice()));
            row.getRoot().setOnClickListener(v -> openResults(item.detail(CatalogItem.AREA)));
            binding.listSuggest.addView(row.getRoot());
        }
    }

    private void openResults(@NonNull String forCity) {
        Bundle args = new Bundle();
        args.putString(ARG_CITY, forCity);
        args.putString(ARG_CHECK_IN, checkIn.toString());
        args.putInt(ARG_NIGHTS, nights());
        args.putInt(ARG_ROOMS, GUEST_PRESETS[guestPreset][0]);
        args.putInt(ARG_ADULTS, GUEST_PRESETS[guestPreset][1]);
        NavHostFragment.findNavController(this).navigate(R.id.action_hotel_to_results, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
