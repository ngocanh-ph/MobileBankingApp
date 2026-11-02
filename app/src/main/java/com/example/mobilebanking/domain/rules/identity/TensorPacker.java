package com.example.mobilebanking.domain.rules.identity;

import androidx.annotation.NonNull;

/**
 * Xếp điểm ảnh ARGB_8888 của Android thành mảng float cho tensor đầu vào. Mỗi int là 0xAARRGGBB nên đỏ ở byte thứ hai
 * từ cao (dịch 16), lục dịch 8, lam ở byte thấp; thứ tự kênh luôn là R, G, B (không phải BGR). Thuần Java.
 */
public final class TensorPacker {

    private TensorPacker() {
    }

    /**
     * @param argb          size*size điểm ảnh theo hàng, từ trái sang phải, trên xuống dưới
     * @param channelsFirst true: NCHW (mặt phẳng R, rồi G, rồi B); false: NHWC (R, G, B xen kẽ từng điểm)
     */
    @NonNull
    public static float[] pack(@NonNull int[] argb, int size, boolean channelsFirst,
                               @NonNull ImageNormalization normalization) {
        int count = size * size;
        if (argb.length != count) {
            throw new IllegalArgumentException("Cần " + count + " điểm ảnh, có " + argb.length);
        }
        float[] out = new float[count * 3];
        for (int i = 0; i < count; i++) {
            int p = argb[i];
            float r = normalization.apply((p >> 16) & 0xFF);
            float g = normalization.apply((p >> 8) & 0xFF);
            float b = normalization.apply(p & 0xFF);
            if (channelsFirst) {
                out[i] = r;
                out[count + i] = g;
                out[2 * count + i] = b;
            } else {
                out[3 * i] = r;
                out[3 * i + 1] = g;
                out[3 * i + 2] = b;
            }
        }
        return out;
    }
}
