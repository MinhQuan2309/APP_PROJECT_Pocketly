package com.example.pocketly;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** Danh sách ví và tổng số dư (H3). */
public class WalletActivity extends AppCompatActivity {

    public static final String EXTRA_WALLET_ID = "wallet_id";

    private WalletRepository repository;
    private WalletAdapter adapter;
    private TextView tvTotalBalance;
    private TextView tvWalletCount;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wallet);

        repository = new WalletRepository(this);

        ImageButton btnBack = findViewById(R.id.btnBack);
        tvTotalBalance = findViewById(R.id.tvTotalBalance);
        tvWalletCount = findViewById(R.id.tvWalletCount);
        RecyclerView rvWallets = findViewById(R.id.rvWallets);
        tvEmpty = findViewById(R.id.tvEmpty);
        Button btnTransferWallet = findViewById(R.id.btnTransferWallet);
        Button btnAddWallet = findViewById(R.id.btnAddWallet);

        adapter = new WalletAdapter(new WalletAdapter.Listener() {
            @Override
            public void onEdit(Wallet wallet) {
                openEdit(wallet.id);
            }

            @Override
            public void onDelete(Wallet wallet) {
                confirmDelete(wallet);
            }
        });

        rvWallets.setLayoutManager(new LinearLayoutManager(this));
        rvWallets.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());
        btnTransferWallet.setOnClickListener(v -> openTransfer());
        btnAddWallet.setOnClickListener(v -> openEdit(-1));

        // Khi Trang chủ bấm trực tiếp vào một thẻ ví (truyền wallet_id), mở thẳng màn sửa ví đó
        if (savedInstanceState == null) {
            int targetWalletId = getIntent().getIntExtra(EXTRA_WALLET_ID, -1);
            if (targetWalletId != -1) {
                openEdit(targetWalletId);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadWallets();
    }

    private void loadWallets() {
        int userId = WalletRepository.resolveUserId(this);
        List<Wallet> list = repository.getAll(userId);
        long totalBalance = repository.getTotalBalance(userId);

        tvTotalBalance.setText(Money.format(totalBalance));
        tvWalletCount.setText(getString(R.string.wallet_count_format, list.size()));
        adapter.submitList(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openTransfer() {
        int userId = WalletRepository.resolveUserId(this);
        if (repository.getCount(userId) < 2) {
            Toast.makeText(this, R.string.wallet_transfer_need_two, Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(new Intent(this, WalletTransferActivity.class));
    }

    private void openEdit(int walletId) {
        Intent intent = new Intent(this, WalletEditActivity.class);
        intent.putExtra(EXTRA_WALLET_ID, walletId);
        startActivity(intent);
    }

    private void confirmDelete(Wallet wallet) {
        int userId = WalletRepository.resolveUserId(this);
        if (repository.isUsed(wallet.id, userId)) {
            Toast.makeText(this, R.string.wallet_delete_in_use, Toast.LENGTH_SHORT).show();
            return;
        }
        if (repository.getCount(userId) <= 1) {
            Toast.makeText(this, R.string.wallet_delete_last, Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.wallet_delete)
                .setMessage(getString(R.string.wallet_delete_confirm, wallet.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.pin_delete, (dialog, which) -> {
                    if (repository.delete(wallet.id, userId)) {
                        Toast.makeText(this, R.string.wallet_deleted, Toast.LENGTH_SHORT).show();
                        loadWallets();
                    } else {
                        Toast.makeText(this, R.string.wallet_delete_in_use, Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}
