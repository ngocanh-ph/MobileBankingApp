package com.example.mobilebanking.presentation.feature.utilities.movie;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.data.mock.MockMovies;
import com.example.mobilebanking.databinding.FragmentMovieBinding;
import com.example.mobilebanking.databinding.ItemMovieBinding;
import com.example.mobilebanking.domain.model.utility.MovieInfo;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.utilities.UtilityFragment;

/**
 * Vé xem phim (Figma V3: Đang chiếu / Sắp chiếu): danh sách phim theo tab. Phim đang chiếu có nút Đặt vé sang màn chọn
 * suất chiếu; phim sắp chiếu chỉ xem thông tin.
 */
public class MovieFragment extends UtilityFragment {

    public static final String ARG_MOVIE_ID = "movieId";
    private static final String STATE_NOW = "showingNow";

    private FragmentMovieBinding binding;
    private boolean showingNow = true;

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
        if (savedInstanceState != null) {
            showingNow = savedInstanceState.getBoolean(STATE_NOW, true);
        }
        binding.tabNow.setOnClickListener(v -> {
            showingNow = true;
            render();
        });
        binding.tabSoon.setOnClickListener(v -> {
            showingNow = false;
            render();
        });
        render();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_NOW, showingNow);
    }

    private void render() {
        styleTab(binding.tabNow, showingNow);
        styleTab(binding.tabSoon, !showingNow);
        binding.listMovies.removeAllViews();
        int count = 0;
        for (MovieInfo movie : MockMovies.MOVIES) {
            if (movie.isNowShowing() == showingNow) {
                count++;
                addMovie(movie);
            }
        }
        binding.tvCount.setText(showingNow
                ? getString(R.string.movie_count_now, count, MockMovies.CINEMAS.length)
                : getString(R.string.movie_count_soon, count));
    }

    private void addMovie(@NonNull MovieInfo movie) {
        ItemMovieBinding item = ItemMovieBinding.inflate(getLayoutInflater(), binding.listMovies, false);
        item.ivPoster.setImageResource(MoviePosters.of(movie.getId()));
        item.tvTitle.setText(movie.getTitle());
        item.tvGenre.setText(getString(R.string.movie_genre_minutes, movie.getGenre(), movie.getMinutes()));
        item.tvRelease.setText(getString(R.string.movie_release, DateUtils.formatDate(movie.getRelease())));
        boolean adult = "T18".equals(movie.getRating());
        item.tagRating.setText(movie.getRating());
        item.tagRating.setBackgroundResource(adult ? R.drawable.bg_tag_danger : R.drawable.bg_tag_warning);
        item.tagRating.setTextColor(ContextCompat.getColor(requireContext(),
                adult ? R.color.mav_state_danger : R.color.mav_state_warning));
        item.tagSoon.setVisibility(movie.isNowShowing() ? View.GONE : View.VISIBLE);
        item.btnBook.setVisibility(movie.isNowShowing() ? View.VISIBLE : View.GONE);
        // Phim đang chiếu: chạm cả thẻ hay nút Đặt vé đều sang chọn suất; phim sắp chiếu chỉ xem thông tin
        View.OnClickListener book = v -> {
            Bundle args = new Bundle();
            args.putString(ARG_MOVIE_ID, movie.getId());
            NavHostFragment.findNavController(this).navigate(R.id.action_movie_to_showtime, args);
        };
        item.btnBook.setOnClickListener(book);
        item.cardMovie.setOnClickListener(movie.isNowShowing() ? book : null);
        item.cardMovie.setClickable(movie.isNowShowing());
        binding.listMovies.addView(item.getRoot());
    }

    private void styleTab(@NonNull TextView tab, boolean selected) {
        tab.setBackgroundResource(selected ? R.drawable.bg_segment_selected_brand : 0);
        tab.setTextColor(ContextCompat.getColor(requireContext(),
                selected ? R.color.mav_text_on_brand : R.color.mav_text_secondary));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
