package com.example.mobilebanking;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Single Activity: chỉ chứa NavHostFragment (xem res/navigation/nav_graph.xml).
 * Mỗi Fragment tự xử lý inset của thanh hệ thống (core/ui/SystemBars).
 */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
    }
}
