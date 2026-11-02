package com.example.mobilebanking.domain.model.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/**
 * Dạng model nhận diện mặt suy ra từ shape tensor lúc nạp, không dựa vào tên file. Hỗ trợ:
 * <ul>
 * <li>Một đầu vào {@code [1,N,N,3]} (NHWC), đầu ra {@code [1,D]}.</li>
 * <li>Một hoặc hai đầu vào giống hệt nhau {@code [1,3,N,N]} (NCHW), đầu ra {@code [k,D]} với k bằng số đầu vào
 * (model Qualcomm MobileFaceNet: hai ảnh vào, hai vector ra).</li>
 * </ul>
 * Kiểu dữ liệu (float32) do nơi gọi kiểm. Thuần Java.
 */
public final class ModelLayout {

    private static final int MIN_SIZE = 16;
    private static final int MAX_SIZE = 512;
    private static final int MIN_DIMENSION = 16;
    private static final int MAX_DIMENSION = 2048;

    public final int inputCount;
    public final boolean channelsFirst;
    public final int size;
    public final int dimension;

    private ModelLayout(int inputCount, boolean channelsFirst, int size, int dimension) {
        this.inputCount = inputCount;
        this.channelsFirst = channelsFirst;
        this.size = size;
        this.dimension = dimension;
    }

    /** Số hàng của tensor đầu ra (bằng số đầu vào). */
    public int outputRows() {
        return inputCount;
    }

    /** Phiên bản ghi cùng vector, phân biệt dạng để không so vector của hai dạng với nhau. */
    @NonNull
    public String version() {
        return "tflite-" + size + "-" + dimension + (channelsFirst ? "-nchw" : "") + (inputCount > 1 ? "-x" + inputCount : "");
    }

    /** Suy ra dạng từ shape; null nếu không đúng dạng nào được hỗ trợ. */
    @Nullable
    public static ModelLayout detect(@NonNull List<int[]> inputShapes, @NonNull int[] outputShape) {
        int count = inputShapes.size();
        if (count < 1 || count > 2 || outputShape.length != 2 || outputShape[0] != count) {
            return null;
        }
        int[] first = inputShapes.get(0);
        if (first.length != 4 || first[0] != 1) {
            return null;
        }
        for (int[] shape : inputShapes) {
            if (!java.util.Arrays.equals(first, shape)) {
                return null;
            }
        }
        int dimension = outputShape[1];
        if (dimension < MIN_DIMENSION || dimension > MAX_DIMENSION) {
            return null;
        }
        if (first[3] == 3 && first[1] == first[2] && validSize(first[1])) {
            return new ModelLayout(count, false, first[1], dimension);
        }
        if (first[1] == 3 && first[2] == first[3] && validSize(first[2])) {
            return new ModelLayout(count, true, first[2], dimension);
        }
        return null;
    }

    private static boolean validSize(int size) {
        return size >= MIN_SIZE && size <= MAX_SIZE;
    }
}
