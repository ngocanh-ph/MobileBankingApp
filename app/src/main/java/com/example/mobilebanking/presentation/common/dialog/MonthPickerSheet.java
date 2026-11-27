package com.example.mobilebanking.presentation.common.dialog;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.DialogMonthPickerBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.time.YearMonth;
import java.util.function.Consumer;

/** Bottom sheet "Chọn thời gian hiển thị": chọn năm rồi tháng, tháng chưa tới bị làm mờ; bấm Áp dụng mới đổi. */
public final class MonthPickerSheet {

    /** Số năm lùi lại tối đa so với năm hiện tại. */
    private static final int YEARS_BACK = 5;

    private final Context context;
    private final YearMonth current;
    private final DialogMonthPickerBinding binding;
    private int year;
    private int month;

    private MonthPickerSheet(@NonNull Context context, @NonNull YearMonth selected, @NonNull YearMonth current) {
        this.context = context;
        this.current = current;
        this.binding = DialogMonthPickerBinding.inflate(LayoutInflater.from(context));
        this.year = selected.getYear();
        this.month = selected.getMonthValue();
    }

    public static void show(@NonNull Context context, @NonNull YearMonth selected, @NonNull YearMonth current,
                            @NonNull Consumer<YearMonth> onPicked) {
        MonthPickerSheet sheet = new MonthPickerSheet(context, selected, current);
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        dialog.setContentView(sheet.binding.getRoot());
        sheet.binding.btnMonthPickerClose.setOnClickListener(v -> dialog.dismiss());
        sheet.binding.btnYearPrev.setOnClickListener(v -> sheet.changeYear(-1));
        sheet.binding.btnYearNext.setOnClickListener(v -> sheet.changeYear(1));
        sheet.binding.btnMonthApply.setOnClickListener(v -> {
            dialog.dismiss();
            onPicked.accept(YearMonth.of(sheet.year, sheet.month));
        });
        sheet.render();
        dialog.show();
    }

    private void changeYear(int delta) {
        int target = year + delta;
        if (target < current.getYear() - YEARS_BACK || target > current.getYear()) {
            return;
        }
        year = target;
        // Sang năm hiện tại mà tháng đang chọn chưa tới thì kẹp về tháng hiện tại
        if (YearMonth.of(year, month).isAfter(current)) {
            month = current.getMonthValue();
        }
        render();
    }

    private void render() {
        binding.tvPickerYear.setText(context.getString(R.string.month_picker_year, year));
        binding.btnYearPrev.setAlpha(year > current.getYear() - YEARS_BACK ? 1f : 0.3f);
        binding.btnYearNext.setAlpha(year < current.getYear() ? 1f : 0.3f);
        GridLayout grid = binding.gridMonths;
        grid.removeAllViews();
        int cellHeight = context.getResources().getDimensionPixelSize(R.dimen.mav_size_icon_tile);
        for (int m = 1; m <= 12; m++) {
            boolean future = YearMonth.of(year, m).isAfter(current);
            boolean selected = m == month;
            TextView cell = new TextView(context);
            TextViewCompat.setTextAppearance(cell, R.style.MAV_TextAppearance_BodyRegular);
            cell.setText(context.getString(R.string.month_picker_month, m));
            cell.setGravity(Gravity.CENTER);
            if (selected) {
                cell.setBackgroundResource(R.drawable.bg_month_cell_selected);
            }
            cell.setTextColor(ContextCompat.getColor(context, selected ? R.color.mav_text_on_brand
                    : future ? R.color.mav_text_secondary : R.color.mav_text_primary));
            cell.setEnabled(!future);
            if (!future) {
                final int picked = m;
                cell.setOnClickListener(v -> {
                    month = picked;
                    render();
                });
            }
            GridLayout.LayoutParams params = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, 1f),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f));
            params.width = 0;
            params.height = cellHeight;
            grid.addView(cell, params);
        }
    }
}
