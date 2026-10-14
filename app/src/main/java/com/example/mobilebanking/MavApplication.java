package com.example.mobilebanking;

import android.app.Application;

import com.example.mobilebanking.core.ServiceLocator;

public class MavApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ServiceLocator.init(this);
    }
}
