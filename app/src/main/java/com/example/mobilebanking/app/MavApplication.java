package com.example.mobilebanking.app;

import android.app.Application;

import com.example.mobilebanking.data.firebase.FirebaseEnv;

public class MavApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ServiceLocator.init(this);
        if (!FirebaseEnv.isAvailable(this)) {
            throw new IllegalStateException("Thiếu app/google-services.json. Xem README, mục Firebase.");
        }
    }
}
