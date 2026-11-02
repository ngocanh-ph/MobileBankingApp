package com.example.mobilebanking.presentation.banking.history;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.presentation.common.component.TransactionRowView;

import java.time.LocalDate;
import java.util.function.Consumer;

/** Danh sách lịch sử nhóm theo ngày: tiêu đề ngày (Hôm nay, Hôm qua, dd/MM/yyyy) và các dòng giao dịch bấm được. */
class HistoryAdapter extends ListAdapter<HistoryItem, RecyclerView.ViewHolder> {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ROW = 1;

    private final Consumer<Transaction> onClick;
    private LocalDate today = LocalDate.now(DateUtils.VIETNAM);

    HistoryAdapter(@NonNull Consumer<Transaction> onClick) {
        super(new DiffUtil.ItemCallback<HistoryItem>() {
            @Override
            public boolean areItemsTheSame(@NonNull HistoryItem a, @NonNull HistoryItem b) {
                if (a.isHeader() != b.isHeader()) {
                    return false;
                }
                return a.isHeader() ? a.date.equals(b.date) : a.transaction.getId().equals(b.transaction.getId());
            }

            @Override
            public boolean areContentsTheSame(@NonNull HistoryItem a, @NonNull HistoryItem b) {
                return a.isHeader() || a.transaction.getStatus().equals(b.transaction.getStatus());
            }
        });
        this.onClick = onClick;
    }

    void setToday(@NonNull LocalDate value) {
        today = value;
    }

    @Override
    public int getItemViewType(int position) {
        return getItem(position).isHeader() ? TYPE_HEADER : TYPE_ROW;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new RecyclerView.ViewHolder(inflater.inflate(R.layout.item_history_header, parent, false)) {
            };
        }
        return new RecyclerView.ViewHolder(inflater.inflate(R.layout.item_transaction, parent, false)) {
        };
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        HistoryItem item = getItem(position);
        Context context = holder.itemView.getContext();
        if (item.isHeader()) {
            ((TextView) holder.itemView).setText(dayLabel(context, item.date));
            return;
        }
        Transaction transaction = item.transaction;
        TransactionRowView row = (TransactionRowView) holder.itemView;
        boolean incoming = transaction.getDirection() == Transaction.Direction.IN;
        row.setDirection(incoming ? TransactionRowView.Direction.IN : TransactionRowView.Direction.OUT);
        row.setTitle(transaction.getDescription());
        row.setTime(DateUtils.formatDateTimeShort(transaction.getCreatedAt()));
        row.setAmount(Money.formatSigned(transaction.getAmount() + (incoming ? 0 : transaction.getFee()), incoming));
        row.setStatus(context.getString(statusLabel(transaction.getStatus())));
        row.setOnClickListener(v -> onClick.accept(transaction));
    }

    private String dayLabel(Context context, LocalDate date) {
        if (date.equals(today)) {
            return context.getString(R.string.history_day_today);
        }
        if (date.equals(today.minusDays(1))) {
            return context.getString(R.string.history_day_yesterday);
        }
        return DateUtils.formatDate(date);
    }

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
}
