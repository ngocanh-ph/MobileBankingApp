package com.example.mobilebanking.feature.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentMovieBinding;
import com.example.mobilebanking.domain.model.CatalogItem;
import com.example.mobilebanking.domain.model.ServiceType;
import com.example.mobilebanking.domain.model.UtilityRequest;
import com.example.mobilebanking.domain.provider.ProviderException;
import com.example.mobilebanking.ui.util.ArtDrawables;
import com.google.android.material.chip.Chip;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Vé xem phim (Figma: Vé xem phim): chọn phim đang chiếu, ngày, suất chiếu và số ghế; hiện giá vé rồi sang màn Xác nhận.
 * Mỗi suất chiếu là một mục danh mục có tồn kho ghế riêng; số ghế tối đa theo số chỗ còn lại.
 */
public class MovieFragment extends UtilityFragment {

    private static final String STATE_MOVIE = "movie";
    private static final String STATE_DATE = "date";
    private static final String STATE_TIME = "time";
    private static final String STATE_QTY = "qty";
    private static final int MAX_SEATS = 6;

    private FragmentMovieBinding binding;
    private UtilitiesViewModel viewModel;
    private List<CatalogItem> showtimes = new ArrayList<>();
    private final List<String> movieIds = new ArrayList<>();
    private final Map<String, CatalogItem> movieSample = new LinkedHashMap<>();
    private List<LocalDate> dates = new ArrayList<>();
    private List<CatalogItem> times = new ArrayList<>();
    private int movieIndex;
    private int dateIndex;
    private int timeIndex = 1;
    private int qty = 2;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMovieBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        if (savedInstanceState != null) {
            movieIndex = savedInstanceState.getInt(STATE_MOVIE, 0);
            dateIndex = savedInstanceState.getInt(STATE_DATE, 0);
            timeIndex = savedInstanceState.getInt(STATE_TIME, 1);
            qty = savedInstanceState.getInt(STATE_QTY, 2);
        }
        binding.btnSeatsLess.setOnClickListener(v -> changeQty(-1));
        binding.btnSeatsMore.setOnClickListener(v -> changeQty(1));
        binding.btnContinue.setOnClickListener(v -> next());
        load();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_MOVIE, movieIndex);
        outState.putInt(STATE_DATE, dateIndex);
        outState.putInt(STATE_TIME, timeIndex);
        outState.putInt(STATE_QTY, qty);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            load();
        }
    }

    private void load() {
        showtimes = viewModel.catalogItems(ServiceType.MOVIE);
        movieIds.clear();
        movieSample.clear();
        for (CatalogItem item : showtimes) {
            String id = item.detail(CatalogItem.MOVIE_ID);
            if (!movieSample.containsKey(id)) {
                movieIds.add(id);
                movieSample.put(id, item);
            }
        }
        if (movieIds.isEmpty()) {
            binding.tvEmpty.setText(R.string.movie_empty);
            binding.tvEmpty.setVisibility(View.VISIBLE);
            binding.btnContinue.setEnabled(false);
            return;
        }
        movieIndex = Math.min(movieIndex, movieIds.size() - 1);
        renderPosters();
        renderMovie();
    }

    private void renderPosters() {
        binding.rowPosters.removeAllViews();
        for (int i = 0; i < movieIds.size(); i++) {
            CatalogItem sample = movieSample.get(movieIds.get(i));
            View poster = getLayoutInflater().inflate(R.layout.item_poster, binding.rowPosters, false);
            poster.findViewById(R.id.posterArt).setBackgroundResource(ArtDrawables.of(sample.getArt()));
            ((TextView) poster.findViewById(R.id.tvPosterTitle)).setText(sample.getTitle());
            View frame = poster.findViewById(R.id.posterFrame);
            frame.setSelected(i == movieIndex);
            final int index = i;
            frame.setOnClickListener(v -> {
                movieIndex = index;
                dateIndex = 0;
                timeIndex = 1;
                renderPosters();
                renderMovie();
            });
            binding.rowPosters.addView(poster);
        }
    }

    /** Hiện tên, thể loại, chip ngày và chip suất chiếu của phim đang chọn. */
    private void renderMovie() {
        String movieId = movieIds.get(movieIndex);
        CatalogItem sample = movieSample.get(movieId);
        binding.tvMovieTitle.setText(sample.getTitle());
        binding.tvMovieSub.setText(sample.getSubtitle());

        TreeSet<LocalDate> distinct = new TreeSet<>();
        for (CatalogItem item : showtimes) {
            if (movieId.equals(item.detail(CatalogItem.MOVIE_ID))) {
                distinct.add(LocalDate.parse(item.detail(CatalogItem.DATE)));
            }
        }
        dates = new ArrayList<>(distinct);
        dateIndex = Math.min(dateIndex, Math.max(0, dates.size() - 1));
        binding.chipDates.setOnCheckedStateChangeListener(null);
        binding.chipDates.removeAllViews();
        for (int i = 0; i < dates.size(); i++) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_term, binding.chipDates, false);
            chip.setId(View.generateViewId());
            chip.setTag(i);
            chip.setText(dateShort(requireContext(), dates.get(i)));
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
        renderTimes();
    }

    private void renderTimes() {
        String movieId = movieIds.get(movieIndex);
        String date = dates.isEmpty() ? "" : dates.get(dateIndex).toString();
        times = new ArrayList<>();
        for (CatalogItem item : showtimes) {
            if (movieId.equals(item.detail(CatalogItem.MOVIE_ID)) && date.equals(item.detail(CatalogItem.DATE))) {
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
                    renderSummary();
                }
            }
        });
        renderSummary();
    }

    @Nullable
    private CatalogItem selected() {
        return times.isEmpty() ? null : times.get(timeIndex);
    }

    private void renderSummary() {
        CatalogItem item = selected();
        if (item == null) {
            binding.btnContinue.setEnabled(false);
            return;
        }
        int max = Math.max(1, Math.min(MAX_SEATS, item.getStock()));
        qty = Math.max(1, Math.min(qty, max));
        binding.rowPrice.setValue(getString(R.string.movie_row_price_value, Money.format(item.getUnitPrice())));
        binding.tvSeats.setText(getString(R.string.movie_row_seats_value, qty));
        boolean soldOut = item.getStock() <= 0;
        binding.btnContinue.setEnabled(!soldOut);
        binding.tvEmpty.setText(R.string.movie_sold_out);
        binding.tvEmpty.setVisibility(soldOut ? View.VISIBLE : View.GONE);
    }

    private void changeQty(int delta) {
        CatalogItem item = selected();
        if (item == null) {
            return;
        }
        int max = Math.max(1, Math.min(MAX_SEATS, item.getStock()));
        qty = Math.max(1, Math.min(max, qty + delta));
        renderSummary();
    }

    private void next() {
        CatalogItem item = selected();
        if (item == null) {
            return;
        }
        Map<String, String> params = new HashMap<>();
        params.put(UtilityRequest.ITEM_ID, item.getId());
        params.put(UtilityRequest.QTY, Integer.toString(qty));
        ProviderException.Reason reason = viewModel.preparePurchase(new UtilityRequest(ServiceType.MOVIE, params));
        if (reason != null) {
            snack(binding.getRoot(), messageFor(reason));
            load();
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_movie_to_checkout);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
