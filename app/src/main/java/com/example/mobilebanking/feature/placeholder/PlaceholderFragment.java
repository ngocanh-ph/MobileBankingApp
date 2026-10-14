package com.example.mobilebanking.feature.placeholder;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentPlaceholderBinding;

/**
 * Màn tạm cho các tính năng chưa làm (chuyển tiền, tiện ích, bản đồ, cài đặt, thống kê...).
 * Nhận tiêu đề qua argument "title"; "showBack" = false khi dùng làm màn gốc của tab.
 */
public class PlaceholderFragment extends Fragment {

    public static final String ARG_TITLE = "title";
    public static final String ARG_SHOW_BACK = "showBack";
    public static final String ARG_MESSAGE = "message";

    @NonNull
    public static Bundle args(@NonNull String title, boolean showBack) {
        Bundle bundle = new Bundle();
        bundle.putString(ARG_TITLE, title);
        bundle.putBoolean(ARG_SHOW_BACK, showBack);
        return bundle;
    }

    /** Như {@link #args(String, boolean)} kèm dòng nội dung riêng thay cho "Sẽ có ở khối sau". */
    @NonNull
    public static Bundle args(@NonNull String title, boolean showBack, @NonNull String message) {
        Bundle bundle = args(title, showBack);
        bundle.putString(ARG_MESSAGE, message);
        return bundle;
    }

    /** Mở màn "Sẽ có ở khối sau" với tiêu đề của tính năng chưa làm. */
    public static void open(@NonNull Fragment from, @StringRes int titleRes) {
        NavHostFragment.findNavController(from).navigate(R.id.action_global_placeholder,
                args(from.getString(titleRes), true));
    }

    private FragmentPlaceholderBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPlaceholderBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle arguments = getArguments();
        binding.header.setTitle(arguments == null ? null : arguments.getString(ARG_TITLE));
        binding.header.setBackVisible(arguments == null || arguments.getBoolean(ARG_SHOW_BACK, true));
        String message = arguments == null ? null : arguments.getString(ARG_MESSAGE);
        if (message != null) {
            binding.tvMessage.setText(message);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
