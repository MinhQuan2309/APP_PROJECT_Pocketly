package com.example.pocketly;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/** Lịch sử giao dịch, tìm kiếm và lọc (T4-T5, Thiện phụ trách). Hiện là khung trống. */
public class HistoryActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_HISTORY);
    }
}
