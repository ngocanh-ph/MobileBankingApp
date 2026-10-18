package com.example.mobilebanking.feature.statement;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentStatementReadyBinding;
import com.example.mobilebanking.domain.statement.Statement;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;

/**
 * Sao kê sẵn sàng (Figma: Sao kê sẵn sàng): thông tin tệp PDF và tóm tắt kỳ; nút Chia sẻ (ACTION_SEND) và Mở
 * (ACTION_VIEW). Tệp ở cacheDir/statements, chia sẻ qua FileProvider chỉ với quyền đọc tạm thời.
 */
public class StatementReadyFragment extends Fragment {

    private static final String MIME_PDF = "application/pdf";

    private FragmentStatementReadyBinding binding;
    private StatementViewModel.Ready ready;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentStatementReadyBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        StatementViewModel viewModel = new ViewModelProvider(NavHostFragment.findNavController(this)
                .getViewModelStoreOwner(R.id.statement_graph), ServiceLocator.viewModelFactory())
                .get(StatementViewModel.class);
        ready = viewModel.getReady().getValue();
        if (ready == null) {
            view.post(() -> NavHostFragment.findNavController(this).popBackStack());
            return;
        }
        Statement s = ready.statement;
        binding.tvFileName.setText(ready.file.getName());
        binding.tvFileInfo.setText(getString(R.string.statement_file_info, sizeText(ready.sizeBytes), ready.pages));
        setRow(binding.rowPeriod, R.string.statement_period_label, getString(R.string.pdf_period_range,
                DateUtils.formatDate(s.getFrom()), DateUtils.formatDate(s.getTo())));
        setRow(binding.rowCount, R.string.statement_count_label, String.valueOf(s.getTransactionCount()));
        setRow(binding.rowIncome, R.string.statement_income_label, Money.formatSigned(s.getTotalIncome(), true));
        setRow(binding.rowExpense, R.string.statement_expense_label, Money.formatSigned(s.getTotalExpense(), false));
        setRow(binding.rowClosing, R.string.statement_closing_label, Money.format(s.getClosingBalance()));
        binding.btnShare.setOnClickListener(v -> share());
        binding.btnOpen.setOnClickListener(v -> open());
    }

    private void setRow(@NonNull com.example.mobilebanking.ui.components.InfoRowView row, int label,
                        @NonNull String value) {
        row.setLabel(getString(label));
        row.setValue(value);
    }

    @NonNull
    private static String sizeText(long bytes) {
        return Math.max(1, (bytes + 512) / 1024) + " KB";
    }

    @Nullable
    private Uri uri() {
        File file = ready.file;
        if (!file.exists()) {
            Snackbar.make(binding.getRoot(), R.string.statement_missing, Snackbar.LENGTH_LONG).show();
            return null;
        }
        return FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".fileprovider", file);
    }

    private void share() {
        Uri uri = uri();
        if (uri == null) {
            return;
        }
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType(MIME_PDF)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, getString(R.string.statement_share_title)));
    }

    private void open() {
        Uri uri = uri();
        if (uri == null) {
            return;
        }
        Intent view = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, MIME_PDF)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NO_HISTORY);
        try {
            startActivity(view);
        } catch (ActivityNotFoundException e) {
            Snackbar.make(binding.getRoot(), R.string.statement_no_viewer, Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
