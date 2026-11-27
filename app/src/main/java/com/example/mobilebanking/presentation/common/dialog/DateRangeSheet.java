package com.example.mobilebanking.presentation.common.dialog;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.DialogDateRangeBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/**
 * Bottom sheet chọn khoảng ngày nhận và trả phòng (tiếng Việt, tuần bắt đầu từ thứ hai): hai ô tóm tắt, các tháng cuộn
 * dọc, ngày đầu cuối là hình tròn và dải nhạt nối giữa. Chạm ngày thứ nhất rồi ngày thứ hai; chạm lại khi đã đủ hai ngày
 * thì chọn lại từ đầu. Ngày đã qua bị làm mờ, không chọn được.
 */
public final class DateRangeSheet {

    public interface OnPicked {
        void onPicked(@NonNull LocalDate checkIn, @NonNull LocalDate checkOut);
    }

    /** Số tháng hiển thị kể từ tháng hiện tại. */
    private static final int MONTHS = 12;

    private final Context context;
    private final LocalDate today;
    private final DialogDateRangeBinding binding;
    private final MonthAdapter adapter = new MonthAdapter();
    @Nullable
    private LocalDate start;
    @Nullable
    private LocalDate end;

    private DateRangeSheet(@NonNull Context context, @NonNull LocalDate today, @Nullable LocalDate start,
                           @Nullable LocalDate end) {
        this.context = context;
        this.today = today;
        this.binding = DialogDateRangeBinding.inflate(LayoutInflater.from(context));
        this.start = start;
        this.end = end;
    }

    public static void show(@NonNull Context context, @NonNull LocalDate today, @NonNull LocalDate checkIn,
                            @NonNull LocalDate checkOut, @NonNull OnPicked onPicked) {
        DateRangeSheet sheet = new DateRangeSheet(context, today, checkIn, checkOut);
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        dialog.setContentView(sheet.binding.getRoot());
        sheet.binding.btnDateRangeClose.setOnClickListener(v -> dialog.dismiss());
        sheet.binding.btnDateRangeApply.setOnClickListener(v -> {
            if (sheet.start != null && sheet.end != null) {
                dialog.dismiss();
                onPicked.onPicked(sheet.start, sheet.end);
            }
        });
        sheet.setupWeekdays();
        sheet.binding.rvMonths.setAdapter(sheet.adapter);
        sheet.renderSummary();
        dialog.show();
    }

    private void setupWeekdays() {
        String[] names = context.getResources().getStringArray(R.array.weekday_short);
        for (String name : names) {
            TextView label = new TextView(context);
            TextViewCompat.setTextAppearance(label, R.style.MAV_TextAppearance_CaptionDefault);
            label.setText(name);
            label.setGravity(Gravity.CENTER);
            label.setTextColor(ContextCompat.getColor(context, R.color.mav_text_secondary));
            binding.rowWeekdays.addView(label, new android.widget.LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    private void onDayClicked(@NonNull LocalDate day) {
        if (start == null || end != null) {
            start = day;
            end = null;
        } else if (day.isAfter(start)) {
            end = day;
        } else {
            start = day;
        }
        renderSummary();
        adapter.notifyDataSetChanged();
    }

    private void renderSummary() {
        binding.tvCheckIn.setText(start == null ? context.getString(R.string.date_range_empty) : label(start));
        binding.tvCheckOut.setText(end == null ? context.getString(R.string.date_range_empty) : label(end));
        binding.boxCheckIn.setBackgroundResource(start != null && end == null ? R.drawable.bg_option_selected
                : R.drawable.bg_option_row);
        binding.boxCheckOut.setBackgroundResource(start != null && end == null ? R.drawable.bg_option_row
                : end != null ? R.drawable.bg_option_selected : R.drawable.bg_option_row);
        if (start != null && end != null) {
            long nights = ChronoUnit.DAYS.between(start, end);
            binding.tvDateRangeHint.setText(context.getString(R.string.date_range_nights, (int) nights));
        } else {
            binding.tvDateRangeHint.setText(R.string.date_range_hint);
        }
        boolean ready = start != null && end != null;
        binding.btnDateRangeApply.setEnabled(ready);
        binding.btnDateRangeApply.setAlpha(ready ? 1f : 0.5f);
    }

    /** "T6 27/11". */
    @NonNull
    private String label(@NonNull LocalDate date) {
        String[] names = context.getResources().getStringArray(R.array.weekday_short);
        return context.getString(R.string.date_short_with_weekday, names[date.getDayOfWeek().getValue() - 1],
                String.format(java.util.Locale.ROOT, "%02d/%02d", date.getDayOfMonth(), date.getMonthValue()));
    }

    private final class MonthAdapter extends RecyclerView.Adapter<MonthAdapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_calendar_month, parent,
                    false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            YearMonth month = YearMonth.from(today).plusMonths(position);
            holder.title.setText(context.getString(R.string.date_range_month, month.getMonthValue(), month.getYear()));
            holder.grid.removeAllViews();
            int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
            int dayHeight = context.getResources().getDimensionPixelSize(R.dimen.mav_size_calendar_day);
            for (int i = 0; i < offset; i++) {
                holder.grid.addView(new View(context), cellParams(dayHeight));
            }
            for (int d = 1; d <= month.lengthOfMonth(); d++) {
                holder.grid.addView(dayCell(month.atDay(d)), cellParams(dayHeight));
            }
        }

        @NonNull
        private TextView dayCell(@NonNull LocalDate date) {
            boolean past = date.isBefore(today);
            boolean isStart = date.equals(start);
            boolean isEnd = date.equals(end);
            boolean ranged = start != null && end != null;
            boolean inRange = ranged && date.isAfter(start) && date.isBefore(end);
            TextView cell = new TextView(context);
            TextViewCompat.setTextAppearance(cell, R.style.MAV_TextAppearance_BodyRegular);
            cell.setText(String.valueOf(date.getDayOfMonth()));
            cell.setGravity(Gravity.CENTER);
            int textColor = R.color.mav_text_primary;
            if (isStart || isEnd) {
                textColor = R.color.mav_text_on_brand;
                if (ranged && !start.equals(end)) {
                    cell.setBackgroundResource(isStart ? R.drawable.bg_day_range_start : R.drawable.bg_day_range_end);
                } else {
                    cell.setBackgroundResource(R.drawable.bg_day_selected);
                }
            } else if (inRange) {
                cell.setBackgroundResource(R.drawable.bg_day_range);
                textColor = R.color.mav_text_brand;
            } else if (past) {
                textColor = R.color.mav_text_secondary;
                cell.setAlpha(0.45f);
            }
            cell.setTextColor(ContextCompat.getColor(context, textColor));
            if (!past) {
                cell.setOnClickListener(v -> onDayClicked(date));
            }
            return cell;
        }

        @NonNull
        private GridLayout.LayoutParams cellParams(int height) {
            GridLayout.LayoutParams params = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, 1f),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f));
            params.width = 0;
            params.height = height;
            return params;
        }

        @Override
        public int getItemCount() {
            return MONTHS;
        }

        final class Holder extends RecyclerView.ViewHolder {
            final TextView title;
            final GridLayout grid;

            Holder(@NonNull View itemView) {
                super(itemView);
                title = itemView.findViewById(R.id.tvCalendarMonth);
                grid = itemView.findViewById(R.id.gridCalendarDays);
            }
        }
    }
}
