package com.example.mobilebanking.feature.loan;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.databinding.ItemLoanInstallmentBinding;
import com.example.mobilebanking.domain.model.Installment;
import com.example.mobilebanking.domain.model.InstallmentStatus;

import java.util.ArrayList;
import java.util.List;

/** Lịch trả nợ (Figma: Chi tiết khoản vay): mỗi kỳ một dòng, trạng thái Sắp tới, Chưa đến, Đã trả hoặc Quá hạn. */
class LoanInstallmentAdapter extends RecyclerView.Adapter<LoanInstallmentAdapter.Holder> {

    private final List<Installment> items = new ArrayList<>();
    private int nextNo = -1;

    void submit(@NonNull List<Installment> list, int nextInstallmentNo) {
        items.clear();
        items.addAll(list);
        nextNo = nextInstallmentNo;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemLoanInstallmentBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Installment item = items.get(position);
        Context context = holder.binding.getRoot().getContext();
        holder.binding.tvTitle.setText(context.getString(R.string.loan_installment_title, item.getNo(),
                DateUtils.formatDate(item.getDueDate())));
        holder.binding.tvAmount.setText(Money.format(item.getTotal()));
        @StringRes int label;
        @DrawableRes int background;
        int textColor;
        switch (item.getStatus()) {
            case PAID:
                label = R.string.loan_status_paid;
                background = R.drawable.bg_pill_success;
                textColor = R.color.mav_state_success;
                break;
            case OVERDUE:
                label = R.string.loan_status_overdue;
                background = R.drawable.bg_pill_danger;
                textColor = R.color.mav_state_danger;
                break;
            default:
                boolean next = item.getNo() == nextNo && item.getStatus() == InstallmentStatus.PENDING;
                label = next ? R.string.loan_status_next : R.string.loan_status_future;
                background = next ? R.drawable.bg_pill_warning : R.drawable.bg_pill_muted;
                textColor = next ? R.color.mav_state_warning : R.color.mav_text_secondary;
                break;
        }
        holder.binding.tvStatus.setText(label);
        holder.binding.tvStatus.setBackgroundResource(background);
        holder.binding.tvStatus.setTextColor(ContextCompat.getColor(context, textColor));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemLoanInstallmentBinding binding;

        Holder(@NonNull ItemLoanInstallmentBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
