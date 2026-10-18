package com.example.mobilebanking.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.mobilebanking.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Biểu đồ tròn (donut) vẽ bằng Canvas, không dùng thư viện (Figma: Thống kê chi tiêu). Mỗi lát cắt có màu và giá trị;
 * không có dữ liệu thì vẽ vòng rỗng màu viền. Số liệu ở giữa đặt bằng TextView chồng lên trong layout.
 */
public class DonutChartView extends View {

    private static final float START_ANGLE = -90f;
    private static final float GAP_DEGREES = 2f;

    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final List<Long> values = new ArrayList<>();
    private final List<Integer> colors = new ArrayList<>();
    private final float strokeWidth;
    @ColorInt
    private final int emptyColor;

    public DonutChartView(@NonNull Context context) {
        this(context, null);
    }

    public DonutChartView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public DonutChartView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        strokeWidth = getResources().getDimension(R.dimen.mav_stroke_donut);
        emptyColor = ContextCompat.getColor(context, R.color.mav_border_default);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(strokeWidth);
        arcPaint.setStrokeCap(Paint.Cap.BUTT);
    }

    /** Đặt dữ liệu: {@code values} và {@code colors} cùng độ dài; giá trị không dương bị bỏ qua. */
    public void setSegments(@NonNull List<Long> newValues, @NonNull List<Integer> newColors) {
        values.clear();
        colors.clear();
        for (int i = 0; i < newValues.size() && i < newColors.size(); i++) {
            if (newValues.get(i) > 0) {
                values.add(newValues.get(i));
                colors.add(newColors.get(i));
            }
        }
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float half = strokeWidth / 2f;
        float size = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(),
                getHeight() - getPaddingTop() - getPaddingBottom());
        float left = getPaddingLeft() + (getWidth() - getPaddingLeft() - getPaddingRight() - size) / 2f;
        float top = getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom() - size) / 2f;
        bounds.set(left + half, top + half, left + size - half, top + size - half);

        long total = 0;
        for (long value : values) {
            total += value;
        }
        if (total <= 0) {
            arcPaint.setColor(emptyColor);
            canvas.drawArc(bounds, 0f, 360f, false, arcPaint);
            return;
        }
        float angle = START_ANGLE;
        boolean single = values.size() == 1;
        for (int i = 0; i < values.size(); i++) {
            float sweep = 360f * values.get(i) / total;
            arcPaint.setColor(colors.get(i));
            float gap = single ? 0f : GAP_DEGREES;
            canvas.drawArc(bounds, angle + gap / 2f, Math.max(0.1f, sweep - gap), false, arcPaint);
            angle += sweep;
        }
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int desired = getResources().getDimensionPixelSize(R.dimen.mav_size_donut);
        int width = resolve(desired, widthSpec);
        int height = resolve(desired, heightSpec);
        setMeasuredDimension(width, height);
    }

    private static int resolve(int desired, int spec) {
        int mode = View.MeasureSpec.getMode(spec);
        int size = View.MeasureSpec.getSize(spec);
        if (mode == View.MeasureSpec.EXACTLY) {
            return size;
        }
        return mode == View.MeasureSpec.AT_MOST ? Math.min(desired, size) : desired;
    }
}
