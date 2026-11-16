package com.example.mobilebanking.presentation.feature.utilities;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.port.ProviderException;
import com.example.mobilebanking.presentation.common.component.SourceAccountCardView;
import com.example.mobilebanking.presentation.common.dialog.SourceAccountSheet;
import com.example.mobilebanking.presentation.common.util.MavToast;
import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

import java.time.LocalDate;
import java.util.List;

/** Lớp cơ sở cho các màn Tiện ích: cấp {@link UtilitiesViewModel} dùng chung (gắn với utilities_graph) và vài tiện ích hiển thị. */
public abstract class UtilityFragment extends Fragment {

    @NonNull
    protected UtilitiesViewModel utilitiesViewModel() {
        return new ViewModelProvider(
                NavHostFragment.findNavController(this).getViewModelStoreOwner(R.id.utilities_graph),
                ServiceLocator.viewModelFactory()).get(UtilitiesViewModel.class);
    }

    /**
     * Gắn thẻ tài khoản nguồn ở đầu màn: hiện tài khoản đang chọn, chạm thì mở sheet chọn tài khoản thanh toán khác.
     * Gọi trong onViewCreated.
     */
    protected void setupSourceCard(@NonNull SourceAccountCardView card, @NonNull UtilitiesViewModel viewModel) {
        Runnable refresh = () -> {
            List<Account> accounts = viewModel.getCheckingAccounts().getValue();
            card.bind(viewModel.getSourceAccount().getValue(), accounts != null && accounts.size() > 1);
        };
        viewModel.getSourceAccount().observe(getViewLifecycleOwner(), account -> refresh.run());
        viewModel.getCheckingAccounts().observe(getViewLifecycleOwner(), accounts -> refresh.run());
        card.setOnClickListener(v -> {
            List<Account> accounts = viewModel.getCheckingAccounts().getValue();
            if (accounts != null && accounts.size() > 1) {
                SourceAccountSheet.show(requireContext(), accounts, viewModel.getSourceAccount().getValue(),
                        viewModel::setSourceAccount);
            }
        });
    }

    /** Câu báo khi nhà cung cấp từ chối một lựa chọn. */
    @NonNull
    protected String messageFor(@NonNull ProviderException.Reason reason) {
        switch (reason) {
            case NOT_FOUND:
                return getString(R.string.fail_msg_not_found);
            case OUT_OF_STOCK:
                return getString(R.string.fail_msg_out_of_stock);
            case ALREADY_PAID:
                return getString(R.string.fail_msg_already_paid);
            default:
                return getString(R.string.fail_msg_invalid);
        }
    }

    protected void snack(@NonNull View anchor, @NonNull String message) {
        MavToast.make(anchor, message, Snackbar.LENGTH_LONG).show();
    }

    /** "Thứ 6, 16/10". */
    @NonNull
    protected static String dateLong(@NonNull Context context, @NonNull LocalDate date) {
        String[] names = context.getResources().getStringArray(R.array.weekday_long);
        return context.getString(R.string.date_with_weekday, names[date.getDayOfWeek().getValue() - 1],
                dayMonth(date));
    }

    /** "T6 16/10". */
    @NonNull
    protected static String dateShort(@NonNull Context context, @NonNull LocalDate date) {
        String[] names = context.getResources().getStringArray(R.array.weekday_short);
        return context.getString(R.string.date_short_with_weekday, names[date.getDayOfWeek().getValue() - 1],
                dayMonth(date));
    }

    @NonNull
    protected static String dayMonth(@NonNull LocalDate date) {
        return String.format(java.util.Locale.ROOT, "%02d/%02d", date.getDayOfMonth(), date.getMonthValue());
    }
}
