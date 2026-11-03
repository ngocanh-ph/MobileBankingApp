package com.example.mobilebanking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.mobilebanking.data.identity.TfliteFaceEmbedder;
import com.example.mobilebanking.domain.rules.identity.FaceMath;
import com.example.mobilebanking.domain.rules.identity.ImageNormalization;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Nạp model thật từ assets (cần Android vì TFLite có thư viện native) và kiểm vector đầu ra. */
@RunWith(AndroidJUnit4.class)
public class TfliteFaceEmbedderInstrumentedTest {

    private TfliteFaceEmbedder embedder;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        embedder = new TfliteFaceEmbedder(context);
    }

    @After
    public void tearDown() {
        embedder.close();
    }

    /** Ảnh giả xác định: dải màu thay đổi theo toạ độ để các điểm ảnh khác nhau. */
    private Bitmap syntheticFace(int size, int seed) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                bitmap.setPixel(x, y, Color.rgb((x * 2 + seed) & 0xFF, (y * 2 + seed * 3) & 0xFF,
                        (x + y + seed * 7) & 0xFF));
            }
        }
        return bitmap;
    }

    @Test
    public void modelLoads_withQualcommLayout() {
        assertTrue(embedder.isAvailable());
        assertEquals(112, embedder.inputSize());
        assertEquals(128, embedder.dimension());
        assertEquals("tflite-112-128-nchw-x2", embedder.modelVersion());
        assertEquals(ImageNormalization.SCALE_255, embedder.getNormalization());
    }

    @Test
    public void embedding_isFiniteUnitLengthAndRightDimension() {
        for (ImageNormalization n : ImageNormalization.values()) {
            embedder.setNormalization(n);
            float[] v = embedder.embed(syntheticFace(112, 1));
            assertEquals(128, v.length);
            double norm = 0;
            for (float f : v) {
                assertTrue("NaN hoặc vô hạn với " + n, Float.isFinite(f));
                norm += f * f;
            }
            assertEquals(1.0, Math.sqrt(norm), 1e-4);
        }
    }

    @Test
    public void sameImageWithItself_hasCosineNearOne() {
        float[] a = embedder.embed(syntheticFace(112, 5));
        float[] b = embedder.embed(syntheticFace(112, 5));
        assertEquals(1.0, FaceMath.cosine(a, b), 1e-4);
    }

    // Vector tham chiếu của syntheticFace(112, 5): chạy cùng model bằng TensorFlow Lite trên Python, ảnh đưa vào
    // NCHW, thứ tự R,G,B, pixel / 255, ra hàng đầu rồi chuẩn hóa L2. Nếu nhầm BGR thì cosine chỉ khoảng 0,90.
    private static final float[] GOLDEN_SEED_5 = {-0.031953f,-0.040435f,-0.036867f,0.035554f,-0.049915f,0.104467f,-0.029557f,-0.026186f,0.028762f,0.052878f,-0.071092f,0.047055f,0.032189f,0.119435f,-0.027609f,0.078488f,-0.093264f,0.126877f,0.077691f,-0.078610f,-0.038532f,0.185749f,-0.040903f,0.130280f,-0.146592f,-0.050341f,0.014262f,-0.115121f,0.051498f,-0.062612f,-0.075978f,-0.142062f,0.026448f,0.038961f,-0.039680f,-0.006362f,0.064158f,-0.006179f,0.066845f,0.122888f,-0.084585f,0.066363f,0.009121f,0.005840f,0.131002f,0.022550f,0.000617f,-0.016726f,0.039613f,-0.035409f,-0.104118f,-0.043106f,0.036652f,-0.130253f,-0.056303f,-0.041470f,0.152866f,-0.171134f,0.051971f,-0.134002f,-0.076875f,-0.097366f,0.021332f,0.062254f,0.094810f,-0.065243f,-0.005465f,-0.093957f,-0.060245f,0.116747f,0.005600f,0.037304f,-0.149071f,-0.028382f,-0.084525f,0.088537f,0.042536f,-0.124747f,-0.119473f,0.093258f,-0.086856f,-0.147832f,-0.043100f,-0.018540f,-0.201387f,-0.030133f,-0.082689f,0.022671f,0.054546f,0.162175f,-0.057013f,-0.134830f,0.016449f,0.031019f,-0.005903f,0.059671f,0.049631f,0.047013f,-0.073644f,0.033097f,-0.032450f,-0.026468f,0.148069f,0.059929f,0.007639f,0.099313f,0.011716f,0.033049f,0.152524f,0.078725f,0.222202f,0.047136f,0.008107f,0.068559f,-0.084915f,0.083101f,0.196227f,0.141219f,-0.002637f,-0.130767f,-0.098229f,-0.124226f,-0.111525f,-0.000482f,0.090092f,-0.052870f,-0.025403f,0.258425f};

    @Test
    public void embedding_matchesPythonReference_soChannelOrderAndLayoutAreRight() {
        float[] v = embedder.embed(syntheticFace(112, 5));
        assertEquals(1.0, FaceMath.cosine(v, GOLDEN_SEED_5), 1e-3);
    }

    @Test
    public void inferenceTime_isLoggedAndReasonable() {
        Bitmap face = syntheticFace(112, 2);
        embedder.embed(face); // khởi động
        int runs = 20;
        long start = android.os.SystemClock.elapsedRealtimeNanos();
        for (int i = 0; i < runs; i++) {
            embedder.embed(face);
        }
        long avgMs = (android.os.SystemClock.elapsedRealtimeNanos() - start) / runs / 1_000_000L;
        android.util.Log.i("MAV_FACE_TIMING", "embed trung binh " + avgMs + " ms (" + runs + " lan, "
                + embedder.modelVersion() + ")");
        assertTrue("Suy luận quá chậm: " + avgMs + " ms", avgMs < 2000);
    }

    @Test
    public void differentImages_scoreBelowSameImage() {
        float[] a = embedder.embed(syntheticFace(112, 5));
        float[] b = embedder.embed(syntheticFace(112, 140));
        assertTrue(FaceMath.cosine(a, b) < 0.9999);
    }

    @Test
    public void twoOutputRows_agreeBecauseSameImageFedToBothInputs() {
        embedder.embed(syntheticFace(112, 9));
        assertTrue("hàng đầu ra lệch: " + embedder.lastRowAgreement(),
                embedder.lastRowAgreement() >= TfliteFaceEmbedder.MIN_ROW_AGREEMENT);
    }

    @Test
    public void imageOfOtherSize_isScaledNotCrashing() {
        float[] v = embedder.embed(syntheticFace(160, 3));
        assertEquals(128, v.length);
    }

    @Test
    public void garbageModel_isNotAvailableAndDoesNotCrash() {
        TfliteFaceEmbedder bad = new TfliteFaceEmbedder(new byte[]{1, 2, 3, 4, 5, 6, 7, 8});
        assertFalse(bad.isAvailable());
        assertEquals(0, bad.dimension());
        TfliteFaceEmbedder none = new TfliteFaceEmbedder((byte[]) null);
        assertFalse(none.isAvailable());
        try {
            none.embed(syntheticFace(112, 1));
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("embed khi chưa sẵn sàng phải ném IllegalStateException");
    }
}
