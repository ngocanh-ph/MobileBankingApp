package com.example.mobilebanking.domain.face;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class LabReportTest {

    private static LabMeasurement m(double score, LabMeasurement.Label label, String note) {
        return new LabMeasurement(score, 30, 45, label, 0.60, "255", note);
    }

    @Test
    public void csv_hasHeaderOneRowPerPairAndEscapesNote() {
        String csv = LabReport.csv(Arrays.asList(
                m(0.8123, LabMeasurement.Label.SAME, "sáng, thẳng"),
                m(0.31, LabMeasurement.Label.DIFFERENT, "ảnh \"in\"")), "mfn-1");
        String[] lines = csv.split("\n");
        assertEquals(LabReport.CSV_HEADER, lines[0]);
        assertEquals("1,SAME,0.8123,30,45,0.60,MATCH,255,mfn-1,\"sáng, thẳng\"", lines[1]);
        assertEquals("2,DIFFERENT,0.3100,30,45,0.60,MISMATCH,255,mfn-1,\"ảnh \"\"in\"\"\"", lines[2]);
    }

    @Test
    public void csv_emptyIsHeaderOnly() {
        assertEquals(LabReport.CSV_HEADER + "\n", LabReport.csv(Collections.<LabMeasurement>emptyList(), "x"));
    }

    @Test
    public void summary_separatesLabelsAndCountsErrorsAtThreshold() {
        LabReport.Summary s = LabReport.summary(Arrays.asList(
                m(0.80, LabMeasurement.Label.SAME, ""),
                m(0.55, LabMeasurement.Label.SAME, ""),
                m(0.30, LabMeasurement.Label.DIFFERENT, ""),
                m(0.65, LabMeasurement.Label.DIFFERENT, "")));
        assertEquals(2, s.sameCount);
        assertEquals(2, s.differentCount);
        assertEquals(0.55, s.sameMin, 1e-9);
        assertEquals(0.675, s.sameMean, 1e-9);
        assertEquals(0.65, s.differentMax, 1e-9);
        assertEquals(0.475, s.differentMean, 1e-9);
        assertEquals(1, s.falseRejects);
        assertEquals(1, s.falseAccepts);
    }

    @Test
    public void summary_emptyIsZero() {
        LabReport.Summary s = LabReport.summary(Collections.<LabMeasurement>emptyList());
        assertEquals(0, s.sameCount);
        assertEquals(0.0, s.sameMean, 0);
    }
}
