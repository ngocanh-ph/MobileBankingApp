package com.example.mobilebanking.presentation.feature.utilities.movie;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.data.mock.MockMovies;
import com.example.mobilebanking.databinding.DialogCinemaPickerBinding;
import com.example.mobilebanking.databinding.FragmentMovieShowtimeBinding;
import com.example.mobilebanking.databinding.ItemCinemaOptionBinding;
import com.example.mobilebanking.domain.model.utility.CatalogItem;
import com.example.mobilebanking.domain.model.utility.MovieInfo;
import com.example.mobilebanking.domain.model.utility.ServiceType;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.utilities.UtilitiesViewModel;
import com.example.mobilebanking.presentation.feature.utilities.UtilityFragment;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * Vé xem phim, chọn suất chiếu (Figma V3): thông tin phim, rạp (chọn trong sheet), ngày chiếu và suất chiếu. Tiếp tục sang
 * sơ đồ chọn ghế của suất đã chọn.
 */
public class MovieShowtimeFragment extends UtilityFragment {

    public static final String ARG_ITEM_ID = "itemId";
    private static final String STATE_CINEMA = "cinema";
    private static final String STATE_DATE = "date";
    private static final String STATE_TIME = "time";

    private FragmentMovieShowtimeBinding binding;
    private UtilitiesViewModel viewModel;
    private MovieInfo movie;
    private List<CatalogItem> showtimes = new ArrayList<>();
    private List<LocalDate> dates = new ArrayList<>();
    private List<CatalogItem> times = new ArrayList<>();
    private int cinemaIndex;
    private int dateIndex;
    private int timeIndex = 1;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMovieShowtimeBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        String movieId = getArguments() == null ? null : getArguments().getString(MovieFragment.ARG_MOVIE_ID);
        movie = movieId == null ? null : MockMovies.find(movieId);
        if (movie == null) {
            view.post(() -> NavHostFragment.findNavController(this).popBackStack());
            return;
        }
        if (savedInstanceState != null) {
            cinemaIndex = savedInstanceState.getInt(STATE_CINEMA, 0);
            dateIndex = savedInstanceState.getInt(STATE_DATE, 0);
            timeIndex = savedInstanceState.getInt(STATE_TIME, 1);
        }
        binding.tvMovieTitle.setText(movie.getTitle());
        binding.tvMovieSub.setText(getString(R.string.movie_info_line, movie.getGenre(), movie.getMinutes(),
                movie.getRating()));
        binding.etCinema.setOnClickListener(v -> pickCinema());
        binding.tilCinema.setEndIconOnClickListener(v -> pickCinema());
        binding.btnContinue.setOnClickListener(v -> next());
        load();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_CINEMA, cinemaIndex);
        outState.putInt(STATE_DATE, dateIndex);
        outState.putInt(STATE_TIME, timeIndex);
    }

    /** Tải lại tồn kho mỗi khi quay lại màn (sau khi đặt, ghế đã đổi). */
    @Override
    public void onResume() {
        super.onResume();
        if (binding != null && movie != null) {
            load();
        }
    }

    private void load() {
        showtimes = new ArrayList<>();
        for (CatalogItem item : viewModel.catalogItems(ServiceType.MOVIE)) {
            if (movie.getId().equals(item.detail(CatalogItem.MOVIE_ID))) {
                showtimes.add(item);
            }
        }
        TreeSet<LocalDate> distinct = new TreeSet<>();
        for (CatalogItem item : showtimes) {
            distinct.add(LocalDate.parse(item.detail(CatalogItem.DATE)));
        }
        dates = new ArrayList<>(distinct);
        dateIndex = Math.min(dateIndex, Math.max(0, dates.size() - 1));
        binding.etCinema.setText(MockMovies.CINEMAS[cinemaIndex][1]);
        renderDates();
        renderTimes();
    }

    private void renderDates() {
        binding.chipDates.setOnCheckedStateChangeListener(null);
        binding.chipDates.removeAllViews();
        LocalDate today = viewModel.today();
        for (int i = 0; i < dates.size(); i++) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_term, binding.chipDates, false);
            chip.setId(View.generateViewId());
            chip.setTag(i);
            String dm = dayMonth(dates.get(i));
            chip.setText(dates.get(i).equals(today) ? getString(R.string.movie_today_chip, dm) : dm);
            chip.setChecked(i == dateIndex);
            binding.chipDates.addView(chip);
        }
        binding.chipDates.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                Chip chip = group.findViewById(ids.get(0));
                if (chip != null && chip.getTag() instanceof Integer) {
                    dateIndex = (Integer) chip.getTag();
                    renderTimes();
                }
            }
        });
    }

    private void renderTimes() {
        String cinema = MockMovies.CINEMAS[cinemaIndex][1];
        String date = dates.isEmpty() ? "" : dates.get(dateIndex).toString();
        times = new ArrayList<>();
        for (CatalogItem item : showtimes) {
            if (cinema.equals(item.detail(CatalogItem.CINEMA)) && date.equals(item.detail(CatalogItem.DATE))) {
                times.add(item);
            }
        }
        times.sort(Comparator.comparing(item -> item.detail(CatalogItem.TIME)));
        timeIndex = Math.min(timeIndex, Math.max(0, times.size() - 1));
        binding.chipTimes.setOnCheckedStateChangeListener(null);
        binding.chipTimes.removeAllViews();
        for (int i = 0; i < times.size(); i++) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_term, binding.chipTimes, false);
            chip.setId(View.generateViewId());
            chip.setTag(i);
            chip.setText(times.get(i).detail(CatalogItem.TIME));
            chip.setEnabled(times.get(i).getStock() > 0);
            chip.setChecked(i == timeIndex);
            binding.chipTimes.addView(chip);
        }
        binding.chipTimes.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                Chip chip = group.findViewById(ids.get(0));
                if (chip != null && chip.getTag() instanceof Integer) {
                    timeIndex = (Integer) chip.getTag();
                    updateContinue();
                }
            }
        });
        binding.tvEmpty.setVisibility(times.isEmpty() ? View.VISIBLE : View.GONE);
        updateContinue();
    }

    private void updateContinue() {
        boolean ok = !times.isEmpty() && timeIndex < times.size() && times.get(timeIndex).getStock() > 0;
        binding.btnContinue.setEnabled(ok);
    }

    /** Sheet "Chọn rạp": mỗi rạp một dòng, rạp đang chọn tô tím kèm dấu tick. */
    private void pickCinema() {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        DialogCinemaPickerBinding sheet = DialogCinemaPickerBinding.inflate(getLayoutInflater());
        for (int i = 0; i < MockMovies.CINEMAS.length; i++) {
            final int index = i;
            ItemCinemaOptionBinding row = ItemCinemaOptionBinding.inflate(getLayoutInflater(), sheet.listCinemas, false);
            row.tvName.setText(MockMovies.CINEMAS[i][1]);
            row.tvArea.setText(MockMovies.CINEMAS[i][2]);
            boolean selected = i == cinemaIndex;
            row.ivCheck.setVisibility(selected ? View.VISIBLE : View.GONE);
            if (selected) {
                row.getRoot().setBackgroundResource(R.drawable.bg_option_selected);
            }
            row.getRoot().setOnClickListener(v -> {
                cinemaIndex = index;
                dialog.dismiss();
                binding.etCinema.setText(MockMovies.CINEMAS[index][1]);
                renderTimes();
            });
            sheet.listCinemas.addView(row.getRoot());
        }
        dialog.setContentView(sheet.getRoot());
        dialog.show();
    }

    private void next() {
        if (times.isEmpty() || timeIndex >= times.size()) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(ARG_ITEM_ID, times.get(timeIndex).getId());
        NavHostFragment.findNavController(this).navigate(R.id.action_showtime_to_seats, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
