package com.example.mobilebanking.presentation.feature.utilities.hotel;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentHotelBinding;
import com.example.mobilebanking.databinding.ItemHotelSuggestBinding;
import com.example.mobilebanking.domain.model.utility.CatalogItem;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.presentation.common.dialog.DateRangeSheet;
import com.example.mobilebanking.presentation.common.dialog.HotelGuestsSheet;
import com.example.mobilebanking.presentation.common.dialog.OptionListSheet;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.utilities.UtilitiesViewModel;
import com.example.mobilebanking.presentation.feature.utilities.UtilityFragment;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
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

    /** Thứ tự hiển thị các thành phố; thành phố lạ (thêm sau) xếp cuối theo thứ tự trong danh mục. */
    private static final List<String> CITY_ORDER = Arrays.asList("Hà Nội", "TP. Hồ Chí Minh", "Đà Nẵng", "Nha Trang",
            "Đà Lạt", "Phú Quốc");
    private static final String DEFAULT_CITY = "Hà Nội";

    private FragmentHotelBinding binding;
    private UtilitiesViewModel viewModel;
    private String city = DEFAULT_CITY;
    private LocalDate checkIn;
    private LocalDate checkOut;
    private int rooms = 1;
    private int adults = 2;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHotelBinding.inflate(inflater, container, false);
        // Ảnh bìa tràn lên thanh trạng thái: root chỉ nhận inset hai bên và dưới, inset trên cộng vào ảnh, thẻ và header
        SystemBars.applyInsetsPadding(binding.getRoot(), false, true);
        applyStatusBarInset();
        return binding.getRoot();
    }

    /** Cộng chiều cao thanh trạng thái vào ảnh bìa, lớp phủ, vị trí thẻ tìm kiếm và đệm trên của header. */
    private void applyStatusBarInset() {
        final int bannerBase = binding.ivHotelBanner.getLayoutParams().height;
        final ViewGroup.MarginLayoutParams cardBase = (ViewGroup.MarginLayoutParams) binding.cardSearch.getLayoutParams();
        final int cardTopBase = cardBase.topMargin;
        ViewCompat.setOnApplyWindowInsetsListener(binding.hotelTop, (v, insets) -> {
            int top = insets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout()).top;
            binding.ivHotelBanner.getLayoutParams().height = bannerBase + top;
            binding.vHotelOverlay.getLayoutParams().height = bannerBase + top;
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) binding.cardSearch.getLayoutParams();
            lp.topMargin = cardTopBase + top;
            binding.ivHotelBanner.requestLayout();
            binding.vHotelOverlay.requestLayout();
            binding.cardSearch.requestLayout();
            binding.hotelHeader.setPadding(binding.hotelHeader.getPaddingLeft(), top,
                    binding.hotelHeader.getPaddingRight(), binding.hotelHeader.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(binding.hotelTop);
    }

    @Override
    public void onStart() {
        super.onStart();
        SystemBars.setLightStatusBar(requireActivity(), false);
    }

    @Override
    public void onStop() {
        super.onStop();
        SystemBars.setLightStatusBar(requireActivity(), true);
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
        binding.tvCheckInDate.setText(dateShort(requireContext(), checkIn));
        binding.tvCheckOutDate.setText(dateShort(requireContext(), checkOut));
        binding.tvNights.setText(String.valueOf(nights()));
        binding.tvGuests.setText(getString(R.string.hotel_guests_dot_line, rooms, adults));
    }

    private int nights() {
        return (int) ChronoUnit.DAYS.between(checkIn, checkOut);
    }

    /** Các thành phố có khách sạn trong danh mục, theo thứ tự {@link #CITY_ORDER}. */
    @NonNull
    private List<String> cities() {
        List<String> result = new ArrayList<>();
        for (CatalogItem item : viewModel.catalogItems(ServiceType.HOTEL)) {
            String area = item.detail(CatalogItem.AREA);
            if (area != null && !result.contains(area)) {
                result.add(area);
            }
        }
        result.sort(Comparator.comparingInt(area -> {
            int index = CITY_ORDER.indexOf(area);
            return index < 0 ? CITY_ORDER.size() : index;
        }));
        return result;
    }

    private int hotelCount(@NonNull String forCity) {
        int count = 0;
        for (CatalogItem item : viewModel.catalogItems(ServiceType.HOTEL)) {
            if (forCity.equals(item.detail(CatalogItem.AREA))) {
                count++;
            }
        }
        return count;
    }

    private void pickCity() {
        List<String> cities = cities();
        List<String> counts = new ArrayList<>();
        for (String name : cities) {
            counts.add(getString(R.string.hotel_city_count, hotelCount(name)));
        }
        OptionListSheet.show(requireContext(), R.string.hotel_pick_city, cities, counts, cities.indexOf(city),
                index -> {
                    city = cities.get(index);
                    renderSearch();
                    renderSuggestions();
                });
    }

    private void pickGuests() {
        HotelGuestsSheet.show(requireContext(), rooms, adults, (pickedRooms, pickedAdults) -> {
            rooms = pickedRooms;
            adults = pickedAdults;
            renderSearch();
        });
    }

    /** Lịch chọn khoảng ngày nhận và trả phòng (từ hôm nay trở đi). */
    private void pickDates() {
        DateRangeSheet.show(requireContext(), viewModel.today(), checkIn, checkOut, (in, out) -> {
            checkIn = in;
            checkOut = out;
            renderSearch();
        });
    }

    private void renderSuggestions() {
        binding.listSuggest.removeAllViews();
        for (CatalogItem item : viewModel.catalogItems(ServiceType.HOTEL)) {
            if (city.equals(item.detail(CatalogItem.AREA))) {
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
        args.putInt(ARG_ROOMS, rooms);
        args.putInt(ARG_ADULTS, adults);
        NavHostFragment.findNavController(this).navigate(R.id.action_hotel_to_results, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
