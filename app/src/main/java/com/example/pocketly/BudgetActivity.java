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
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.List;

/** Quản lý ngân sách theo danh mục theo tháng (H4). */
public class BudgetActivity extends AppCompatActivity {

    public static final String EXTRA_BUDGET_ID = "budget_id";
    public static final String EXTRA_MONTH = "month";

    private BudgetRepository repository;
    private BudgetAdapter adapter;
    private String currentMonth;

    private TextView tvMonth;
    private TextView tvTotalSpent;
    private LinearProgressIndicator progressTotal;
    private TextView tvTotalStatus;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);

        repository = new BudgetRepository(this);
        String extraMonth = getIntent().getStringExtra(EXTRA_MONTH);
        currentMonth = (extraMonth != null && extraMonth.length() >= 7)
                ? extraMonth.substring(0, 7)
                : BudgetRepository.currentMonth();

        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnPrevMonth = findViewById(R.id.btnPrevMonth);
        ImageButton btnNextMonth = findViewById(R.id.btnNextMonth);
        tvMonth = findViewById(R.id.tvMonth);
        tvTotalSpent = findViewById(R.id.tvTotalSpent);
        progressTotal = findViewById(R.id.progressTotal);
        tvTotalStatus = findViewById(R.id.tvTotalStatus);
        RecyclerView rvBudgets = findViewById(R.id.rvBudgets);
        tvEmpty = findViewById(R.id.tvEmpty);
        Button btnAddBudget = findViewById(R.id.btnAddBudget);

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
            currentMonth = BudgetRepository.shiftMonth(currentMonth, -1);
            loadBudgets();
        });
        btnNextMonth.setOnClickListener(v -> {
            currentMonth = BudgetRepository.shiftMonth(currentMonth, 1);
            loadBudgets();
        });
        btnAddBudget.setOnClickListener(v -> openEdit(-1));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadBudgets();
    }

    private void loadBudgets() {
        int userId = CategoryRepository.resolveUserId(this);
        tvMonth.setText(BudgetRepository.formatMonthLabel(currentMonth));

        List<Budget> list = repository.getByMonth(userId, currentMonth);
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
            tvTotalStatus.setText(R.string.budget_total_empty);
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
        intent.putExtra(EXTRA_MONTH, currentMonth);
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
