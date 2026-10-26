package com.example.mobilebanking.feature.officer;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.rules.SavingInterestRule;
import com.example.mobilebanking.domain.rules.ValidationError;
import com.example.mobilebanking.domain.usecase.OfficerError;
import com.example.mobilebanking.ui.dialog.ListPickerDialog;

/**
 * Lớp cơ sở cho các màn của cán bộ: cấp {@link OfficerViewModel} dùng chung (gắn với officer_graph nên giữ nháp khách
 * hàng, khách đang chọn, khoản vay giữa các màn), đổi lỗi nghiệp vụ sang câu tiếng Việt.
 */
public abstract class OfficerFragment extends Fragment {

    @NonNull
    protected OfficerViewModel officerViewModel() {
        return new ViewModelProvider(
                NavHostFragment.findNavController(this).getViewModelStoreOwner(R.id.officer_graph),
                ServiceLocator.viewModelFactory()).get(OfficerViewModel.class);
    }

    /** ViewModel đăng ký lại khuôn mặt, cũng gắn với officer_graph để giữ lý do giữa màn nhập lý do và màn quét. */
    @NonNull
    protected ReEnrollFaceViewModel reEnrollViewModel() {
        return new ViewModelProvider(
                NavHostFragment.findNavController(this).getViewModelStoreOwner(R.id.officer_graph),
                ServiceLocator.viewModelFactory()).get(ReEnrollFaceViewModel.class);
    }

    /** Câu báo lỗi cho một lý do bị từ chối. */
    @NonNull
    protected String messageFor(@NonNull OfficerError error) {
        switch (error) {
            case FORBIDDEN:
                return getString(R.string.officer_error_forbidden);
            case CUSTOMER_NOT_FOUND:
                return getString(R.string.officer_error_customer_not_found);
            case CUSTOMER_NOT_ELIGIBLE:
                return getString(R.string.officer_error_not_eligible);
            case DUPLICATE_PHONE:
                return getString(R.string.officer_error_duplicate_phone);
            case DUPLICATE_NATIONAL_ID:
                return getString(R.string.officer_error_duplicate_cccd);
            case INVALID_AMOUNT:
                return getString(R.string.officer_error_invalid_amount);
            case BELOW_MIN_DEPOSIT:
                return getString(R.string.open_error_min_deposit, Money.format(SavingInterestRule.MIN_DEPOSIT));
            case RATE_NOT_FOUND:
                return getString(R.string.officer_error_rate_not_found);
            case INVALID_RATE:
                return getString(R.string.officer_error_invalid_rate);
            case INVALID_ACCOUNT_TYPE:
                return getString(R.string.officer_error_invalid_account_type);
            case REPAY_ACCOUNT_INVALID:
                return getString(R.string.officer_error_repay_invalid);
            case SERVICE_UNAVAILABLE:
                return getString(R.string.officer_error_service_unavailable);
            default:
                return getString(R.string.officer_error_number_unavailable);
        }
    }

    /** Hộp thoại chọn khách đã eKYC; chọn xong thì lưu vào ViewModel dùng chung. */
    protected void pickCustomer(@NonNull List<Customer> customers, @NonNull OfficerViewModel viewModel) {
        List<String> labels = new ArrayList<>();
        for (Customer customer : customers) {
            labels.add(getString(R.string.officer_customer_option, customer.getFullName(), customer.getCif()));
        }
        ListPickerDialog.show(requireContext(), R.string.officer_pick_customer_title, labels,
                index -> viewModel.selectCustomer(customers.get(index)));
    }

    @NonNull
    protected static String textOf(@NonNull TextView view) {
        CharSequence text = view.getText();
        return text == null ? "" : text.toString();
    }

    protected void hideKeyboard() {
        View focus = requireActivity().getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) requireContext().getSystemService(
                    Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            }
        }
    }

    /** Xóa lỗi của ô ngay khi người dùng gõ lại. */
    protected static void clearErrorOnEdit(@NonNull TextView field, @NonNull TextInputLayout layout) {
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                layout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    /** Lỗi form khách hàng: chọn câu theo ô và lý do. */
    @Nullable
    protected String customerFieldMessage(@Nullable ValidationError error, int emptyRes, int invalidRes,
                                          int rangeRes) {
        if (error == null) {
            return null;
        }
        switch (error) {
            case EMPTY:
                return getString(emptyRes);
            case OUT_OF_RANGE:
                return getString(rangeRes);
            default:
                return getString(invalidRes);
        }
    }
}
