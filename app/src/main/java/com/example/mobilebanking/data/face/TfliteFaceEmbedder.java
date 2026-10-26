package com.example.mobilebanking.data.face;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.Log;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.face.FaceEmbedder;
import com.example.mobilebanking.domain.face.FaceMath;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * TensorFlow Lite chạy model nhận diện mặt (họ MobileFaceNet) từ {@value #ASSET_PATH} trong assets. File model KHÔNG
 * nằm trong repo cho tới khi nhóm chốt nguồn và giấy phép (xem docs/THIRD_PARTY.md); thiếu file thì
 * {@link #isAvailable()} trả false và app dùng bản mock.
 * <p>
 * Giả định tiền xử lý của MobileFaceNet: RGB, chuẩn hóa (pixel - 127,5) / 128. Kích thước vào và số chiều ra đọc từ
 * chính model.
 */
public final class TfliteFaceEmbedder implements FaceEmbedder {

    public static final String ASSET_PATH = "face/face_embedder.tflite";
    private static final String TAG = "MAV_FACE";
    private static final float MEAN = 127.5f;
    private static final float STD = 128f;

    private Interpreter interpreter;
    private int inputSize;
    private int dimension;
    private String version = "none";

    public TfliteFaceEmbedder(@NonNull Context context) {
        try (InputStream in = context.getApplicationContext().getAssets().open(ASSET_PATH)) {
            byte[] bytes = readAll(in);
            ByteBuffer model = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
            model.put(bytes);
            model.rewind();
            Interpreter.Options options = new Interpreter.Options().setNumThreads(2);
            Interpreter created = new Interpreter(model, options);
            int[] in0 = created.getInputTensor(0).shape();
            int[] out0 = created.getOutputTensor(0).shape();
            boolean floatIo = created.getInputTensor(0).dataType() == DataType.FLOAT32
                    && created.getOutputTensor(0).dataType() == DataType.FLOAT32;
            if (!floatIo || in0.length != 4 || in0[3] != 3 || in0[1] != in0[2] || out0.length != 2) {
                Log.w(TAG, "Model không đúng dạng [1,N,N,3] float32 -> [1,D]");
                created.close();
                return;
            }
            inputSize = in0[1];
            dimension = out0[1];
            version = "tflite-" + inputSize + "-" + dimension;
            interpreter = created;
        } catch (IOException e) {
            Log.i(TAG, "Chưa có " + ASSET_PATH + " trong assets: eKYC thật chưa dùng được");
        } catch (RuntimeException e) {
            Log.w(TAG, "Không nạp được model TFLite", e);
        }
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
        return dimension;
    }

    @Override
    public int inputSize() {
        return inputSize;
    }

    @NonNull
    @Override
    public synchronized float[] embed(@NonNull Bitmap alignedFace) {
        if (interpreter == null) {
            throw new IllegalStateException("Model chưa sẵn sàng");
        }
        Bitmap face = alignedFace.getWidth() == inputSize && alignedFace.getHeight() == inputSize
                ? alignedFace : Bitmap.createScaledBitmap(alignedFace, inputSize, inputSize, true);
        int[] pixels = new int[inputSize * inputSize];
        face.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize);
        if (face != alignedFace) {
            face.recycle();
        }
        ByteBuffer input = ByteBuffer.allocateDirect(pixels.length * 3 * 4).order(ByteOrder.nativeOrder());
        for (int p : pixels) {
            input.putFloat((((p >> 16) & 0xFF) - MEAN) / STD);
            input.putFloat((((p >> 8) & 0xFF) - MEAN) / STD);
            input.putFloat(((p & 0xFF) - MEAN) / STD);
        }
        input.rewind();
        float[][] output = new float[1][dimension];
        interpreter.run(input, output);
        return FaceMath.l2Normalize(output[0]);
    }

    public synchronized void close() {
        if (interpreter != null) {
            interpreter.close();
            interpreter = null;
        }
    }
}
