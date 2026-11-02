package com.example.mobilebanking.presentation.banking.transfer;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.domain.rules.identity.ValidationResult;

/**
 * Lớp cơ sở cho các màn Chuyển tiền: cấp TransferViewModel dùng chung (gắn với transfer_graph nên giữ
 * người nhận, số tiền, tài khoản nguồn giữa các màn) và đổi mã lỗi nghiệp vụ sang câu tiếng Việt.
 */
public abstract class TransferFragment extends Fragment {

    @NonNull
    protected TransferViewModel transferViewModel() {
        return new ViewModelProvider(
                NavHostFragment.findNavController(this).getViewModelStoreOwner(R.id.transfer_graph),
                ServiceLocator.viewModelFactory()).get(TransferViewModel.class);
    }

    /** Câu báo lỗi cho một kết quả kiểm tra không hợp lệ (kèm số liệu hạn mức/số dư nếu có). */
    @NonNull
    protected String messageFor(@NonNull ValidationResult result) {
        long limit = result.getLimit();
        switch (result.getCode()) {
            case INSUFFICIENT_BALANCE:
                return getString(R.string.amount_error_insufficient, Money.format(limit));
            case EXCEEDS_PER_TXN_LIMIT:
                return getString(R.string.amount_error_per_txn, Money.format(limit));
            case EXCEEDS_DAILY_LIMIT:
                return getString(R.string.amount_error_daily, Money.format(limit));
            case EXCEEDS_INTERBANK_LIMIT:
                return getString(R.string.amount_error_interbank, Money.format(limit));
            case ACCOUNT_NOT_ACTIVE:
                return getString(R.string.amount_error_not_active);
            case SAME_ACCOUNT:
                return getString(R.string.amount_error_same_account);
            default:
                return "";
        }
    }
}
