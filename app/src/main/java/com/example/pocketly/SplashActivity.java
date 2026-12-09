package com.example.pocketly;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Màn hình chờ (Q5): hiện logo một lúc, rồi
 * - đã đăng nhập: vào Trang chủ (Trang chủ tự hỏi mã PIN nếu có bật khoá app)
 * - chưa đăng nhập: vào màn Đăng nhập
 */
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DELAY_MS = 1200;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable goNext = this::openNextScreen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        handler.postDelayed(goNext, SPLASH_DELAY_MS);
    }

    @Override
    protected void onDestroy() {
        // Người dùng thoát trước khi hết giờ thì không mở màn tiếp theo nữa
        handler.removeCallbacks(goNext);
        super.onDestroy();
    }

    private void openNextScreen() {
        Class<?> next = Session.isLoggedIn(this) ? MainActivity.class : LoginActivity.class;
        startActivity(new Intent(this, next));
        finish();
    }
}
