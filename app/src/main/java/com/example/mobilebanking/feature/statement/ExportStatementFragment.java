package com.example.mobilebanking.feature.statement;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.FormUtils;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentExportStatementBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.ui.dialog.ListPickerDialog;
import com.example.mobilebanking.ui.util.DateTextWatcher;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Xuất sao kê (Figma: Xuất sao kê): chọn tài khoản, khoảng thời gian (7 ngày, 30 ngày, tháng trước hoặc nhập ngày),
 * định dạng PDF. Tạo tệp cục bộ rồi sang màn "Sao kê sẵn sàng".
 */
public class ExportStatementFragment extends Fragment {

    private FragmentExportStatementBinding binding;
    private StatementViewModel viewModel;
    private boolean settingDates;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentExportStatementBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(NavHostFragment.findNavController(this)
                .getViewModelStoreOwner(R.id.statement_graph), ServiceLocator.viewModelFactory())
                .get(StatementViewModel.class);
        binding.optionPdf.setContent(R.drawable.ic_file_text, R.string.statement_format_pdf,
                R.string.statement_format_pdf_sub);
        binding.optionPdf.setOptionSelected(true);

        binding.etFrom.addTextChangedListener(new DateTextWatcher());
        binding.etTo.addTextChangedListener(new DateTextWatcher());
        TextWatcher manual = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!settingDates) {
                    binding.chipRanges.clearCheck(); // người dùng tự nhập ngày: bỏ chọn chip nhanh
                }
                binding.tilFrom.setError(null);
                binding.tilTo.setError(null);
                binding.tvError.setVisibility(View.GONE);
            }
        };
        binding.etFrom.addTextChangedListener(manual);
        binding.etTo.addTextChangedListener(manual);
        binding.chipRanges.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                applyPreset(ids.get(0));
            }
        });
        applyPreset(R.id.chipRange30);

        binding.cardAccount.setOnClickListener(v -> pickAccount());
        binding.btnCreate.setOnClickListener(v -> create());
        viewModel.getSelected().observe(getViewLifecycleOwner(), this::renderAccount);
        viewModel.getResult().observe(getViewLifecycleOwner(), this::renderResult);
    }

    private void renderAccount(@Nullable Account account) {
        if (account == null) {
            binding.tvAccountName.setText(R.string.statement_error_account);
            binding.tvAccountNumber.setText("");
            return;
        }
        binding.tvAccountName.setText(account.getName());
        binding.tvAccountNumber.setText(AccountNumberRule.format(account.getNumber()));
    }

    private void pickAccount() {
        List<Account> accounts = viewModel.getCheckingAccounts().getValue();
        if (accounts == null || accounts.isEmpty()) {
            return;
        }
        List<String> labels = new ArrayList<>();
        for (Account account : accounts) {
            labels.add(account.getName() + " · " + AccountNumberRule.format(account.getNumber()));
        }
        ListPickerDialog.show(requireContext(), R.string.statement_pick_account, labels,
                index -> viewModel.select(accounts.get(index)));
    }

    private void applyPreset(int chipId) {
        LocalDate today = viewModel.today();
        LocalDate from;
        LocalDate to = today;
        if (chipId == R.id.chipRange7) {
            from = today.minusDays(6);
        } else if (chipId == R.id.chipRangeLastMonth) {
            LocalDate firstOfThisMonth = today.withDayOfMonth(1);
            from = firstOfThisMonth.minusMonths(1);
            to = firstOfThisMonth.minusDays(1);
        } else {
            from = today.minusDays(29);
        }
        settingDates = true;
        binding.etFrom.setText(DateUtils.formatDate(from));
        binding.etTo.setText(DateUtils.formatDate(to));
        settingDates = false;
    }

    private void create() {
        FormUtils.hideKeyboard(requireActivity());
        if (viewModel.getSelected().getValue() == null) {
            showError(getString(R.string.statement_error_account));
            return;
        }
        LocalDate from = CustomerValidator.parseDate(String.valueOf(binding.etFrom.getText()));
        LocalDate to = CustomerValidator.parseDate(String.valueOf(binding.etTo.getText()));
        if (from == null) {
            binding.tilFrom.setError(getString(R.string.statement_error_date_format));
            return;
        }
        if (to == null) {
            binding.tilTo.setError(getString(R.string.statement_error_date_format));
            return;
        }
        if (from.isAfter(to)) {
            binding.tilFrom.setError(getString(R.string.statement_error_order));
            return;
        }
        if (to.isAfter(viewModel.today())) {
            binding.tilTo.setError(getString(R.string.statement_error_future));
            return;
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > StatementViewModel.MAX_DAYS) {
            binding.tilTo.setError(getString(R.string.statement_error_long, StatementViewModel.MAX_DAYS));
            return;
        }
        viewModel.generate(requireContext(), from, to);
    }

    private void renderResult(@Nullable Resource<StatementViewModel.Ready> resource) {
        boolean loading = resource != null && resource.status == Resource.Status.LOADING;
        binding.btnCreate.setEnabled(!loading);
        binding.btnCreate.setText(loading ? R.string.statement_creating : R.string.statement_create);
        if (resource == null || loading) {
            return;
        }
        viewModel.consumeResult();
        if (resource.status == Resource.Status.SUCCESS) {
            NavHostFragment.findNavController(this).navigate(R.id.action_export_to_ready);
        } else {
            showError(getString(R.string.statement_error_failed));
        }
    }

    private void showError(@NonNull String message) {
        binding.tvError.setText(message);
        binding.tvError.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
