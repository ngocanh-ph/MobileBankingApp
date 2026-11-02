package com.example.mobilebanking.data.identity;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.Log;

import androidx.annotation.NonNull;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.domain.repository.identity.FaceEmbedder;
import com.example.mobilebanking.domain.rules.identity.FaceMath;
import com.example.mobilebanking.domain.rules.identity.ImageNormalization;
import com.example.mobilebanking.domain.model.identity.ModelLayout;
import com.example.mobilebanking.domain.rules.identity.TensorPacker;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * TensorFlow Lite chạy model nhận diện mặt (họ MobileFaceNet) từ {@value #ASSET_PATH} trong assets. Dạng model suy ra
 * từ shape tensor lúc nạp (xem {@link ModelLayout}): một đầu vào NHWC {@code [1,N,N,3]}, hoặc một/hai đầu vào NCHW
 * {@code [1,3,N,N]} như model Qualcomm. Với model hai đầu vào, ảnh thật được đưa vào CẢ HAI tensor và lấy hàng đầu của
 * đầu ra; hai hàng phải gần giống nhau, lệch nhiều nghĩa là tiền xử lý hoặc layout sai (cảnh báo ở bản debug, xem
 * {@link #lastRowAgreement()}). Thiếu file hoặc sai dạng thì {@link #isAvailable()} là false và app dùng bản mock.
 * Nguồn và giấy phép model: docs/THIRD_PARTY.md.
 */
public final class TfliteFaceEmbedder implements FaceEmbedder {

    public static final String ASSET_PATH = "face/face_embedder.tflite";
    /** Hai hàng đầu ra của model hai đầu vào (cùng một ảnh) phải có cosine không thấp hơn mức này. */
    public static final double MIN_ROW_AGREEMENT = 0.99;
    private static final String TAG = "MAV_FACE";

    private Interpreter interpreter;
    private ModelLayout layout;
    private String version = "none";
    private volatile ImageNormalization normalization = ImageNormalization.MEAN_127_STD_128;
    private volatile double rowAgreement = Double.NaN;

    public TfliteFaceEmbedder(@NonNull Context context) {
        this(loadAsset(context));
    }

    /** Nạp model từ byte (dùng cho test); null hoặc sai dạng thì không sẵn sàng, không ném lỗi. */
    public TfliteFaceEmbedder(byte[] modelBytes) {
        if (modelBytes == null) {
            return;
        }
        try {
            ByteBuffer model = ByteBuffer.allocateDirect(modelBytes.length).order(ByteOrder.nativeOrder());
            model.put(modelBytes);
            model.rewind();
            Interpreter created = new Interpreter(model, new Interpreter.Options().setNumThreads(2));
            ModelLayout detected = detect(created);
            if (detected == null) {
                Log.w(TAG, "Model không đúng dạng được hỗ trợ ([1,N,N,3] hoặc [1,3,N,N], float32, đầu ra [k,D])");
                created.close();
                return;
            }
            layout = detected;
            version = detected.version();
            // Model Qualcomm khai báo khoảng [0, 1]; model NHWC kiểu MobileFaceNet gốc dùng (pixel - 127,5) / 128
            normalization = detected.channelsFirst ? ImageNormalization.SCALE_255
                    : ImageNormalization.MEAN_127_STD_128;
            interpreter = created;
        } catch (RuntimeException e) {
            Log.w(TAG, "Không nạp được model TFLite", e);
        }
    }

    private static byte[] loadAsset(Context context) {
        try (InputStream in = context.getApplicationContext().getAssets().open(ASSET_PATH)) {
            return readAll(in);
        } catch (IOException e) {
            Log.i(TAG, "Chưa có " + ASSET_PATH + " trong assets: eKYC thật chưa dùng được");
            return null;
        }
    }

    private static ModelLayout detect(Interpreter created) {
        List<int[]> inputs = new ArrayList<>();
        for (int i = 0; i < created.getInputTensorCount(); i++) {
            if (created.getInputTensor(i).dataType() != DataType.FLOAT32) {
                return null;
            }
            inputs.add(created.getInputTensor(i).shape());
        }
        if (created.getOutputTensorCount() != 1 || created.getOutputTensor(0).dataType() != DataType.FLOAT32) {
            return null;
        }
        return ModelLayout.detect(inputs, created.getOutputTensor(0).shape());
    }

    private static byte[] readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    @Override
    public boolean isAvailable() {
        return interpreter != null;
    }

    @NonNull
    @Override
    public String modelVersion() {
        return version;
    }

    @Override
    public int dimension() {
        return layout == null ? 0 : layout.dimension;
    }

    @Override
    public int inputSize() {
        return layout == null ? 0 : layout.size;
    }

    @NonNull
    @Override
    public ImageNormalization getNormalization() {
        return normalization;
    }

    @Override
    public void setNormalization(@NonNull ImageNormalization normalization) {
        this.normalization = normalization;
    }

    /** Cosine giữa hai hàng đầu ra của lần chạy gần nhất (model hai đầu vào); NaN nếu model một đầu vào. */
    public double lastRowAgreement() {
        return rowAgreement;
    }

    @NonNull
    @Override
    public synchronized float[] embed(@NonNull Bitmap alignedFace) {
        if (interpreter == null) {
            throw new IllegalStateException("Model chưa sẵn sàng");
        }
        int size = layout.size;
        Bitmap face = alignedFace.getWidth() == size && alignedFace.getHeight() == size
                ? alignedFace : Bitmap.createScaledBitmap(alignedFace, size, size, true);
        int[] pixels = new int[size * size];
        face.getPixels(pixels, 0, size, 0, 0, size, size);
        if (face != alignedFace) {
            face.recycle();
        }
        float[] packed = TensorPacker.pack(pixels, size, layout.channelsFirst, normalization);
        Object[] inputs = new Object[layout.inputCount];
        for (int i = 0; i < inputs.length; i++) {
            // Mỗi tensor một buffer riêng, cùng nội dung (img1 = img2 = ảnh thật)
            ByteBuffer buffer = ByteBuffer.allocateDirect(packed.length * 4).order(ByteOrder.nativeOrder());
            buffer.asFloatBuffer().put(packed);
            inputs[i] = buffer;
        }
        float[][] output = new float[layout.outputRows()][layout.dimension];
        Map<Integer, Object> outputs = new HashMap<>();
        outputs.put(0, output);
        interpreter.runForMultipleInputsOutputs(inputs, outputs);
        if (output.length > 1) {
            rowAgreement = FaceMath.cosine(output[0], output[1]);
            if (BuildConfig.DEBUG && rowAgreement < MIN_ROW_AGREEMENT) {
                Log.w(TAG, "Hai hàng đầu ra lệch nhau (cosine " + rowAgreement
                        + "): kiểm tra tiền xử lý hoặc layout model");
            }
        }
        return FaceMath.l2Normalize(output[0]);
    }

    public synchronized void close() {
        if (interpreter != null) {
            interpreter.close();
            interpreter = null;
        }
    }
}
