package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.StatsReport;

import java.util.ArrayList;
import java.util.List;

/** Biểu đồ cột đôi thu (xanh) và chi (tím) theo tháng; nhãn tháng ở dưới, tháng hiện tại tô màu brand. */
public class MonthlyBarsView extends View {

    private final Paint incomePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint expensePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelActivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float barWidth = dp(11);
    private final float barGap = dp(4);
    private final float labelHeight = dp(24);
    private List<StatsReport.MonthPoint> points = new ArrayList<>();

    public MonthlyBarsView(@NonNull Context context) {
        this(context, null);
    }

    public MonthlyBarsView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        incomePaint.setColor(ContextCompat.getColor(context, R.color.mav_text_positive));
        expensePaint.setColor(ContextCompat.getColor(context, R.color.mav_icon_brand));
        float textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12, getResources().getDisplayMetrics());
        labelPaint.setColor(ContextCompat.getColor(context, R.color.mav_text_secondary));
        labelPaint.setTextSize(textSize);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelActivePaint.setColor(ContextCompat.getColor(context, R.color.mav_text_brand));
        labelActivePaint.setTextSize(textSize);
        labelActivePaint.setTextAlign(Paint.Align.CENTER);
        labelActivePaint.setFakeBoldText(true);
    }

    public void setData(@Nullable List<StatsReport.MonthPoint> data) {
        points = data == null ? new ArrayList<>() : new ArrayList<>(data);
        setContentDescription(getContext().getString(R.string.history_chart_cd));
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int n = points.size();
        if (n == 0) {
            return;
        }
        long max = 1;
        for (StatsReport.MonthPoint p : points) {
            max = Math.max(max, Math.max(p.getIncome(), p.getExpense()));
        }
        float colWidth = getWidth() / (float) n;
        float chartHeight = getHeight() - labelHeight;
        float radius = barWidth / 2f;
        for (int i = 0; i < n; i++) {
            StatsReport.MonthPoint p = points.get(i);
            float center = colWidth * i + colWidth / 2f;
            float left = center - barGap / 2f - barWidth;
            drawBar(canvas, left, chartHeight, p.getIncome() / (float) max, radius, incomePaint);
            drawBar(canvas, center + barGap / 2f, chartHeight, p.getExpense() / (float) max, radius, expensePaint);
            boolean last = i == n - 1;
            canvas.drawText("T" + p.getMonth().getMonthValue(), center, getHeight() - dp(4),
                    last ? labelActivePaint : labelPaint);
        }
    }

    private void drawBar(Canvas canvas, float left, float chartHeight, float ratio, float radius, Paint paint) {
        float h = Math.max(ratio * chartHeight, ratio > 0 ? barWidth : 0);
        if (h <= 0) {
            return;
        }
        rect.set(left, chartHeight - h, left + barWidth, chartHeight);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }
}
