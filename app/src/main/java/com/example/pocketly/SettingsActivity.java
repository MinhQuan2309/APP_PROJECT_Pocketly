package com.example.pocketly;

import android.Manifest;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Locale;

/** Cài đặt (Q6): chế độ sáng/tối, bật/tắt khoá ứng dụng (Q7) và nhắc nhập chi tiêu (Q8). */
public class SettingsActivity extends AppCompatActivity {

    private static final int REQUEST_NOTIFICATION = 100;

    /** Thứ tự trùng với mảng R.array.theme_modes: Theo hệ thống, Sáng, Tối. */
    private static final int[] THEME_MODES = {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES
    };

    private MaterialSwitch switchPin, switchReminder;
    private LinearLayout rowChangePin;
    private TextView tvReminderTime, tvThemeMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        ImageButton btnBack = findViewById(R.id.btnBack);
        switchPin = findViewById(R.id.switchPin);
        rowChangePin = findViewById(R.id.rowChangePin);
        switchReminder = findViewById(R.id.switchReminder);
        tvReminderTime = findViewById(R.id.tvReminderTime);
        LinearLayout rowReminderTime = findViewById(R.id.rowReminderTime);

        btnBack.setOnClickListener(v -> finish());

        // ----- Giao diện -----
        tvThemeMode = findViewById(R.id.tvThemeMode);
        LinearLayout rowTheme = findViewById(R.id.rowTheme);
        rowTheme.setOnClickListener(v -> pickThemeMode());

        // ----- Khoá ứng dụng -----
        // Dùng setOnClickListener (không dùng setOnCheckedChangeListener) để chỉ chạy khi
        // người dùng bấm, không chạy khi code tự setChecked trong refresh().
        switchPin.setOnClickListener(v -> {
            boolean wantOn = switchPin.isChecked();
            // Trả công tắc về như cũ; nó chỉ đổi thật sau khi nhập PIN thành công (xem onResume)
            switchPin.setChecked(!wantOn);
            openPin(wantOn ? PinActivity.MODE_SETUP : PinActivity.MODE_DISABLE);
        });
        rowChangePin.setOnClickListener(v -> openPin(PinActivity.MODE_CHANGE));

        // ----- Nhắc nhở -----
        switchReminder.setOnClickListener(v -> {
            if (switchReminder.isChecked()) {
                turnOnReminder();
            } else {
                Session.saveReminder(this, false, Session.getReminderTime(this));
                ReminderReceiver.cancel(this);
                Toast.makeText(this, R.string.settings_reminder_off, Toast.LENGTH_SHORT).show();
            }
        });
        rowReminderTime.setOnClickListener(v -> pickReminderTime());
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Quay lại từ màn nhập PIN thì cập nhật công tắc theo dữ liệu mới
        refresh();
    }

    private void refresh() {
        boolean pinOn = Session.isPinEnabled(this);
        switchPin.setChecked(pinOn);
        rowChangePin.setVisibility(pinOn ? View.VISIBLE : View.GONE);

        switchReminder.setChecked(Session.isReminderEnabled(this));
        tvReminderTime.setText(Session.getReminderTime(this));

        String[] names = getResources().getStringArray(R.array.theme_modes);
        tvThemeMode.setText(names[themeIndex()]);
    }

    private int themeIndex() {
        int mode = Session.getThemeMode(this);
        for (int i = 0; i < THEME_MODES.length; i++) {
            if (THEME_MODES[i] == mode) return i;
        }
        return 0;
    }

    /** Hộp thoại chọn Sáng / Tối / Theo hệ thống. Chọn xong app đổi màu ngay. */
    private void pickThemeMode() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_theme_title)
                .setSingleChoiceItems(R.array.theme_modes, themeIndex(), (dialog, which) -> {
                    dialog.dismiss();
                    Session.saveThemeMode(this, THEME_MODES[which]);
                    // Cập nhật chữ ngay: nếu màu không đổi (máy đang tối sẵn) thì màn hình không vẽ lại
                    refresh();
                    // Các màn đang mở tự vẽ lại theo màu mới
                    AppCompatDelegate.setDefaultNightMode(THEME_MODES[which]);
                })
                .show();
    }

    private void openPin(String mode) {
        Intent intent = new Intent(this, PinActivity.class);
        intent.putExtra(PinActivity.EXTRA_MODE, mode);
        startActivity(intent);
    }

    // ---------- Nhắc nhở ----------

    private void turnOnReminder() {
        // Android 13 trở lên: hỏi quyền gửi thông báo trước
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ReminderReceiver.canNotify(this)) {
            switchReminder.setChecked(false);
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATION);
            return;
        }
        String time = Session.getReminderTime(this);
        Session.saveReminder(this, true, time);
        ReminderReceiver.schedule(this);
        switchReminder.setChecked(true);
        Toast.makeText(this, getString(R.string.settings_reminder_on, time), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_NOTIFICATION) return;

        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            turnOnReminder();
        } else {
            Toast.makeText(this, R.string.settings_need_notification, Toast.LENGTH_LONG).show();
        }
    }

    private void pickReminderTime() {
        String[] parts = Session.getReminderTime(this).split(":");
        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);

        new TimePickerDialog(this, (view, newHour, newMinute) -> {
            String time = String.format(Locale.US, "%02d:%02d", newHour, newMinute);
            boolean enabled = Session.isReminderEnabled(this);
            Session.saveReminder(this, enabled, time);
            tvReminderTime.setText(time);
            if (enabled) {
                // Đang bật thì hẹn lại theo giờ mới
                ReminderReceiver.schedule(this);
                Toast.makeText(this, getString(R.string.settings_reminder_on, time), Toast.LENGTH_SHORT).show();
            }
        }, hour, minute, true).show();
    }
}
