package com.example.pocketly;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.List;

/** Trang chủ (P1, Phúc phụ trách) theo Figma FinSight "Homepage". */
public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_TRANSACTION_ID = "transaction_id";
    public static final String EXTRA_TYPE = "type";
    public static final String EXTRA_WALLET_ID = "wallet_id";
    /** Thông báo nhắc nhở (Q8) gửi kèm cờ này để mở luôn màn Thêm giao dịch. */
    public static final String EXTRA_OPEN_ADD_TRANSACTION = "open_add_transaction";

    private static final String STATE_HIDE_BALANCE = "state_hide_balance";
    private static final int RECENT_LIMIT = 5;

    private HomeRepository repository;
    private HomeWalletAdapter walletAdapter;
    private HomeTransactionAdapter transactionAdapter;

    private TextView tvUsername;
    private TextView tvMonthBadge;
    private TextView tvTotalBalance;
    private TextView tvMonthIncome;
    private TextView tvMonthExpense;
    private TextView tvWalletsEmpty;
    private ImageButton btnToggleBalance;
    private RecyclerView rvWallets;
    private RecyclerView rvRecentTransactions;
    private View cardEmptyTransactions;

    private boolean hideBalance = false;
    private long currentTotalBalance = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Chưa đăng nhập (Q5) thì về màn Đăng nhập. Giữ đoạn này ở đầu onCreate,
        // vì thông báo nhắc nhở và nút Back có thể mở thẳng Trang chủ.
        if (!Session.isLoggedIn(this)) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        // Khoá ứng dụng (Q7): nếu đã bật mã PIN mà chưa mở khoá thì sang màn nhập PIN trước.
        // Nhập đúng, màn PIN sẽ mở lại Trang chủ. Giữ đoạn này ở đầu onCreate.
        if (PinActivity.needsUnlock(this)) {
            Intent intent = new Intent(this, PinActivity.class);
            intent.putExtra(PinActivity.EXTRA_MODE, PinActivity.MODE_UNLOCK);
            // Mở khoá xong màn PIN chuyển cờ này lại cho Trang chủ
            intent.putExtra(EXTRA_OPEN_ADD_TRANSACTION, wantsAddTransaction());
            startActivity(intent);
            finish();
            return;
        }

        if (savedInstanceState != null) {
            hideBalance = savedInstanceState.getBoolean(STATE_HIDE_BALANCE, false);
        }

        setContentView(R.layout.activity_main);
        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_HOME);

        repository = new HomeRepository(this);
        bindViews();
        setupRecyclerViews();
        setupActions();

        // Mở từ thông báo nhắc nhở (Q8): vào thẳng màn Thêm giao dịch, bấm Back thì về Trang chủ.
        // savedInstanceState == null để xoay màn hình không mở lại lần nữa.
        if (savedInstanceState == null && wantsAddTransaction()) {
            Intent intent = new Intent(this, TransactionEditActivity.class);
            intent.putExtra(TransactionEditActivity.EXTRA_TRANSACTION_ID, -1);
            startActivity(intent);
        }
    }

    private boolean wantsAddTransaction() {
        return getIntent().getBooleanExtra(EXTRA_OPEN_ADD_TRANSACTION, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Tạo các giao dịch định kỳ đã đến hạn trước khi tính số liệu (T6, Thiện)
        new RecurringRepository(this).generateDue(CategoryRepository.resolveUserId(this));
        loadHomeData();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_HIDE_BALANCE, hideBalance);
    }

    private void bindViews() {
        tvUsername = findViewById(R.id.tvUsername);
        tvMonthBadge = findViewById(R.id.tvMonthBadge);
        tvTotalBalance = findViewById(R.id.tvTotalBalance);
        tvMonthIncome = findViewById(R.id.tvMonthIncome);
        tvMonthExpense = findViewById(R.id.tvMonthExpense);
        tvWalletsEmpty = findViewById(R.id.tvWalletsEmpty);
        btnToggleBalance = findViewById(R.id.btnToggleBalance);
        rvWallets = findViewById(R.id.rvWallets);
        rvRecentTransactions = findViewById(R.id.rvRecentTransactions);
        cardEmptyTransactions = findViewById(R.id.cardEmptyTransactions);
    }

    private void setupRecyclerViews() {
        walletAdapter = new HomeWalletAdapter(wallet -> {
            Bundle extras = new Bundle();
            extras.putInt(EXTRA_WALLET_ID, wallet.id);
            openActivityIfExists("WalletActivity", extras);
        });
        walletAdapter.setHideBalance(hideBalance);
        rvWallets.setLayoutManager(
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvWallets.setAdapter(walletAdapter);

        transactionAdapter = new HomeTransactionAdapter(tx -> {
            Bundle extras = new Bundle();
            extras.putInt(EXTRA_TRANSACTION_ID, tx.id);
            openActivityIfExists("TransactionDetailActivity", extras);
        });
        rvRecentTransactions.setLayoutManager(new LinearLayoutManager(this));
        rvRecentTransactions.setAdapter(transactionAdapter);
    }

    private void setupActions() {
        btnToggleBalance.setOnClickListener(v -> {
            hideBalance = !hideBalance;
            renderBalanceVisibility();
        });

        Button btnManageWallets = findViewById(R.id.btnManageWallets);
        btnManageWallets.setOnClickListener(v -> openActivityIfExists("WalletActivity", null));

        Button btnSeeAll = findViewById(R.id.btnSeeAllTransactions);
        btnSeeAll.setOnClickListener(v -> {
            Intent intent = new Intent(this, HistoryActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(intent);
        });

        Button btnSeedDemo = findViewById(R.id.btnSeedDemo);
        btnSeedDemo.setOnClickListener(v -> {
            int userId = CategoryRepository.resolveUserId(this);
            if (repository.seedDemoDataIfEmpty(userId)) {
                Toast.makeText(this, R.string.home_seed_demo_done, Toast.LENGTH_SHORT).show();
                loadHomeData();
            }
        });

        FloatingActionButton fabAdd = findViewById(R.id.fabAddTransaction);
        fabAdd.setOnClickListener(v -> {
            Bundle extras = new Bundle();
            extras.putInt(EXTRA_TRANSACTION_ID, -1);
            extras.putString(EXTRA_TYPE, HomeRepository.TYPE_EXPENSE);
            openActivityIfExists("TransactionEditActivity", extras);
        });
    }

    private void loadHomeData() {
        int userId = CategoryRepository.resolveUserId(this);

        String username = Session.getUsername(this);
        tvUsername.setText(username != null && !username.trim().isEmpty()
                ? username.trim()
                : getString(R.string.app_name));
        tvMonthBadge.setText(HomeRepository.currentMonthLabel());

        // 1. Ví và tổng số dư
        List<HomeRepository.WalletSummary> wallets = repository.getWalletsWithBalance(userId);
        currentTotalBalance = repository.sumWalletBalances(wallets);
        walletAdapter.submitList(wallets);
        rvWallets.setVisibility(wallets.isEmpty() ? View.GONE : View.VISIBLE);
        tvWalletsEmpty.setVisibility(wallets.isEmpty() ? View.VISIBLE : View.GONE);
        renderBalanceVisibility();

        // 2. Tổng thu / chi trong tháng hiện tại
        HomeRepository.MonthlySummary monthly =
                repository.getMonthlySummary(userId, HomeRepository.currentYearMonth());
        tvMonthIncome.setText(Money.formatSigned(monthly.income));
        tvMonthExpense.setText(monthly.expense > 0
                ? Money.formatSigned(-monthly.expense)
                : Money.format(0L));

        // 3. 5 giao dịch gần nhất
        List<HomeRepository.RecentTransaction> recent =
                repository.getRecentTransactions(userId, RECENT_LIMIT);
        transactionAdapter.submitList(recent);
        boolean empty = recent.isEmpty();
        rvRecentTransactions.setVisibility(empty ? View.GONE : View.VISIBLE);
        cardEmptyTransactions.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void renderBalanceVisibility() {
        if (hideBalance) {
            tvTotalBalance.setText(R.string.home_balance_hidden);
            btnToggleBalance.setImageResource(R.drawable.ic_eye_off);
        } else {
            tvTotalBalance.setText(Money.format(currentTotalBalance));
            btnToggleBalance.setImageResource(R.drawable.ic_eye);
        }
        walletAdapter.setHideBalance(hideBalance);
    }

    /**
     * Mở Activity của thành viên khác nếu lớp đó đã được gộp vào nhánh dev;
     * nếu chưa có thì báo nhẹ để app không văng và không lỗi biên dịch.
     */
    private void openActivityIfExists(String simpleClassName, Bundle extras) {
        try {
            Class<?> target = Class.forName(getPackageName() + "." + simpleClassName);
            Intent intent = new Intent(this, target);
            if (extras != null) {
                intent.putExtras(extras);
            }
            startActivity(intent);
        } catch (ClassNotFoundException e) {
            Toast.makeText(this, R.string.screen_coming_soon, Toast.LENGTH_SHORT).show();
        }
    }
}
