package com.example.mobilebanking.data.identity;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.Rect;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.identity.FaceGeometry;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceLandmark;

/**
 * Cắt mặt theo hộp của ML Kit và xoay cho hai mắt nằm ngang (nếu ML Kit trả toạ độ hai mắt), rồi thu về
 * {@code outSize} x {@code outSize} như model yêu cầu.
 */
public final class FaceAligner {

    /** Lấy rộng hơn hộp mặt một chút để có trán và cằm như dữ liệu huấn luyện thường cắt. */
    private static final float CROP_MARGIN = 1.3f;

    private FaceAligner() {
    }

    @NonNull
    public static Bitmap align(@NonNull Bitmap source, @NonNull Face face, int outSize) {
        Rect box = face.getBoundingBox();
        FaceGeometry.Square square = FaceGeometry.cropSquare(box.left, box.top, box.right, box.bottom, CROP_MARGIN);

        double roll = 0;
        FaceLandmark a = face.getLandmark(FaceLandmark.LEFT_EYE);
        FaceLandmark b = face.getLandmark(FaceLandmark.RIGHT_EYE);
        if (a != null && b != null) {
            PointF pa = a.getPosition();
            PointF pb = b.getPosition();
            // Theo vị trí trong ảnh: mắt có x nhỏ hơn là bên trái
            PointF left = pa.x <= pb.x ? pa : pb;
            PointF right = pa.x <= pb.x ? pb : pa;
            roll = FaceGeometry.rollDegrees(left.x, left.y, right.x, right.y);
        }

        float scale = outSize / square.size;
        Matrix matrix = new Matrix();
        matrix.postTranslate(-(square.left + square.size / 2f), -(square.top + square.size / 2f));
        matrix.postRotate((float) roll);
        matrix.postScale(scale, scale);
        matrix.postTranslate(outSize / 2f, outSize / 2f);

        Bitmap out = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(source, matrix, paint);
        return out;
    }
}
