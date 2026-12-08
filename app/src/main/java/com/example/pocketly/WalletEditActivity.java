package com.example.pocketly;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Thêm hoặc sửa ví (H3). Nhận wallet_id qua Intent (-1 là thêm mới). */
public class WalletEditActivity extends AppCompatActivity {

    private WalletRepository repository;
    private int userId;
    private int walletId = -1;
    private String selectedType = Wallet.TYPE_CASH;

    private ImageView ivPreview;
    private TextInputLayout tilName;
    private TextInputEditText edtName;
    private TextInputLayout tilInitialBalance;
    private TextInputEditText edtInitialBalance;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wallet_edit);

        repository = new WalletRepository(this);
        userId = WalletRepository.resolveUserId(this);
        walletId = getIntent().getIntExtra(WalletActivity.EXTRA_WALLET_ID, -1);

        ImageButton btnBack = findViewById(R.id.btnBack);
        TextView tvTitle = findViewById(R.id.tvTitle);
        ivPreview = findViewById(R.id.ivPreview);
        TextView tvCurrentBalance = findViewById(R.id.tvCurrentBalance);
        ChipGroup chipGroupType = findViewById(R.id.chipGroupType);
        Chip chipCash = findViewById(R.id.chipCash);
        Chip chipBank = findViewById(R.id.chipBank);
        Chip chipEwallet = findViewById(R.id.chipEwallet);
        tilName = findViewById(R.id.tilName);
        edtName = findViewById(R.id.edtName);
        tilInitialBalance = findViewById(R.id.tilInitialBalance);
        edtInitialBalance = findViewById(R.id.edtInitialBalance);
        Button btnSave = findViewById(R.id.btnSave);
        Button btnDeleteWallet = findViewById(R.id.btnDeleteWallet);

        if (walletId != -1) {
            Wallet existing = repository.getById(walletId, userId);
            if (existing == null) {
                finish();
                return;
            }
            tvTitle.setText(R.string.wallet_edit);
            edtName.setText(existing.name);
            edtInitialBalance.setText(String.valueOf(existing.initialBalance));
            selectedType = existing.type != null ? existing.type : Wallet.TYPE_CASH;

            tvCurrentBalance.setText(getString(
                    R.string.wallet_current_balance_format, Money.format(existing.balance)));
            tvCurrentBalance.setTextColor(ContextCompat.getColor(
                    this, existing.balance < 0 ? R.color.error_300 : R.color.primary_300));
            tvCurrentBalance.setVisibility(View.VISIBLE);
            btnDeleteWallet.setVisibility(View.VISIBLE);
        } else {
            edtInitialBalance.setText("0");
        }

        if (Wallet.TYPE_BANK.equals(selectedType)) {
            chipBank.setChecked(true);
        } else if (Wallet.TYPE_EWALLET.equals(selectedType)) {
            chipEwallet.setChecked(true);
        } else {
            chipCash.setChecked(true);
        }

        chipGroupType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipBank)) {
                selectedType = Wallet.TYPE_BANK;
            } else if (checkedIds.contains(R.id.chipEwallet)) {
                selectedType = Wallet.TYPE_EWALLET;
            } else {
                selectedType = Wallet.TYPE_CASH;
            }
            refreshPreview();
        });

        TextWatcher clearErrors = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tilName.setError(null);
                tilInitialBalance.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };
        edtName.addTextChangedListener(clearErrors);
        edtInitialBalance.addTextChangedListener(clearErrors);

        refreshPreview();

        btnBack.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> save());
        btnDeleteWallet.setOnClickListener(v -> confirmDelete());
    }

    private void refreshPreview() {
        int accent = ContextCompat.getColor(this, WalletRepository.getTypeColorResId(selectedType));
        ivPreview.setImageResource(WalletRepository.getTypeIconResId(selectedType));
        ivPreview.setImageTintList(ColorStateList.valueOf(accent));
        ivPreview.setBackgroundTintList(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, 38)));
    }

    private void save() {
        String name = edtName.getText() != null ? edtName.getText().toString().trim() : "";
        if (name.isEmpty()) {
            tilName.setError(getString(R.string.wallet_error_empty_name));
            edtName.requestFocus();
            return;
        }
        if (repository.existsByName(userId, name, walletId)) {
            tilName.setError(getString(R.string.wallet_error_duplicate));
            edtName.requestFocus();
            return;
        }

        String rawBalance = edtInitialBalance.getText() != null
                ? edtInitialBalance.getText().toString().trim() : "";
        long initialBalance = parseInitialBalance(rawBalance);
        if (initialBalance < 0) {
            edtInitialBalance.requestFocus();
            return;
        }

        Wallet wallet = new Wallet(walletId, userId, name, selectedType, initialBalance);
        if (walletId == -1) {
            repository.insert(wallet);
        } else {
            repository.update(wallet);
        }
        Toast.makeText(this, R.string.wallet_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private long parseInitialBalance(String raw) {
        if (raw.isEmpty()) return 0L;
        if (raw.startsWith("-")) {
            tilInitialBalance.setError(getString(R.string.wallet_error_negative_balance));
            return -1L;
        }
        if (!raw.matches("^\\d+$") && !raw.matches("^\\d{1,3}(\\.\\d{3})+$")) {
            tilInitialBalance.setError(getString(R.string.wallet_error_invalid_balance));
            return -1L;
        }
        try {
            return Long.parseLong(raw.replace(".", ""));
        } catch (NumberFormatException e) {
            tilInitialBalance.setError(getString(R.string.wallet_error_invalid_balance));
            return -1L;
        }
    }

    private void confirmDelete() {
        if (repository.isUsed(walletId, userId)) {
            Toast.makeText(this, R.string.wallet_delete_in_use, Toast.LENGTH_SHORT).show();
            return;
        }
        if (repository.getCount(userId) <= 1) {
            Toast.makeText(this, R.string.wallet_delete_last, Toast.LENGTH_SHORT).show();
            return;
        }

        String name = edtName.getText() != null ? edtName.getText().toString().trim() : "";
        new AlertDialog.Builder(this)
                .setTitle(R.string.wallet_delete)
                .setMessage(getString(R.string.wallet_delete_confirm, name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.pin_delete, (dialog, which) -> {
                    if (repository.delete(walletId, userId)) {
                        Toast.makeText(this, R.string.wallet_deleted, Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, R.string.wallet_delete_in_use, Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}
