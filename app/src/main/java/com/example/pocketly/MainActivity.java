package com.example.pocketly;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/** Trang chủ (P1, Phúc phụ trách). */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_HOME);
    }
}
