package com.example.pocketly;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Cá nhân và cài đặt (Q6, Quân phụ trách): thông tin tài khoản, mở Cài đặt, đổi mật khẩu, đăng xuất. */
public class ProfileActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_PROFILE);

        String username = Session.getUsername(this);
        TextView tvAvatar = findViewById(R.id.tvAvatar);
        TextView tvName = findViewById(R.id.tvProfileName);
        TextView tvEmail = findViewById(R.id.tvProfileEmail);
        tvName.setText(username);
        tvEmail.setText(Session.getEmail(this));
        if (!username.isEmpty()) {
            // Chữ cái đầu của tên làm ảnh đại diện
            tvAvatar.setText(username.substring(0, 1).toUpperCase());
        }

        findViewById(R.id.rowBudget).setOnClickListener(v ->
                startActivity(new Intent(this, BudgetActivity.class)));
        findViewById(R.id.rowRecurring).setOnClickListener(v ->
                startActivity(new Intent(this, RecurringActivity.class)));
        findViewById(R.id.rowCategory).setOnClickListener(v ->
                startActivity(new Intent(this, CategoryActivity.class)));
        findViewById(R.id.rowWallet).setOnClickListener(v ->
                startActivity(new Intent(this, WalletActivity.class)));
        findViewById(R.id.rowCurrency).setOnClickListener(v ->
                startActivity(new Intent(this, CurrencyConverterActivity.class)));
        findViewById(R.id.rowBackup).setOnClickListener(v ->
                startActivity(new Intent(this, BackupActivity.class)));

        Button btnSettings = findViewById(R.id.btnSettings);
        btnSettings.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));

        Button btnChangePassword = findViewById(R.id.btnChangePassword);
        btnChangePassword.setOnClickListener(v ->
                startActivity(new Intent(this, ChangePasswordActivity.class)));

        Button btnLogout = findViewById(R.id.btnLogout);
        btnLogout.setOnClickListener(v -> confirmLogout());
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.logout_confirm_title)
                .setMessage(R.string.logout_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.logout_action, (dialog, which) -> logout())
                .show();
    }

    /** Xoá Session rồi về màn Đăng nhập, đóng hết các màn đang mở. */
    private void logout() {
        Session.logout(this);
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
