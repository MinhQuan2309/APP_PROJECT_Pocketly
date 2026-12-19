package com.example.pocketly;

import android.app.Application;

/** Áp dụng chế độ Sáng/Tối đã lưu trước khi màn hình đầu tiên hiển thị. */
public class PocketlyApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Session.applyDarkMode(this);
    }
}
