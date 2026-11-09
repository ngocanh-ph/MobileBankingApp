package com.example.mobilebanking.presentation.feature.officer.account;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Percent;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.databinding.FragmentManageAccountsBinding;
import com.example.mobilebanking.databinding.ItemCheckRowBinding;
import com.example.mobilebanking.databinding.ItemManageAccountBinding;
import com.example.mobilebanking.databinding.ItemManageRowBinding;
import com.example.mobilebanking.databinding.SheetManageAccountBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.usecase.account.ManageAccountUseCase;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;

/**
 * Quản lý tài khoản của khách (Figma: Quản lý tài khoản · Thanh toán / Tiết kiệm / Tiền vay và các sheet Khóa, Đóng,
 * Chưa thể đóng). Cán bộ khóa hoặc mở khóa tài khoản thanh toán, đóng bất kỳ loại tài khoản nào khi đã hết tiền hay nợ.
 * Khách được chọn ở màn Tra cứu; mọi thao tác bắt buộc lý do và ghi audit ({@link ManageAccountUseCase}).
 */
public class ManageAccountsFragment extends OfficerFragment {

    private static final String STATE_TAB = "tab";
    private static final int TAB_CHECKING = 0;
    private static final int TAB_SAVING = 1;
    private static final int TAB_LOAN = 2;

    private FragmentManageAccountsBinding binding;
    private ManageAccountsViewModel viewModel;
    private List<Account> accounts = new ArrayList<>();
    private int tab = TAB_CHECKING;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentManageAccountsBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Customer customer = officerViewModel().getSelectedCustomer().getValue();
        if (customer == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        if (savedInstanceState != null) {
            tab = savedInstanceState.getInt(STATE_TAB, TAB_CHECKING);
        }
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(ManageAccountsViewModel.class);
        bindCustomer(customer);
        binding.tabChecking.setOnClickListener(v -> selectTab(TAB_CHECKING));
        binding.tabSaving.setOnClickListener(v -> selectTab(TAB_SAVING));
        binding.tabLoan.setOnClickListener(v -> selectTab(TAB_LOAN));
        viewModel.accountsOf(customer.getUid()).observe(getViewLifecycleOwner(), resource -> {
            if (resource == null || binding == null) {
                return;
            }
            if (resource.status == Resource.Status.ERROR) {
                MavToast.show(requireContext(), R.string.ma_load_failed);
            }
            if (resource.data != null) {
                accounts = resource.data;
                render();
            }
        });
        viewModel.getOutcomes().observe(getViewLifecycleOwner(), event -> {
            ManageAccountsViewModel.Outcome outcome = event.getContentIfNotHandled();
            if (outcome != null && binding != null) {
                onOutcome(outcome);
            }
        });
        render();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, tab);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void selectTab(int newTab) {
        tab = newTab;
        render();
    }

    private void bindCustomer(@NonNull Customer customer) {
        binding.tvCustomerName.setText(customer.getFullName());
        binding.tvCustomerSub.setText(getString(R.string.ma_hero_sub, customer.getCif(), maskedPhone(customer.getPhone())));
        binding.tvCustomerStatus.setText(customer.getStatus() == CustomerStatus.LOCKED
                ? R.string.ma_badge_frozen : R.string.ma_badge_active);
    }

    /** "0901234567" thành "0901 *** 567". */
    @NonNull
    private static String maskedPhone(@Nullable String phone) {
        if (phone == null || phone.length() < 7) {
            return phone == null ? "" : phone;
        }
        return phone.substring(0, 4) + " *** " + phone.substring(phone.length() - 3);
    }

    private static boolean isOpen(@NonNull Account account) {
        return account.getStatus() != AccountStatus.CLOSED;
    }

    private int countOpen(@NonNull AccountType type) {
        int count = 0;
        for (Account account : accounts) {
            if (account.getType() == type && isOpen(account)) {
                count++;
            }
        }
        return count;
    }

