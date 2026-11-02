package com.example.mobilebanking.presentation.banking.history;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.presentation.common.component.TransactionRowView;

/** Danh sách giao dịch dùng TransactionRowView; dùng ở Home và Chi tiết tài khoản. */
public class TransactionAdapter extends ListAdapter<Transaction, TransactionAdapter.ViewHolder> {

    private static final DiffUtil.ItemCallback<Transaction> DIFF = new DiffUtil.ItemCallback<Transaction>() {
        @Override
        public boolean areItemsTheSame(@NonNull Transaction oldItem, @NonNull Transaction newItem) {
            return oldItem.getId().equals(newItem.getId());
        }

        @Override
        public boolean areContentsTheSame(@NonNull Transaction oldItem, @NonNull Transaction newItem) {
            return oldItem.getStatus().equals(newItem.getStatus()) && oldItem.getAmount() == newItem.getAmount()
                    && oldItem.getDescription().equals(newItem.getDescription());
        }
    };

    public TransactionAdapter() {
        super(DIFF);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder((TransactionRowView) LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_transaction, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    @StringRes
    static int statusLabel(@NonNull Transaction.Status status) {
        switch (status) {
            case PENDING:
                return R.string.transaction_status_pending;
            case FAILED:
                return R.string.transaction_status_failed;
            case REVERSED:
                return R.string.transaction_status_reversed;
            default:
                return R.string.transaction_status_success;
        }
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {

        private final TransactionRowView row;

        ViewHolder(@NonNull TransactionRowView row) {
            super(row);
            this.row = row;
        }

        void bind(@NonNull Transaction transaction) {
            Context context = row.getContext();
            boolean incoming = transaction.getDirection() == Transaction.Direction.IN;
            row.setDirection(incoming ? TransactionRowView.Direction.IN : TransactionRowView.Direction.OUT);
            row.setTitle(transaction.getDescription());
            row.setTime(DateUtils.formatDateTimeShort(transaction.getCreatedAt()));
            row.setAmount(Money.formatSigned(transaction.getAmount(), incoming));
            row.setStatus(context.getString(statusLabel(transaction.getStatus())));
        }
    }
}
