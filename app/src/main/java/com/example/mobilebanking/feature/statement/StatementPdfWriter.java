package com.example.mobilebanking.feature.statement;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.TextUtils;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.domain.statement.Statement;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Instant;
import java.util.List;

/**
 * Ghi sao kê ra tệp PDF cục bộ bằng android.graphics.pdf.PdfDocument (không thư viện, không gửi dữ liệu đi đâu). Dùng
 * font Plus Jakarta Sans của app nên tiếng Việt có dấu hiển thị đúng. Có tên chủ tài khoản, số tài khoản, kỳ, số dư đầu
 * và cuối, bảng giao dịch (nhiều trang nếu dài) và dòng "Sao kê minh họa, không có giá trị pháp lý" ở chân mỗi trang.
 */
final class StatementPdfWriter {

    // Khổ A4 theo điểm (1/72 inch); cỡ chữ trong PDF tính theo điểm, không phải kích thước giao diện
    private static final int PAGE_WIDTH = 595;
    private static final int PAGE_HEIGHT = 842;
    private static final float MARGIN = 40f;
    private static final float ROW_HEIGHT = 18f;
    private static final float FOOTER_HEIGHT = 40f;
    private static final float COL_TIME = MARGIN;
    private static final float COL_DESC = MARGIN + 82f;
    private static final float COL_AMOUNT_RIGHT = PAGE_WIDTH - MARGIN - 110f;
    private static final float COL_BALANCE_RIGHT = PAGE_WIDTH - MARGIN;
    private static final float HEADER_BLOCK = 230f;

    private final Context context;
    private final Statement statement;
    private final String holderName;
    private final String accountName;
    private final Instant generatedAt;
    private final Paint title;
    private final Paint heading;
    private final Paint body;
    private final Paint bodyBold;
    private final Paint small;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    @ColorInt
    private final int ink;
    @ColorInt
    private final int muted;
    @ColorInt
    private final int positive;
    @ColorInt
    private final int negative;
    @ColorInt
    private final int brand;

    StatementPdfWriter(@NonNull Context context, @NonNull Statement statement, @NonNull String holderName,
                       @NonNull String accountName, @NonNull Instant generatedAt) {
        this.context = context;
        this.statement = statement;
        this.holderName = holderName;
        this.accountName = accountName;
        this.generatedAt = generatedAt;
        ink = ContextCompat.getColor(context, R.color.mav_text_primary);
        muted = ContextCompat.getColor(context, R.color.mav_text_secondary);
        positive = ContextCompat.getColor(context, R.color.mav_text_positive);
        negative = ContextCompat.getColor(context, R.color.mav_text_negative);
        brand = ContextCompat.getColor(context, R.color.mav_text_brand);
        title = paint(R.font.plus_jakarta_sans_bold, 18f, brand);
        heading = paint(R.font.plus_jakarta_sans_semibold, 12f, ink);
        body = paint(R.font.plus_jakarta_sans_regular, 10f, ink);
        bodyBold = paint(R.font.plus_jakarta_sans_semibold, 10f, ink);
        small = paint(R.font.plus_jakarta_sans_regular, 8.5f, muted);
        line.setColor(ContextCompat.getColor(context, R.color.mav_border_default));
        line.setStrokeWidth(0.8f);
    }

