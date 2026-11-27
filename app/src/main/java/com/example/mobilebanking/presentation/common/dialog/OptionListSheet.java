package com.example.mobilebanking.presentation.common.dialog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.DialogOptionListBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.List;
import java.util.function.IntConsumer;

/** Bottom sheet chọn một mục trong danh sách ngắn: mục đang chọn có nền tô và dấu tick; chọn xong sheet tự đóng. */
public final class OptionListSheet {

    private OptionListSheet() {
    }

    /**
     * @param subtitles dòng phụ dưới mỗi mục (cùng số lượng với {@code labels}), hoặc null nếu không cần
     * @param selected  vị trí đang chọn, âm nếu chưa chọn
     */
    public static void show(@NonNull Context context, @StringRes int title, @NonNull List<String> labels,
                            @Nullable List<String> subtitles, int selected, @NonNull IntConsumer onPicked) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        DialogOptionListBinding binding = DialogOptionListBinding.inflate(LayoutInflater.from(context));
        dialog.setContentView(binding.getRoot());
        binding.tvOptionTitle.setText(title);
        binding.btnOptionClose.setOnClickListener(v -> dialog.dismiss());
        binding.rvOptions.setAdapter(new Adapter(labels, subtitles, selected, index -> {
            dialog.dismiss();
            onPicked.accept(index);
        }));
        dialog.show();
    }

    private static final class Adapter extends RecyclerView.Adapter<Adapter.Holder> {

        private final List<String> labels;
        private final List<String> subtitles;
        private final int selected;
        private final IntConsumer onClick;

        Adapter(@NonNull List<String> labels, @Nullable List<String> subtitles, int selected,
                @NonNull IntConsumer onClick) {
            this.labels = labels;
            this.subtitles = subtitles;
            this.selected = selected;
            this.onClick = onClick;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_source_account_row, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            boolean isSelected = position == selected;
            holder.title.setText(labels.get(position));
            String sub = subtitles == null ? null : subtitles.get(position);
            holder.subtitle.setText(sub);
            holder.subtitle.setVisibility(sub == null || sub.isEmpty() ? View.GONE : View.VISIBLE);
            holder.check.setVisibility(isSelected ? View.VISIBLE : View.GONE);
            holder.itemView.setBackgroundResource(isSelected ? R.drawable.bg_option_selected : R.drawable.bg_option_row);
            holder.itemView.setOnClickListener(v -> onClick.accept(holder.getBindingAdapterPosition()));
        }

        @Override
        public int getItemCount() {
            return labels.size();
        }

        static final class Holder extends RecyclerView.ViewHolder {
            final TextView title;
            final TextView subtitle;
            final ImageView check;

            Holder(@NonNull View itemView) {
                super(itemView);
                title = itemView.findViewById(R.id.tvRowNumber);
                subtitle = itemView.findViewById(R.id.tvRowBalance);
                check = itemView.findViewById(R.id.ivRowCheck);
            }
        }
    }
}
