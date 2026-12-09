package com.example.pocketly;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/** Thống kê và biểu đồ (P2-P4, Phúc phụ trách). Hiện là khung trống. */
public class StatisticsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_statistics);

        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_STATISTICS);
    }
}
