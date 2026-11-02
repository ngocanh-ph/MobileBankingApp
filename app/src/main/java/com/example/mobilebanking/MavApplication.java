package com.example.mobilebanking;

import android.app.Application;

import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.firebase.FirebaseEnv;

public class MavApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ServiceLocator.init(this);
        if (!FirebaseEnv.isAvailable(this)) {
            // App chạy hoàn toàn trên Firebase: thiếu cấu hình thì báo rõ thay vì lỗi rải rác về sau
            throw new IllegalStateException("Thiếu app/google-services.json. Xem README, mục Firebase.");
        }
    }
}
