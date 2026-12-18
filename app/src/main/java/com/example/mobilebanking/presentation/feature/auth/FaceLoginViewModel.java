package com.example.mobilebanking.presentation.feature.auth;

import androidx.annotation.NonNull;

import com.example.mobilebanking.data.face.FacePipeline;
import com.example.mobilebanking.data.face.MlKitFaceDetector;
import com.example.mobilebanking.domain.usecase.face.FaceVerifyUseCase;
import com.example.mobilebanking.presentation.feature.auth.step.FaceVerifyViewModel;

/**
 * Quét mặt ở màn Đăng nhập: cùng luồng với xác thực giao dịch, chỉ khác use case đọc vector đã cất trong máy
 * (chưa có phiên Firebase nên không đọc được kyc/{uid}). Là lớp riêng để factory cấp được thể hiện thứ hai.
 */
public class FaceLoginViewModel extends FaceVerifyViewModel {

    public FaceLoginViewModel(@NonNull FacePipeline pipeline, @NonNull MlKitFaceDetector frameDetector,
                              @NonNull FaceVerifyUseCase useCase, double threshold) {
        super(pipeline, frameDetector, useCase, threshold);
    }
}
