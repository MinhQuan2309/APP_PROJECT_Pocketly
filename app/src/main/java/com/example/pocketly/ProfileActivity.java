package com.example.pocketly;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Locale;

/** Cá nhân và cài đặt (Q6, Quân phụ trách): thông tin tài khoản, đổi ảnh đại diện, mở Cài đặt, đổi mật khẩu, đăng xuất. */
public class ProfileActivity extends AppCompatActivity {

    private int userId;
    private TextView tvAvatar;
    private ImageView ivAvatar;

    private final ActivityResultLauncher<String> pickAvatarLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                if (AvatarHelper.saveFromUri(this, userId, uri)) {
                    AvatarHelper.loadInto(this, userId, ivAvatar, tvAvatar);
                    Toast.makeText(this, R.string.profile_avatar_saved, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, R.string.profile_avatar_error, Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_PROFILE);

        userId = CategoryRepository.resolveUserId(this);
        String username = Session.getUsername(this);
        tvAvatar = findViewById(R.id.tvAvatar);
        ivAvatar = findViewById(R.id.ivAvatar);
        TextView tvName = findViewById(R.id.tvProfileName);
        TextView tvEmail = findViewById(R.id.tvProfileEmail);
        tvName.setText(username);
        tvEmail.setText(Session.getEmail(this));
        if (!username.isEmpty()) {
            // Chữ cái đầu của tên làm ảnh đại diện mặc định
            tvAvatar.setText(username.substring(0, 1).toUpperCase(Locale.getDefault()));
        }
        AvatarHelper.loadInto(this, userId, ivAvatar, tvAvatar);
        findViewById(R.id.flAvatarPicker).setOnClickListener(v -> onAvatarClick());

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

    private void onAvatarClick() {
        if (!AvatarHelper.hasAvatar(this, userId)) {
            pickAvatarLauncher.launch("image/*");
            return;
        }
        String[] options = {
                getString(R.string.profile_avatar_pick),
                getString(R.string.profile_avatar_remove)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.profile_avatar_change)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        pickAvatarLauncher.launch("image/*");
                    } else {
                        AvatarHelper.clear(this, userId);
                        AvatarHelper.loadInto(this, userId, ivAvatar, tvAvatar);
                        Toast.makeText(this, R.string.profile_avatar_removed, Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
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
