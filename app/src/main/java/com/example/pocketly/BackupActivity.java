package com.example.pocketly;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Màn hình sao lưu và khôi phục dữ liệu lên Firebase Firestore (H6). */
public class BackupActivity extends AppCompatActivity {

    private BackupHelper backupHelper;
    private int userId;
    private String email;
    private String username;

    private TextView tvCloudStatus;
    private TextView tvCloudStats;
    private TextView tvLocalStats;
    private LinearProgressIndicator progressSync;
    private Button btnBackup;
    private Button btnRestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_backup);

        backupHelper = new BackupHelper(this);
        userId = Session.getUserId(this);
        email = Session.getEmail(this);
        username = Session.getUsername(this);

        ImageButton btnBack = findViewById(R.id.btnBack);
        TextView tvAccountEmail = findViewById(R.id.tvAccountEmail);
        tvCloudStatus = findViewById(R.id.tvCloudStatus);
        tvCloudStats = findViewById(R.id.tvCloudStats);
        tvLocalStats = findViewById(R.id.tvLocalStats);
        progressSync = findViewById(R.id.progressSync);
        btnBackup = findViewById(R.id.btnBackup);
        btnRestore = findViewById(R.id.btnRestore);

        tvAccountEmail.setText(email.isEmpty() ? getString(R.string.backup_error_no_account) : email);

        btnBack.setOnClickListener(v -> finish());
        btnBackup.setOnClickListener(v -> runBackup());
        btnRestore.setOnClickListener(v -> confirmRestore());

        refreshLocalStats();
        refreshCloudStatus();
    }

    private void refreshLocalStats() {
        if (userId <= 0) {
            tvLocalStats.setText(R.string.backup_error_no_account);
            return;
        }
        BackupHelper.BackupInfo local = backupHelper.getLocalSummary(userId);
        tvLocalStats.setText(formatStats(local));
    }

    private void refreshCloudStatus() {
        if (email.isEmpty()) {
            tvCloudStatus.setText(R.string.backup_cloud_empty);
            tvCloudStats.setVisibility(View.GONE);
            return;
        }
        tvCloudStatus.setText(R.string.backup_cloud_loading);
        backupHelper.fetchCloudStatus(email, new BackupHelper.StatusCallback() {
            @Override
            public void onLoaded(BackupHelper.BackupInfo info) {
                if (isFinishing() || isDestroyed()) return;
                if (info == null) {
                    tvCloudStatus.setText(R.string.backup_cloud_empty);
                    tvCloudStats.setVisibility(View.GONE);
                } else {
                    String time = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)
                            .format(new Date(info.updatedAt));
                    tvCloudStatus.setText(getString(R.string.backup_cloud_time_format, time));
                    tvCloudStats.setText(formatStats(info));
                    tvCloudStats.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                tvCloudStatus.setText(R.string.backup_cloud_error);
                tvCloudStats.setVisibility(View.GONE);
            }
        });
    }

    private void runBackup() {
        setBusy(true);
        backupHelper.backup(userId, email, username, new BackupHelper.Callback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                Toast.makeText(BackupActivity.this, R.string.backup_success, Toast.LENGTH_SHORT).show();
                refreshCloudStatus();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                Toast.makeText(BackupActivity.this,
                        getString(R.string.backup_error_failed, message), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void confirmRestore() {
        if (userId <= 0 || email.isEmpty()) {
            Toast.makeText(this, R.string.backup_error_no_account, Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.backup_restore_confirm_title)
                .setMessage(R.string.backup_restore_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.backup_restore_action, (dialog, which) -> runRestore())
                .show();
    }

    private void runRestore() {
        setBusy(true);
        backupHelper.restore(userId, email, new BackupHelper.Callback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                Toast.makeText(BackupActivity.this, R.string.backup_restore_success, Toast.LENGTH_SHORT).show();
                refreshLocalStats();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                Toast.makeText(BackupActivity.this,
                        getString(R.string.backup_error_failed, message), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setBusy(boolean busy) {
        progressSync.setVisibility(busy ? View.VISIBLE : View.GONE);
        btnBackup.setEnabled(!busy);
        btnRestore.setEnabled(!busy);
    }

    private String formatStats(BackupHelper.BackupInfo info) {
        return getString(
                R.string.backup_stats_format,
                info.wallets,
                info.categories,
                info.transactions,
                info.budgets
        );
    }
}
