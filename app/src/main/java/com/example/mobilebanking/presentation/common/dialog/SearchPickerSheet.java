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
import com.example.mobilebanking.databinding.DialogSearchPickerBinding;
import com.example.mobilebanking.domain.service.address.VnAddressBook;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Bottom sheet chọn một mục trong danh sách dài có ô tìm kiếm không phân biệt dấu (Figma: Chọn Tỉnh/Thành phố, Chọn
 * Phường/Xã). Mục đang chọn có dấu tick. Chọn xong sheet tự đóng và trả về tên đã chọn.
 */
public final class SearchPickerSheet {

    private SearchPickerSheet() {
    }

    public static void show(@NonNull Context context, @StringRes int title, @StringRes int searchHint,
                            @NonNull List<String> items, @Nullable String selected, @NonNull Consumer<String> onPicked) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        DialogSearchPickerBinding binding = DialogSearchPickerBinding.inflate(LayoutInflater.from(context));
        dialog.setContentView(binding.getRoot());
        binding.tvPickerTitle.setText(title);
        binding.searchPicker.setHint(context.getString(searchHint));
        binding.btnPickerClose.setOnClickListener(v -> dialog.dismiss());

        Adapter adapter = new Adapter(selected, name -> {
            dialog.dismiss();
            onPicked.accept(name);
        });
        binding.rvPicker.setAdapter(adapter);
        adapter.submit(items);
        binding.searchPicker.setOnQueryChangedListener(query -> {
            List<String> filtered = VnAddressBook.filter(items, query);
            adapter.submit(filtered);
            binding.tvPickerEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        });
        // Danh sách dài: mở sheet gần kín màn để ô tìm kiếm và bàn phím không che mục
        dialog.setOnShowListener(d -> {
            View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                ViewGroup.LayoutParams params = sheet.getLayoutParams();
                params.height = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.9f);
                sheet.setLayoutParams(params);
                BottomSheetBehavior.from(sheet).setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        });
        dialog.show();
    }

    private static final class Adapter extends RecyclerView.Adapter<Adapter.Holder> {

        private final String selected;
        private final Consumer<String> onClick;
        private final List<String> shown = new ArrayList<>();

        Adapter(@Nullable String selected, @NonNull Consumer<String> onClick) {
            this.selected = selected;
            this.onClick = onClick;
        }

        void submit(@NonNull List<String> items) {
            shown.clear();
            shown.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_picker_row, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            String name = shown.get(position);
            boolean isSelected = name.equals(selected);
            holder.name.setText(name);
            holder.check.setVisibility(isSelected ? View.VISIBLE : View.GONE);
            holder.itemView.setBackgroundResource(isSelected ? R.drawable.bg_option_selected : R.drawable.bg_option_row);
            holder.itemView.setOnClickListener(v -> onClick.accept(name));
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }

        static final class Holder extends RecyclerView.ViewHolder {
            final TextView name;
            final ImageView check;

            Holder(@NonNull View itemView) {
                super(itemView);
                name = itemView.findViewById(R.id.tvPickerName);
                check = itemView.findViewById(R.id.ivPickerCheck);
            }
        }
    }
}
