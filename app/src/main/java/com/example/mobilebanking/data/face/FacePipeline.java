package com.example.mobilebanking.data.face;

import android.graphics.Bitmap;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.port.FaceEmbedder;
import com.google.mlkit.vision.face.Face;


public final class FacePipeline {

    public enum Status {
        OK,
        NO_FACE,
        MULTIPLE_FACES,
        MODEL_UNAVAILABLE
    }

    public static final class Result {
        @NonNull
        public final Status status;
        @Nullable
        public final float[] embedding;
        @Nullable
        public final Bitmap aligned;
        public final long detectMs;
        public final long embedMs;

        Result(@NonNull Status status, @Nullable float[] embedding, @Nullable Bitmap aligned, long detectMs,
               long embedMs) {
            this.status = status;
            this.embedding = embedding;
            this.aligned = aligned;
            this.detectMs = detectMs;
            this.embedMs = embedMs;
        }
    }

    private final MlKitFaceDetector detector;
    private final FaceEmbedder embedder;

    public FacePipeline(@NonNull MlKitFaceDetector detector, @NonNull FaceEmbedder embedder) {
        this.detector = detector;
        this.embedder = embedder;
    }

    @NonNull
    public FaceEmbedder getEmbedder() {
        return embedder;
    }

    @NonNull
    public Result process(@NonNull Bitmap upright) {
        long t0 = SystemClock.elapsedRealtime();
        MlKitFaceDetector.Detected detected = detector.detect(upright, t0);
        return process(upright, detected, SystemClock.elapsedRealtime() - t0);
    }

    @NonNull
    public Result process(@NonNull Bitmap upright, @NonNull MlKitFaceDetector.Detected detected, long detectMs) {
        if (!embedder.isAvailable()) {
            return new Result(Status.MODEL_UNAVAILABLE, null, null, detectMs, 0);
        }
        if (detected.faces.isEmpty()) {
            return new Result(Status.NO_FACE, null, null, detectMs, 0);
        }
        if (detected.faces.size() > 1) {
            return new Result(Status.MULTIPLE_FACES, null, null, detectMs, 0);
        }
        Face face = detected.faces.get(0);
        Bitmap aligned = FaceAligner.align(upright, face, embedder.inputSize());
        long t1 = SystemClock.elapsedRealtime();
        float[] embedding = embedder.embed(aligned);
        return new Result(Status.OK, embedding, aligned, detectMs, SystemClock.elapsedRealtime() - t1);
    }
}
