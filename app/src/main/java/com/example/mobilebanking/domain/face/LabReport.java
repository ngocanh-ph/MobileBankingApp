package com.example.mobilebanking.domain.face;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Locale;

/** Xuất CSV và tóm tắt số đo của eKYC Lab để chọn faceMatchThreshold. Thuần Java. */
public final class LabReport {

    public static final String CSV_HEADER = "index,label,cosine,detect_ms,embed_ms,threshold,verdict,norm,model,note";

    private LabReport() {
    }

    /** Tóm tắt theo nhãn: đủ để đọc ngưỡng (xem TEST_CHECKLIST mục J). */
    public static final class Summary {
        public final int sameCount;
        public final int differentCount;
        public final double sameMin;
        public final double sameMean;
        public final double differentMax;
        public final double differentMean;
        /** Cùng người nhưng bị từ chối ở ngưỡng đã đo. */
        public final int falseRejects;
        /** Khác người nhưng được chấp nhận ở ngưỡng đã đo. */
        public final int falseAccepts;

        Summary(int sameCount, int differentCount, double sameMin, double sameMean, double differentMax,
                double differentMean, int falseRejects, int falseAccepts) {
            this.sameCount = sameCount;
            this.differentCount = differentCount;
            this.sameMin = sameMin;
            this.sameMean = sameMean;
            this.differentMax = differentMax;
            this.differentMean = differentMean;
            this.falseRejects = falseRejects;
            this.falseAccepts = falseAccepts;
        }
    }

    @NonNull
    public static String csv(@NonNull List<LabMeasurement> rows, @NonNull String modelVersion) {
        StringBuilder sb = new StringBuilder(CSV_HEADER).append('\n');
        for (int i = 0; i < rows.size(); i++) {
            LabMeasurement m = rows.get(i);
            sb.append(String.format(Locale.US, "%d,%s,%.4f,%d,%d,%.2f,%s,%s,", i + 1, m.label.name(), m.score,
                    m.detectMs, m.embedMs, m.threshold, m.isMatch() ? "MATCH" : "MISMATCH", m.normalization));
            sb.append(escape(modelVersion)).append(',').append(escape(m.note)).append('\n');
        }
        return sb.toString();
    }

    @NonNull
    public static Summary summary(@NonNull List<LabMeasurement> rows) {
        int same = 0;
        int diff = 0;
        double sameMin = 0;
        double sameSum = 0;
        double diffMax = 0;
        double diffSum = 0;
        int falseRejects = 0;
        int falseAccepts = 0;
        for (LabMeasurement m : rows) {
            if (m.label == LabMeasurement.Label.SAME) {
                sameMin = same == 0 ? m.score : Math.min(sameMin, m.score);
                sameSum += m.score;
                same++;
                if (!m.isMatch()) {
                    falseRejects++;
                }
            } else {
                diffMax = diff == 0 ? m.score : Math.max(diffMax, m.score);
                diffSum += m.score;
                diff++;
                if (m.isMatch()) {
                    falseAccepts++;
                }
            }
        }
        return new Summary(same, diff, sameMin, same == 0 ? 0 : sameSum / same, diffMax,
                diff == 0 ? 0 : diffSum / diff, falseRejects, falseAccepts);
    }

    private static String escape(String value) {
        if (value.indexOf(',') < 0 && value.indexOf('"') < 0 && value.indexOf('\n') < 0) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"").replace('\n', ' ') + '"';
    }
}
