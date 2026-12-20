package com.example.pocketly;

import android.app.DatePickerDialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Chuyển tiền nội bộ giữa các ví mà không làm lệch tổng Thu/Chi tháng (nâng cấp H3). */
public class WalletTransferActivity extends AppCompatActivity {

    private WalletRepository repository;
    private WalletTransferAdapter adapter;
    private int userId;

    private List<Wallet> wallets = new ArrayList<>();
    private int fromWalletId = -1;
    private int toWalletId = -1;
    private String selectedDate;

    private ChipGroup chipGroupFrom;
    private ChipGroup chipGroupTo;
    private TextView tvWalletError;
    private TextInputLayout tilAmount;
    private TextInputEditText edtAmount;
    private TextInputEditText edtDate;
    private TextInputEditText edtNote;
    private TextView tvHistoryEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wallet_transfer);

        repository = new WalletRepository(this);
        userId = WalletRepository.resolveUserId(this);
        selectedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(Calendar.getInstance().getTime());

        ImageButton btnBack = findViewById(R.id.btnBack);
        chipGroupFrom = findViewById(R.id.chipGroupFrom);
        chipGroupTo = findViewById(R.id.chipGroupTo);
        Button btnSwap = findViewById(R.id.btnSwap);
        tvWalletError = findViewById(R.id.tvWalletError);
        tilAmount = findViewById(R.id.tilAmount);
        edtAmount = findViewById(R.id.edtAmount);
        edtDate = findViewById(R.id.edtDate);
        edtNote = findViewById(R.id.edtNote);
        Button btnTransfer = findViewById(R.id.btnTransfer);
        tvHistoryEmpty = findViewById(R.id.tvHistoryEmpty);
        RecyclerView rvTransfers = findViewById(R.id.rvTransfers);

        adapter = new WalletTransferAdapter(this::confirmDelete);
        rvTransfers.setLayoutManager(new LinearLayoutManager(this));
        rvTransfers.setAdapter(adapter);

        edtDate.setText(TransactionEditActivity.toDisplayDate(selectedDate));
        edtDate.setOnClickListener(v -> pickDate());
        findViewById(R.id.tilDate).setOnClickListener(v -> pickDate());

        edtAmount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tilAmount.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnBack.setOnClickListener(v -> finish());
        btnSwap.setOnClickListener(v -> swapWallets());
        btnTransfer.setOnClickListener(v -> submitTransfer());

        loadData();
    }

    private void loadData() {
        wallets = repository.getAll(userId);
        if (wallets.size() < 2) {
            Toast.makeText(this, R.string.wallet_transfer_need_two, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (findWallet(fromWalletId) == null) {
            fromWalletId = wallets.get(0).id;
        }
        if (findWallet(toWalletId) == null || toWalletId == fromWalletId) {
            for (Wallet w : wallets) {
                if (w.id != fromWalletId) {
                    toWalletId = w.id;
                    break;
                }
            }
        }

        renderWalletChips();
        loadTransfers();
    }

    private void renderWalletChips() {
        fillWalletGroup(chipGroupFrom, fromWalletId, id -> {
            fromWalletId = id;
            tvWalletError.setVisibility(View.GONE);
            tilAmount.setError(null);
        });
        fillWalletGroup(chipGroupTo, toWalletId, id -> {
            toWalletId = id;
            tvWalletError.setVisibility(View.GONE);
        });
    }

    private interface OnWalletSelected {
        void onSelected(int walletId);
    }

    private void fillWalletGroup(ChipGroup group, int selectedId, OnWalletSelected listener) {
        group.setOnCheckedStateChangeListener(null);
        group.removeAllViews();

        for (Wallet wallet : wallets) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setTag(wallet.id);
            chip.setText(wallet.name + " · " + Money.format(wallet.balance));
            chip.setCheckable(true);
            chip.setChipIconResource(WalletRepository.getTypeIconResId(wallet.type));
            chip.setChipIconTint(ColorStateList.valueOf(
                    getColor(WalletRepository.getTypeColorResId(wallet.type))));
            chip.setChipIconVisible(true);
            group.addView(chip);
            if (wallet.id == selectedId) {
                chip.setChecked(true);
            }
        }

        group.setOnCheckedStateChangeListener((g, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                int id = (int) g.findViewById(checkedIds.get(0)).getTag();
                listener.onSelected(id);
            }
        });
    }

    private void swapWallets() {
        int tmp = fromWalletId;
        fromWalletId = toWalletId;
        toWalletId = tmp;
        tvWalletError.setVisibility(View.GONE);
        tilAmount.setError(null);
        renderWalletChips();
    }

    private void pickDate() {
        Calendar cal = Calendar.getInstance();
        try {
            cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDate));
        } catch (Exception ignored) {
        }
        new DatePickerDialog(this, (view, year, month, day) -> {
            selectedDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
            edtDate.setText(TransactionEditActivity.toDisplayDate(selectedDate));
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void submitTransfer() {
        if (fromWalletId == -1 || toWalletId == -1 || fromWalletId == toWalletId) {
            tvWalletError.setText(R.string.wallet_transfer_error_same);
            tvWalletError.setVisibility(View.VISIBLE);
            return;
        }

        String rawAmount = edtAmount.getText() != null ? edtAmount.getText().toString().trim() : "";
        if (rawAmount.isEmpty()) {
            tilAmount.setError(getString(R.string.wallet_transfer_error_empty_amount));
            edtAmount.requestFocus();
            return;
        }
        long amount = TransactionRepository.parseAmount(rawAmount);
        if (amount <= 0) {
            tilAmount.setError(getString(R.string.wallet_transfer_error_invalid_amount));
            edtAmount.requestFocus();
            return;
        }

        Wallet fromWallet = findWallet(fromWalletId);
        if (fromWallet != null && amount > fromWallet.balance) {
            tilAmount.setError(getString(
                    R.string.wallet_transfer_error_insufficient, Money.format(fromWallet.balance)));
            edtAmount.requestFocus();
            return;
        }

        String note = edtNote.getText() != null ? edtNote.getText().toString().trim() : "";
        repository.insertTransfer(userId, fromWalletId, toWalletId, amount, selectedDate, note);

        edtAmount.setText("");
        edtNote.setText("");
        Toast.makeText(this, R.string.wallet_transfer_success, Toast.LENGTH_SHORT).show();
        loadData();
    }

    private void loadTransfers() {
        List<WalletTransfer> list = repository.getTransfers(userId);
        adapter.submitList(list);
        tvHistoryEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void confirmDelete(WalletTransfer transfer) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.wallet_transfer_delete_title)
                .setMessage(getString(
                        R.string.wallet_transfer_delete_confirm,
                        Money.format(transfer.amount),
                        transfer.fromWalletName,
                        transfer.toWalletName))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.pin_delete, (dialog, which) -> {
                    repository.deleteTransfer(transfer.id, userId);
                    Toast.makeText(this, R.string.wallet_transfer_deleted, Toast.LENGTH_SHORT).show();
                    loadData();
                })
                .show();
    }

    private Wallet findWallet(int id) {
        for (Wallet w : wallets) {
            if (w.id == id) return w;
        }
        return null;
    }
}