    private Paint paint(int fontRes, float size, @ColorInt int color) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Typeface font = ResourcesCompat.getFont(context, fontRes);
        paint.setTypeface(font == null ? Typeface.DEFAULT : font);
        paint.setTextSize(size);
        paint.setColor(color);
        return paint;
    }

    /** Ghi tệp và trả số trang. */
    int write(@NonNull File out) throws IOException {
        int rows = statement.getLines().size();
        int firstCapacity = capacity(PAGE_HEIGHT - HEADER_BLOCK - FOOTER_HEIGHT - 2 * MARGIN - ROW_HEIGHT);
        int laterCapacity = capacity(PAGE_HEIGHT - FOOTER_HEIGHT - 2 * MARGIN - ROW_HEIGHT);
        int pages = 1;
        if (rows > firstCapacity) {
            pages += (int) Math.ceil((rows - firstCapacity) / (double) laterCapacity);
        }
        PdfDocument document = new PdfDocument();
        try {
            int index = 0;
            for (int page = 1; page <= pages; page++) {
                PdfDocument.Page pdfPage = document.startPage(
                        new PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, page).create());
                Canvas canvas = pdfPage.getCanvas();
                float y = MARGIN;
                if (page == 1) {
                    y = drawHeader(canvas);
                }
                y = drawTableHeader(canvas, y);
                int capacity = page == 1 ? firstCapacity : laterCapacity;
                List<Statement.Line> lines = statement.getLines();
                if (lines.isEmpty() && page == 1) {
                    canvas.drawText(context.getString(R.string.pdf_empty), COL_TIME, y + ROW_HEIGHT, body);
                }
                for (int i = 0; i < capacity && index < rows; i++, index++) {
                    y = drawRow(canvas, y, lines.get(index));
                }
                drawFooter(canvas, page, pages);
                document.finishPage(pdfPage);
            }
            try (OutputStream stream = new FileOutputStream(out)) {
                document.writeTo(stream);
            }
        } finally {
            document.close();
        }
        return pages;
    }

    private static int capacity(float height) {
        return Math.max(1, (int) (height / ROW_HEIGHT));
    }

    private float drawHeader(Canvas canvas) {
        float y = MARGIN + 16f;
        canvas.drawText(context.getString(R.string.pdf_bank), MARGIN, y, title);
        y += 24f;
        canvas.drawText(context.getString(R.string.pdf_title), MARGIN, y, heading);
        y += 22f;
        y = infoLine(canvas, y, R.string.pdf_holder, holderName);
        y = infoLine(canvas, y, R.string.pdf_account,
                AccountNumberRule.format(statement.getAccountNumber()) + " · " + accountName);
        y = infoLine(canvas, y, R.string.pdf_period, context.getString(R.string.pdf_period_range,
                DateUtils.formatDate(statement.getFrom()), DateUtils.formatDate(statement.getTo())));
        y += 8f;
        // Khung tóm tắt hai cột
        float mid = PAGE_WIDTH / 2f;
        float top = y;
        summaryLine(canvas, MARGIN, y + 14f, R.string.pdf_opening, Money.format(statement.getOpeningBalance()), ink);
        summaryLine(canvas, mid, y + 14f, R.string.pdf_closing, Money.format(statement.getClosingBalance()), ink);
        summaryLine(canvas, MARGIN, y + 34f, R.string.pdf_income, Money.formatSigned(statement.getTotalIncome(), true),
                positive);
        summaryLine(canvas, mid, y + 34f, R.string.pdf_expense,
                Money.formatSigned(statement.getTotalExpense(), false), negative);
        canvas.drawLine(MARGIN, top + 46f, PAGE_WIDTH - MARGIN, top + 46f, line);
        return top + 62f;
    }

    private float infoLine(Canvas canvas, float y, int label, String value) {
        canvas.drawText(context.getString(label), MARGIN, y, small);
        canvas.drawText(ellipsize(value, bodyBold, PAGE_WIDTH - MARGIN - (MARGIN + 90f)), MARGIN + 90f, y, bodyBold);
        return y + 16f;
    }

    private void summaryLine(Canvas canvas, float x, float y, int label, String value, @ColorInt int color) {
        canvas.drawText(context.getString(label), x, y, small);
        Paint paint = new Paint(bodyBold);
        paint.setColor(color);
        canvas.drawText(value, x + 90f, y, paint);
    }

    private float drawTableHeader(Canvas canvas, float y) {
        float baseline = y + 12f;
        canvas.drawText(context.getString(R.string.pdf_col_time), COL_TIME, baseline, small);
        canvas.drawText(context.getString(R.string.pdf_col_desc), COL_DESC, baseline, small);
        drawRight(canvas, context.getString(R.string.pdf_col_amount), COL_AMOUNT_RIGHT, baseline, small);
        drawRight(canvas, context.getString(R.string.pdf_col_balance), COL_BALANCE_RIGHT, baseline, small);
        canvas.drawLine(MARGIN, baseline + 5f, PAGE_WIDTH - MARGIN, baseline + 5f, line);
        return baseline + 5f;
    }

    private float drawRow(Canvas canvas, float y, Statement.Line row) {
        float baseline = y + ROW_HEIGHT - 5f;
        canvas.drawText(DateUtils.formatDateTimeShort(row.getAt()), COL_TIME, baseline, body);
        canvas.drawText(ellipsize(row.getDescription(), body, COL_AMOUNT_RIGHT - COL_DESC - 70f), COL_DESC, baseline,
                body);
        Paint amount = new Paint(bodyBold);
        amount.setColor(row.isIncoming() ? positive : negative);
        drawRight(canvas, Money.formatSigned(row.getAmount(), row.isIncoming()), COL_AMOUNT_RIGHT, baseline, amount);
        drawRight(canvas, Money.format(row.getBalanceAfter()), COL_BALANCE_RIGHT, baseline, body);
        return y + ROW_HEIGHT;
    }

    private void drawFooter(Canvas canvas, int page, int pages) {
        float y = PAGE_HEIGHT - MARGIN;
        canvas.drawLine(MARGIN, y - 22f, PAGE_WIDTH - MARGIN, y - 22f, line);
        canvas.drawText(context.getString(R.string.pdf_disclaimer), MARGIN, y - 8f, small);
        drawRight(canvas, context.getString(R.string.pdf_page, page, pages), PAGE_WIDTH - MARGIN, y - 8f, small);
        canvas.drawText(context.getString(R.string.pdf_generated, DateUtils.formatDate(generatedAt) + " "
                + DateUtils.formatTime(generatedAt)), MARGIN, y + 4f, small);
    }

    private static void drawRight(Canvas canvas, String text, float right, float y, Paint paint) {
        canvas.drawText(text, right - paint.measureText(text), y, paint);
    }

    private static String ellipsize(String text, Paint paint, float width) {
        return TextUtils.ellipsize(text, new android.text.TextPaint(paint), width, TextUtils.TruncateAt.END)
                .toString();
    }
}
