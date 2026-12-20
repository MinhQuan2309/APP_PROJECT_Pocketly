package com.example.pocketly;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Quản lý ngân sách theo danh mục theo tháng (H4). */
public class BudgetActivity extends AppCompatActivity {

    public static final String EXTRA_BUDGET_ID = "budget_id";
    public static final String EXTRA_MONTH = "month";

    private BudgetRepository repository;
    private BudgetAdapter adapter;
    private String currentPeriod;
    private int periodMode;

    private TextView tvMonth;
    private TextView tvTotalLabel;
    private TextView tvTotalSpent;
    private LinearProgressIndicator progressTotal;
    private TextView tvTotalStatus;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);

        repository = new BudgetRepository(this);
        String extraPeriod = getIntent().getStringExtra(EXTRA_MONTH);
        currentPeriod = (extraPeriod != null && extraPeriod.length() >= 4)
                ? extraPeriod
                : BudgetRepository.currentMonth();
        periodMode = BudgetRepository.detectPeriodMode(currentPeriod);

        ImageButton btnBack = findViewById(R.id.btnBack);
        ChipGroup chipGroupPeriod = findViewById(R.id.chipGroupBudgetPeriod);
        ImageButton btnPrevMonth = findViewById(R.id.btnPrevMonth);
        ImageButton btnNextMonth = findViewById(R.id.btnNextMonth);
        tvMonth = findViewById(R.id.tvMonth);
        tvTotalLabel = findViewById(R.id.tvTotalLabel);
        tvTotalSpent = findViewById(R.id.tvTotalSpent);
        progressTotal = findViewById(R.id.progressTotal);
        tvTotalStatus = findViewById(R.id.tvTotalStatus);
        RecyclerView rvBudgets = findViewById(R.id.rvBudgets);
        tvEmpty = findViewById(R.id.tvEmpty);
        Button btnAddBudget = findViewById(R.id.btnAddBudget);

        chipGroupPeriod.check(periodMode == BudgetRepository.PERIOD_DAY ? R.id.chipBudgetDay
                : (periodMode == BudgetRepository.PERIOD_YEAR ? R.id.chipBudgetYear : R.id.chipBudgetMonth));
        chipGroupPeriod.setOnCheckedStateChangeListener((group, checkedIds) -> {
            int nextMode = checkedIds.contains(R.id.chipBudgetDay) ? BudgetRepository.PERIOD_DAY
                    : (checkedIds.contains(R.id.chipBudgetYear)
                    ? BudgetRepository.PERIOD_YEAR : BudgetRepository.PERIOD_MONTH);
            if (nextMode != periodMode) {
                periodMode = nextMode;
                currentPeriod = BudgetRepository.currentPeriod(periodMode);
                loadBudgets();
            }
        });

        adapter = new BudgetAdapter(new BudgetAdapter.Listener() {
            @Override
            public void onEdit(Budget budget) {
                openEdit(budget.id);
            }

            @Override
            public void onDelete(Budget budget) {
                confirmDelete(budget);
            }
        });

        rvBudgets.setLayoutManager(new LinearLayoutManager(this));
        rvBudgets.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());
        btnPrevMonth.setOnClickListener(v -> {
            currentPeriod = BudgetRepository.shiftPeriod(currentPeriod, -1);
            loadBudgets();
        });
        btnNextMonth.setOnClickListener(v -> {
            currentPeriod = BudgetRepository.shiftPeriod(currentPeriod, 1);
            loadBudgets();
        });
        tvMonth.setOnClickListener(v -> {
            if (periodMode == BudgetRepository.PERIOD_DAY) pickDay();
        });
        btnAddBudget.setOnClickListener(v -> openEdit(-1));
    }

    private void pickDay() {
        Calendar cal = Calendar.getInstance();
        if (currentPeriod != null && currentPeriod.length() >= 10) {
            try {
                cal.set(Integer.parseInt(currentPeriod.substring(0, 4)),
                        Integer.parseInt(currentPeriod.substring(5, 7)) - 1,
                        Integer.parseInt(currentPeriod.substring(8, 10)));
            } catch (Exception ignored) {
            }
        }
        new DatePickerDialog(this, (view, y, m, d) -> {
            currentPeriod = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
            loadBudgets();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadBudgets();
    }

    private void loadBudgets() {
        int userId = CategoryRepository.resolveUserId(this);
        tvMonth.setText(BudgetRepository.formatPeriodLabel(currentPeriod));
        tvTotalLabel.setText(periodMode == BudgetRepository.PERIOD_DAY
                ? R.string.budget_total_label_day
                : (periodMode == BudgetRepository.PERIOD_YEAR
                ? R.string.budget_total_label_year : R.string.budget_total_label));

        List<Budget> list = repository.getByMonth(userId, currentPeriod);
        adapter.submitList(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);

        long totalSpent = 0L;
        long totalLimit = 0L;
        for (Budget b : list) {
            totalSpent += b.spentAmount;
            totalLimit += b.limitAmount;
        }

        tvTotalSpent.setText(Money.format(totalSpent) + " / " + Money.format(totalLimit));
        if (totalLimit <= 0) {
            progressTotal.setProgress(0);
            progressTotal.setIndicatorColor(ContextCompat.getColor(this, R.color.white));
            tvTotalStatus.setText(R.string.budget_total_empty_period);
        } else {
            int percent = (int) Math.min(999, Math.round((totalSpent * 100.0) / totalLimit));
            progressTotal.setProgress(Math.min(100, percent));

            int indicatorRes = R.color.white;
            if (totalSpent >= totalLimit) {
                indicatorRes = R.color.error_300;
            } else if (((double) totalSpent / totalLimit) >= 0.8) {
                indicatorRes = R.color.warning_300;
            }
            progressTotal.setIndicatorColor(ContextCompat.getColor(this, indicatorRes));

            long remaining = totalLimit - totalSpent;
            if (remaining < 0) {
                tvTotalStatus.setText(getString(
                        R.string.budget_total_over_format, percent, Money.format(-remaining)));
            } else {
                tvTotalStatus.setText(getString(
                        R.string.budget_total_remaining_format, percent, Money.format(remaining)));
            }
        }
    }

    private void openEdit(int budgetId) {
        Intent intent = new Intent(this, BudgetEditActivity.class);
        intent.putExtra(EXTRA_BUDGET_ID, budgetId);
        intent.putExtra(EXTRA_MONTH, currentPeriod);
        startActivity(intent);
    }

    private void confirmDelete(Budget budget) {
        int userId = CategoryRepository.resolveUserId(this);
        new AlertDialog.Builder(this)
                .setTitle(R.string.budget_delete)
                .setMessage(getString(R.string.budget_delete_confirm, budget.categoryName))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.pin_delete, (dialog, which) -> {
                    repository.delete(budget.id, userId);
                    Toast.makeText(this, R.string.budget_deleted, Toast.LENGTH_SHORT).show();
                    loadBudgets();
                })
                .show();
    }
}
