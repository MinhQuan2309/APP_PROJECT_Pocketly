package com.example.pocketly;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/** Cá nhân và cài đặt (Q6, Quân phụ trách). Hiện là khung trống. */
public class ProfileActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_PROFILE);
    }
}
