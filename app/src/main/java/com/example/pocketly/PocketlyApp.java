package com.example.pocketly;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Chạy một lần khi app khởi động, trước mọi màn hình.
 * Áp dụng chế độ sáng/tối đã chọn trong Cài đặt để màn hình đầu tiên đã đúng màu.
 */
public class PocketlyApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(Session.getThemeMode(this));
    }
}
