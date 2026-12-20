package com.example.pocketly;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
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

    private TextView tvHomeBudgetBadge;
    private View layoutHomeBudgetProgress;
    private TextView tvHomeBudgetSpent;
    private TextView tvHomeBudgetPercent;
    private LinearProgressIndicator progressHomeBudget;
    private TextView tvHomeBudgetAlert;
    private TextView tvHomeBudgetEmpty;

    private boolean hideBalance = false;
    private long currentTotalBalance = 0L;
    private String homeBudgetTargetPeriod = BudgetRepository.currentMonth();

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

        tvHomeBudgetBadge = findViewById(R.id.tvHomeBudgetBadge);
        layoutHomeBudgetProgress = findViewById(R.id.layoutHomeBudgetProgress);
        tvHomeBudgetSpent = findViewById(R.id.tvHomeBudgetSpent);
        tvHomeBudgetPercent = findViewById(R.id.tvHomeBudgetPercent);
        progressHomeBudget = findViewById(R.id.progressHomeBudget);
        tvHomeBudgetAlert = findViewById(R.id.tvHomeBudgetAlert);
        tvHomeBudgetEmpty = findViewById(R.id.tvHomeBudgetEmpty);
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

        findViewById(R.id.cardHomeBudget).setOnClickListener(v -> {
            Intent intent = new Intent(this, BudgetActivity.class);
            intent.putExtra(BudgetActivity.EXTRA_MONTH, homeBudgetTargetPeriod);
            startActivity(intent);
        });

        View cardSavingGoals = findViewById(R.id.cardSavingGoals);
        cardSavingGoals.setOnClickListener(v ->
                startActivity(new Intent(this, SavingGoalActivity.class)));

        View cardExportReport = findViewById(R.id.cardExportReport);
        cardExportReport.setOnClickListener(v ->
                startActivity(new Intent(this, ReportActivity.class)));

        Button btnSeeAll = findViewById(R.id.btnSeeAllTransactions);
        btnSeeAll.setOnClickListener(v -> {
            Intent intent = new Intent(this, HistoryActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(intent);
        });

        FloatingActionButton fabAdd = findViewById(R.id.fabAddTransaction);
        fabAdd.setOnClickListener(v -> showQuickAddSheet());
    }

    private void showQuickAddSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_quick_add, null);

        view.findViewById(R.id.optQuickTransaction).setOnClickListener(v -> {
            sheet.dismiss();
            Bundle extras = new Bundle();
            extras.putInt(EXTRA_TRANSACTION_ID, -1);
            extras.putString(EXTRA_TYPE, HomeRepository.TYPE_EXPENSE);
            openActivityIfExists("TransactionEditActivity", extras);
        });
        view.findViewById(R.id.optQuickBudgetDay).setOnClickListener(v -> {
            sheet.dismiss();
            openBudgetEdit(BudgetRepository.currentDay());
        });
        view.findViewById(R.id.optQuickBudgetMonth).setOnClickListener(v -> {
            sheet.dismiss();
            openBudgetEdit(BudgetRepository.currentMonth());
        });
        view.findViewById(R.id.optQuickBudgetYear).setOnClickListener(v -> {
            sheet.dismiss();
            openBudgetEdit(BudgetRepository.currentYear());
        });
        view.findViewById(R.id.optQuickRecurring).setOnClickListener(v -> {
            sheet.dismiss();
            startActivity(new Intent(this, RecurringActivity.class));
        });
        view.findViewById(R.id.optQuickCurrency).setOnClickListener(v -> {
            sheet.dismiss();
            startActivity(new Intent(this, CurrencyConverterActivity.class));
        });

        sheet.setContentView(view);
        sheet.show();
    }

    private void openBudgetEdit(String periodKey) {
        Intent intent = new Intent(this, BudgetEditActivity.class);
        intent.putExtra(BudgetActivity.EXTRA_BUDGET_ID, -1);
        intent.putExtra(BudgetActivity.EXTRA_MONTH, periodKey);
        startActivity(intent);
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

        // 3. Trạng thái ngân sách & cảnh báo vượt chi tháng hiện tại
        renderHomeBudget(userId, HomeRepository.currentYearMonth());

        // 4. 5 giao dịch gần nhất
        List<HomeRepository.RecentTransaction> recent =
                repository.getRecentTransactions(userId, RECENT_LIMIT);
        transactionAdapter.submitList(recent);
        boolean empty = recent.isEmpty();
        rvRecentTransactions.setVisibility(empty ? View.GONE : View.VISIBLE);
        cardEmptyTransactions.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void renderHomeBudget(int userId, String ym) {
        BudgetRepository budgetRepo = new BudgetRepository(this);
        String todayKey = BudgetRepository.currentDay();
        String yearKey = BudgetRepository.currentYear();

        List<Budget> dayBudgets = budgetRepo.getByMonth(userId, todayKey);
        List<Budget> monthBudgets = budgetRepo.getByMonth(userId, ym);
        List<Budget> yearBudgets = budgetRepo.getByMonth(userId, yearKey);

        List<Budget> primaryList = !monthBudgets.isEmpty() ? monthBudgets
                : (!dayBudgets.isEmpty() ? dayBudgets : yearBudgets);
        homeBudgetTargetPeriod = !monthBudgets.isEmpty() ? ym
                : (!dayBudgets.isEmpty() ? todayKey : yearKey);

        if (primaryList.isEmpty()) {
            layoutHomeBudgetProgress.setVisibility(View.GONE);
            tvHomeBudgetEmpty.setVisibility(View.VISIBLE);
            tvHomeBudgetBadge.setText(R.string.home_budget_badge_none);
            tvHomeBudgetBadge.setTextColor(ContextCompat.getColor(this, R.color.primary_300));
            tvHomeBudgetBadge.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primary_25)));
            return;
        }

        layoutHomeBudgetProgress.setVisibility(View.VISIBLE);
        tvHomeBudgetEmpty.setVisibility(View.GONE);

        long totalSpent = 0L;
        long totalLimit = 0L;
        for (Budget b : primaryList) {
            totalSpent += b.spentAmount;
            totalLimit += b.limitAmount;
        }

        List<String> overList = new ArrayList<>();
        List<String> warnList = new ArrayList<>();
        String firstAlertPeriod = null;
        firstAlertPeriod = collectBudgetAlerts(dayBudgets, "Ngày", todayKey, overList, warnList, firstAlertPeriod);
        firstAlertPeriod = collectBudgetAlerts(monthBudgets, "Tháng", ym, overList, warnList, firstAlertPeriod);
        firstAlertPeriod = collectBudgetAlerts(yearBudgets, "Năm", yearKey, overList, warnList, firstAlertPeriod);
        if (firstAlertPeriod != null) homeBudgetTargetPeriod = firstAlertPeriod;

        int percent = totalLimit > 0
                ? (int) Math.min(999, Math.round((totalSpent * 100.0) / totalLimit))
                : 0;
        tvHomeBudgetSpent.setText(getString(
                R.string.home_budget_spent_format, Money.format(totalSpent), Money.format(totalLimit)));
        tvHomeBudgetPercent.setText(percent + "%");
        progressHomeBudget.setProgress(Math.min(100, percent));

        boolean isOver = !overList.isEmpty() || totalSpent >= totalLimit;
        boolean isWarn = !isOver && (!warnList.isEmpty() || percent >= 80);

        int accentRes = isOver ? R.color.error_300 : (isWarn ? R.color.warning_300 : R.color.success_300);
        int bgRes = isOver ? R.color.error_25 : (isWarn ? R.color.warning_25 : R.color.success_25);
        int badgeTextRes = isOver ? R.string.home_budget_badge_over
                : (isWarn ? R.string.home_budget_badge_warn : R.string.home_budget_badge_safe);

        int accentColor = ContextCompat.getColor(this, accentRes);
        int bgColor = ContextCompat.getColor(this, bgRes);
        progressHomeBudget.setIndicatorColor(isOver || isWarn
                ? accentColor : ContextCompat.getColor(this, R.color.primary_300));
        tvHomeBudgetPercent.setTextColor(accentColor);
        tvHomeBudgetBadge.setText(badgeTextRes);
        tvHomeBudgetBadge.setTextColor(accentColor);
        tvHomeBudgetBadge.setBackgroundTintList(ColorStateList.valueOf(bgColor));

        if (!overList.isEmpty()) {
            tvHomeBudgetAlert.setVisibility(View.VISIBLE);
            tvHomeBudgetAlert.setText(getString(
                    R.string.home_budget_over_list_format, String.join(", ", overList)));
            tvHomeBudgetAlert.setTextColor(ContextCompat.getColor(this, R.color.error_300));
            tvHomeBudgetAlert.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.error_25)));
        } else if (!warnList.isEmpty()) {
            tvHomeBudgetAlert.setVisibility(View.VISIBLE);
            tvHomeBudgetAlert.setText(getString(
                    R.string.home_budget_warn_list_format, String.join(", ", warnList)));
            tvHomeBudgetAlert.setTextColor(ContextCompat.getColor(this, R.color.warning_300));
            tvHomeBudgetAlert.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(this, R.color.warning_25)));
        } else {
            tvHomeBudgetAlert.setVisibility(View.GONE);
        }
    }

    private String collectBudgetAlerts(List<Budget> list, String tag, String periodKey,
                                       List<String> overList, List<String> warnList, String currentTarget) {
        String target = currentTarget;
        for (Budget b : list) {
            if (b.isOverLimit()) {
                overList.add(b.categoryName + " [" + tag + "] (+" + Money.format(b.spentAmount - b.limitAmount) + ")");
                if (target == null) target = periodKey;
            } else if (b.isWarning()) {
                warnList.add(b.categoryName + " [" + tag + "] (" + b.getPercent() + "%)");
                if (target == null) target = periodKey;
            }
        }
        return target;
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
