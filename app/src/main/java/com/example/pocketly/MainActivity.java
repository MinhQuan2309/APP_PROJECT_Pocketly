package com.example.pocketly;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/** Trang chủ (P1, Phúc phụ trách). */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Khoá ứng dụng (Q7): nếu đã bật mã PIN mà chưa mở khoá thì sang màn nhập PIN trước.
        // Nhập đúng, màn PIN sẽ mở lại Trang chủ. Giữ đoạn này ở đầu onCreate.
        if (PinActivity.needsUnlock(this)) {
            Intent intent = new Intent(this, PinActivity.class);
            intent.putExtra(PinActivity.EXTRA_MODE, PinActivity.MODE_UNLOCK);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_HOME);
    }
}