    private void render() {
        if (binding == null) {
            return;
        }
        binding.tvStatChecking.setText(String.valueOf(countOpen(AccountType.CHECKING)));
        binding.tvStatSaving.setText(String.valueOf(countOpen(AccountType.SAVING)));
        binding.tvStatLoan.setText(String.valueOf(countOpen(AccountType.MORTGAGE)));
        styleTab(binding.tabChecking, tab == TAB_CHECKING);
        styleTab(binding.tabSaving, tab == TAB_SAVING);
        styleTab(binding.tabLoan, tab == TAB_LOAN);

        AccountType type = tab == TAB_SAVING ? AccountType.SAVING : tab == TAB_LOAN ? AccountType.MORTGAGE
                : AccountType.CHECKING;
        binding.listAccounts.removeAllViews();
        int shown = 0;
        // Tài khoản còn hiệu lực trước, tài khoản đã đóng sau
        for (int pass = 0; pass < 2; pass++) {
            for (Account account : accounts) {
                if (account.getType() != type || isOpen(account) != (pass == 0)) {
                    continue;
                }
                ItemManageAccountBinding card = ItemManageAccountBinding.inflate(getLayoutInflater(),
                        binding.listAccounts, false);
                bindAccount(card, account);
                binding.listAccounts.addView(card.getRoot());
                shown++;
            }
        }
        binding.tvEmpty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private void styleTab(@NonNull android.widget.TextView tabView, boolean selected) {
        tabView.setBackgroundResource(selected ? R.drawable.bg_segment_selected : 0);
        tabView.setTextColor(ContextCompat.getColor(requireContext(),
                selected ? R.color.mav_text_brand : R.color.mav_text_secondary));
    }

    // ---- thẻ tài khoản ----

    private void bindAccount(@NonNull ItemManageAccountBinding card, @NonNull Account account) {
        boolean open = isOpen(account);
        AccountStatus status = account.getStatus();
        card.tvTitle.setText(account.getName());
        switch (account.getType()) {
            case CHECKING:
                card.ivIcon.setImageResource(R.drawable.ic_wallet);
                card.tvSub.setText(account.getFormattedNumber());
                addRow(card, R.string.ma_row_balance, Money.format(account.getBalance()), true);
                break;
            case SAVING:
                card.ivIcon.setImageResource(R.drawable.ic_percent);
                card.tvSub.setText(getString(R.string.ma_account_number_saving, account.getFormattedNumber()));
                addRow(card, R.string.ma_row_principal,
                        Money.format(open ? account.getBalance() : account.getSavingPrincipal()), true);
                if (account.getAnnualRatePercent() != null && account.getMaturityDate() != null) {
                    addRow(card, R.string.ma_row_rate_maturity, getString(R.string.ma_rate_maturity_value,
                            Percent.format(account.getAnnualRatePercent()),
                            DateUtils.formatDate(account.getMaturityDate())), false);
                }
                card.tvHint.setVisibility(open && account.getBalance() > 0 ? View.VISIBLE : View.GONE);
                break;
            default:
                card.ivIcon.setImageResource(R.drawable.ic_building);
                card.tvSub.setText(getString(R.string.ma_account_number_loan, account.getFormattedNumber()));
                addRow(card, R.string.ma_row_outstanding, Money.format(account.getBalance()), true);
                if (open && account.getNextDueDate() != null) {
                    addRow(card, R.string.ma_row_due_date, DateUtils.formatDate(account.getNextDueDate()), false);
                }
                if (open && account.getNextDueAmount() != null) {
                    addRow(card, R.string.ma_row_due_amount, Money.format(account.getNextDueAmount()), false);
                }
                card.boxWarn.setVisibility(open && account.getBalance() > 0 ? View.VISIBLE : View.GONE);
                break;
        }
        bindBadge(card, account);
        if (!open) {
            card.rowActions.setVisibility(View.GONE);
            return;
        }
        boolean checking = account.getType() == AccountType.CHECKING;
        card.btnPrimary.setVisibility(checking ? View.VISIBLE : View.GONE);
        if (checking) {
            boolean frozen = status == AccountStatus.FROZEN;
            card.btnPrimary.setText(frozen ? R.string.ma_unlock : R.string.ma_lock);
            card.btnPrimary.setIconResource(R.drawable.ic_lock);
            card.btnPrimary.setOnClickListener(v -> {
                if (frozen) {
                    showReasonSheet(account, ManageAccountsViewModel.Action.UNLOCK);
                } else {
                    showReasonSheet(account, ManageAccountsViewModel.Action.LOCK);
                }
            });
        }
        card.btnClose.setText(account.getType() == AccountType.SAVING ? R.string.ma_close_saving : R.string.ma_close);
        // Chưa đóng được thì mờ đi nhưng vẫn bấm để xem lý do
        card.btnClose.setAlpha(viewModel.closeBlocker(account) == null ? 1f : 0.4f);
        card.btnClose.setOnClickListener(v -> onCloseClicked(account));
    }

    private void addRow(@NonNull ItemManageAccountBinding card, @StringRes int label, @NonNull String value,
                        boolean big) {
        ItemManageRowBinding row = ItemManageRowBinding.inflate(getLayoutInflater(), card.panelRows, false);
        row.tvLabel.setText(label);
        row.tvValue.setText(value);
        if (big) {
            row.tvValue.setTextAppearance(R.style.MAV_TextAppearance_H3);
        }
        card.panelRows.addView(row.getRoot());
    }

    private void bindBadge(@NonNull ItemManageAccountBinding card, @NonNull Account account) {
        @StringRes int text;
        @DrawableRes int bg;
        @ColorRes int color;
        if (account.getStatus() == AccountStatus.CLOSED) {
            text = R.string.ma_badge_closed; bg = R.drawable.bg_pill_muted; color = R.color.mav_text_secondary;
        } else if (account.getStatus() == AccountStatus.FROZEN) {
            text = R.string.ma_badge_frozen; bg = R.drawable.bg_pill_danger; color = R.color.mav_state_danger;
        } else if (account.getType() == AccountType.MORTGAGE) {
            text = R.string.ma_badge_loan; bg = R.drawable.bg_pill_warning; color = R.color.mav_state_warning;
        } else if (account.getType() == AccountType.SAVING) {
            text = R.string.ma_badge_saving; bg = R.drawable.bg_pill_success; color = R.color.mav_state_success;
        } else {
            text = R.string.ma_badge_active; bg = R.drawable.bg_pill_success; color = R.color.mav_state_success;
        }
        card.tvBadge.setText(text);
        card.tvBadge.setBackgroundResource(bg);
        card.tvBadge.setTextColor(ContextCompat.getColor(requireContext(), color));
    }

    // ---- sheet xác nhận ----

    private void onCloseClicked(@NonNull Account account) {
        ManageAccountUseCase.Error blocker = viewModel.closeBlocker(account);
        if (blocker == null) {
            showReasonSheet(account, ManageAccountsViewModel.Action.CLOSE);
        } else {
            showBlockedSheet(account, blocker);
        }
    }

    private String sheetSub(@NonNull Account account) {
        return account.getName() + " · " + account.getFormattedNumber();
    }

    /** Sheet nhập lý do cho khóa, mở khóa hoặc đóng (đóng kèm danh sách điều kiện đã đạt). */
    private void showReasonSheet(@NonNull Account account, @NonNull ManageAccountsViewModel.Action action) {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        SheetManageAccountBinding sheet = SheetManageAccountBinding.inflate(getLayoutInflater());
        dialog.setContentView(sheet.getRoot());
        sheet.tvSheetSub.setText(sheetSub(account));
        boolean danger = action != ManageAccountsViewModel.Action.UNLOCK;
        switch (action) {
            case LOCK:
                sheet.tvSheetTitle.setText(R.string.ma_lock_title);
                sheet.tvReasonLabel.setText(R.string.ma_lock_reason);
                sheet.tilReason.setHint(R.string.ma_lock_reason_hint);
                sheet.tvNote.setText(R.string.ma_lock_note);
                sheet.btnConfirmDanger.setText(R.string.ma_lock_confirm);
                break;
            case UNLOCK:
                sheet.tvSheetTitle.setText(R.string.ma_unlock_title);
                sheet.tvReasonLabel.setText(R.string.ma_unlock_reason);
                sheet.tilReason.setHint(R.string.ma_unlock_reason_hint);
                sheet.tvNote.setText(R.string.ma_unlock_note);
                sheet.btnConfirmBrand.setText(R.string.ma_unlock_confirm);
                break;
            default:
                sheet.tvSheetTitle.setText(R.string.ma_close_title);
                sheet.tvReasonLabel.setText(R.string.ma_close_reason);
                sheet.tilReason.setHint(R.string.ma_close_reason_hint);
                sheet.tvNote.setText(R.string.ma_close_note);
                sheet.btnConfirmDanger.setText(R.string.ma_close_confirm);
                addCheck(sheet, getString(account.getType() == AccountType.CHECKING ? R.string.ma_check_balance_zero
                        : account.getType() == AccountType.SAVING ? R.string.ma_check_saving_empty
                        : R.string.ma_check_loan_paid), true);
                if (account.getType() == AccountType.CHECKING) {
                    addCheck(sheet, getString(R.string.ma_check_no_pending), true);
                    addCheck(sheet, getString(R.string.ma_check_other_checking), true);
                }
                break;
        }
        sheet.btnConfirmDanger.setVisibility(danger ? View.VISIBLE : View.GONE);
        sheet.btnConfirmBrand.setVisibility(danger ? View.GONE : View.VISIBLE);
        sheet.btnCancel.setOnClickListener(v -> dialog.dismiss());
        View.OnClickListener confirm = v -> {
            CharSequence typed = sheet.etReason.getText();
            String reason = typed == null ? "" : typed.toString().trim();
            if (reason.isEmpty()) {
                sheet.tilReason.setError(getString(R.string.ma_err_reason_required));
                return;
            }
            dialog.dismiss();
            viewModel.run(action, account.getNumber(), reason);
        };
        sheet.btnConfirmDanger.setOnClickListener(confirm);
        sheet.btnConfirmBrand.setOnClickListener(confirm);
        dialog.show();
    }

    /** Sheet báo chưa đóng được, nêu rõ điều kiện nào chưa đạt. */
    private void showBlockedSheet(@NonNull Account account, @NonNull ManageAccountUseCase.Error blocker) {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        SheetManageAccountBinding sheet = SheetManageAccountBinding.inflate(getLayoutInflater());
        dialog.setContentView(sheet.getRoot());
        sheet.tvSheetTitle.setText(account.getType() == AccountType.CHECKING ? R.string.ma_blocked_title_checking
                : account.getType() == AccountType.SAVING ? R.string.ma_blocked_title_saving
                : R.string.ma_blocked_title_loan);
        sheet.tvSheetSub.setText(sheetSub(account));
        String amount = Money.format(account.getBalance());
        switch (blocker) {
            case HAS_BALANCE:
                addCheck(sheet, account.getType() == AccountType.SAVING
                        ? getString(R.string.ma_blocked_saving, amount) : getString(R.string.ma_blocked_balance, amount),
                        false);
                break;
            case HAS_DEBT:
                addCheck(sheet, getString(R.string.ma_blocked_debt, amount), false);
                if (account.getNextDueDate() != null) {
                    addCheck(sheet, getString(R.string.ma_row_due_date) + " " + DateUtils.formatDate(account.getNextDueDate()),
                            false);
                }
                break;
            case SOLE_PAYMENT_ACCOUNT:
                addCheck(sheet, getString(R.string.ma_blocked_sole), false);
                break;
            case USED_FOR_LOAN_REPAYMENT:
                addCheck(sheet, getString(R.string.ma_blocked_loan_repay), false);
                break;
            default:
                addCheck(sheet, getString(R.string.ma_err_state), false);
                break;
        }
        sheet.blockReason.setVisibility(View.GONE);
        sheet.boxNote.setVisibility(View.GONE);
        sheet.btnCancel.setVisibility(View.GONE);
        sheet.btnConfirmDanger.setVisibility(View.GONE);
        sheet.btnConfirmBrand.setVisibility(View.VISIBLE);
        sheet.btnConfirmBrand.setText(R.string.ma_blocked_ok);
        sheet.btnConfirmBrand.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void addCheck(@NonNull SheetManageAccountBinding sheet, @NonNull String text, boolean ok) {
        ItemCheckRowBinding row = ItemCheckRowBinding.inflate(getLayoutInflater(), sheet.listChecks, false);
        row.tvText.setText(text);
        row.flDot.setBackgroundResource(ok ? R.drawable.bg_check_ok : R.drawable.bg_check_fail);
        row.ivDot.setImageResource(ok ? R.drawable.ic_check : R.drawable.ic_x);
        ImageViewCompat.setImageTintList(row.ivDot, ColorStateList.valueOf(ContextCompat.getColor(requireContext(),
                ok ? R.color.mav_state_success : R.color.mav_state_danger)));
        sheet.listChecks.addView(row.getRoot());
    }

    // ---- kết quả ----

    private void onOutcome(@NonNull ManageAccountsViewModel.Outcome outcome) {
        if (outcome.result.isSuccess()) {
            MavToast.show(requireContext(), outcome.action == ManageAccountsViewModel.Action.LOCK ? R.string.ma_done_lock
                    : outcome.action == ManageAccountsViewModel.Action.UNLOCK ? R.string.ma_done_unlock
                    : R.string.ma_done_close);
            return;
        }
        ManageAccountUseCase.Error error = outcome.result.getError();
        if (error == null) {
            MavToast.show(requireContext(), R.string.ma_err_generic);
            return;
        }
        switch (error) {
            case FORBIDDEN:
                MavToast.show(requireContext(), R.string.officer_error_forbidden);
                break;
            case REASON_REQUIRED:
                MavToast.show(requireContext(), R.string.ma_err_reason_required);
                break;
            case REASON_TOO_LONG:
                MavToast.show(requireContext(), R.string.ma_err_reason_long);
                break;
            case NOT_FOUND:
                MavToast.show(requireContext(), R.string.officer_error_customer_not_found);
                break;
            default:
                MavToast.show(requireContext(), R.string.ma_err_state);
                break;
        }
    }
}
