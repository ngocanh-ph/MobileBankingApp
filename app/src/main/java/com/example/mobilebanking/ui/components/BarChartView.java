package com.example.mobilebanking.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.example.mobilebanking.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Biểu đồ cột đôi thu/chi theo tháng vẽ bằng Canvas, không dùng thư viện (Figma: Thu chi 6 tháng gần nhất). Mỗi nhóm
 * có cột thu (màu thương hiệu) và cột chi (màu hồng), chiều cao theo tỉ lệ với giá trị lớn nhất của cả biểu đồ; nhãn
 * tháng ở dưới.
 */
public class BarChartView extends View {

    private final Paint incomePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint expensePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final List<Long> incomes = new ArrayList<>();
    private final List<Long> expenses = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private final float barWidth;
    private final float barGap;
    private final float barRadius;
    private final int chartHeight;
    private final int labelHeight;
    private final float minBar;

    public BarChartView(@NonNull Context context) {
        this(context, null);
    }

    public BarChartView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public BarChartView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        barWidth = getResources().getDimension(R.dimen.mav_size_chart_bar_width);
        barGap = getResources().getDimension(R.dimen.mav_size_chart_bar_gap);
        barRadius = getResources().getDimension(R.dimen.mav_radius_bar);
        chartHeight = getResources().getDimensionPixelSize(R.dimen.mav_size_chart_height);
        labelHeight = getResources().getDimensionPixelSize(R.dimen.mav_size_chart_label_height);
        minBar = getResources().getDimension(R.dimen.mav_size_chart_bar_min);
        incomePaint.setColor(ContextCompat.getColor(context, R.color.mav_chart_income));
        expensePaint.setColor(ContextCompat.getColor(context, R.color.mav_chart_expense));
        labelPaint.setColor(ContextCompat.getColor(context, R.color.mav_text_secondary));
        labelPaint.setTextSize(getResources().getDimension(R.dimen.text_size_10));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        Typeface font = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans_medium);
        if (font != null) {
            labelPaint.setTypeface(font);
        }
    }

    /** Đặt dữ liệu; ba danh sách cùng độ dài. */
    public void setData(@NonNull List<Long> newIncomes, @NonNull List<Long> newExpenses,
                        @NonNull List<String> newLabels) {
        incomes.clear();
        expenses.clear();
        labels.clear();
        int count = Math.min(newIncomes.size(), Math.min(newExpenses.size(), newLabels.size()));
        for (int i = 0; i < count; i++) {
            incomes.add(newIncomes.get(i));
            expenses.add(newExpenses.get(i));
            labels.add(newLabels.get(i));
        }
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        int count = incomes.size();
        if (count == 0) {
            return;
        }
        long max = 1;
        for (int i = 0; i < count; i++) {
            max = Math.max(max, Math.max(incomes.get(i), expenses.get(i)));
        }
        float left = getPaddingLeft();
        float width = getWidth() - left - getPaddingRight();
        float groupWidth = barWidth * 2 + barGap;
        float slot = width / count;
        float baseline = getPaddingTop() + chartHeight;
        for (int i = 0; i < count; i++) {
            float groupLeft = left + slot * i + (slot - groupWidth) / 2f;
            drawBar(canvas, groupLeft, baseline, incomes.get(i), max, incomePaint);
            drawBar(canvas, groupLeft + barWidth + barGap, baseline, expenses.get(i), max, expensePaint);
            canvas.drawText(labels.get(i), left + slot * i + slot / 2f,
                    baseline + labelHeight - labelPaint.descent(), labelPaint);
        }
    }

    private void drawBar(Canvas canvas, float x, float baseline, long value, long max, Paint paint) {
        if (value <= 0) {
            return;
        }
        float height = Math.max(minBar, chartHeight * ((float) value / max));
        rect.set(x, baseline - height, x + barWidth, baseline);
        canvas.drawRoundRect(rect, barRadius, barRadius, paint);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int height = getPaddingTop() + chartHeight + labelHeight + getPaddingBottom();
        int width = View.MeasureSpec.getMode(widthSpec) == View.MeasureSpec.UNSPECIFIED
                ? getSuggestedMinimumWidth() : View.MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(width, resolveSize(height, heightSpec));
    }
}
