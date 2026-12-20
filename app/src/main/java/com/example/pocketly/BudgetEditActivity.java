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

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Đặt hoặc sửa hạn mức ngân sách theo danh mục và tháng (H4). */
public class BudgetEditActivity extends AppCompatActivity {

    private BudgetRepository budgetRepository;
    private int userId;
    private int budgetId = -1;
    private int selectedCategoryId = -1;
    private String selectedPeriod;
    private int periodMode;

    private TextView tvMonth;
    private ChipGroup chipGroupCategory;
    private TextView tvCategoryError;
    private TextInputLayout tilLimit;
    private TextInputEditText edtLimit;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget_edit);

        budgetRepository = new BudgetRepository(this);
        userId = CategoryRepository.resolveUserId(this);
        budgetId = getIntent().getIntExtra(BudgetActivity.EXTRA_BUDGET_ID, -1);

        String extraPeriod = getIntent().getStringExtra(BudgetActivity.EXTRA_MONTH);
        selectedPeriod = (extraPeriod != null && extraPeriod.length() >= 4)
                ? extraPeriod
                : BudgetRepository.currentMonth();
        periodMode = BudgetRepository.detectPeriodMode(selectedPeriod);

        ImageButton btnBack = findViewById(R.id.btnBack);
        TextView tvTitle = findViewById(R.id.tvTitle);
        ChipGroup chipGroupPeriod = findViewById(R.id.chipGroupBudgetPeriod);
        ImageButton btnPrevMonth = findViewById(R.id.btnPrevMonth);
        ImageButton btnNextMonth = findViewById(R.id.btnNextMonth);
        tvMonth = findViewById(R.id.tvMonth);
        chipGroupCategory = findViewById(R.id.chipGroupCategory);
        tvCategoryError = findViewById(R.id.tvCategoryError);
        tilLimit = findViewById(R.id.tilLimit);
        edtLimit = findViewById(R.id.edtLimit);
        Button btnSave = findViewById(R.id.btnSave);
        Button btnDeleteBudget = findViewById(R.id.btnDeleteBudget);

        if (budgetId != -1) {
            Budget existing = budgetRepository.getById(budgetId, userId);
            if (existing == null) {
                finish();
                return;
            }
            tvTitle.setText(R.string.budget_edit);
            selectedPeriod = existing.month;
            periodMode = BudgetRepository.detectPeriodMode(selectedPeriod);
            selectedCategoryId = existing.categoryId;
            edtLimit.setText(String.valueOf(existing.limitAmount));
            btnDeleteBudget.setVisibility(View.VISIBLE);
        }

        chipGroupPeriod.check(periodMode == BudgetRepository.PERIOD_DAY ? R.id.chipBudgetDay
                : (periodMode == BudgetRepository.PERIOD_YEAR ? R.id.chipBudgetYear : R.id.chipBudgetMonth));
        chipGroupPeriod.setOnCheckedStateChangeListener((group, checkedIds) -> {
            int nextMode = checkedIds.contains(R.id.chipBudgetDay) ? BudgetRepository.PERIOD_DAY
                    : (checkedIds.contains(R.id.chipBudgetYear)
                    ? BudgetRepository.PERIOD_YEAR : BudgetRepository.PERIOD_MONTH);
            if (nextMode != periodMode) {
                periodMode = nextMode;
                selectedPeriod = BudgetRepository.currentPeriod(periodMode);
                tvMonth.setText(BudgetRepository.formatPeriodLabel(selectedPeriod));
                tvCategoryError.setVisibility(View.GONE);
            }
        });

        tvMonth.setText(BudgetRepository.formatPeriodLabel(selectedPeriod));

        btnPrevMonth.setOnClickListener(v -> {
            selectedPeriod = BudgetRepository.shiftPeriod(selectedPeriod, -1);
            tvMonth.setText(BudgetRepository.formatPeriodLabel(selectedPeriod));
            tvCategoryError.setVisibility(View.GONE);
        });
        btnNextMonth.setOnClickListener(v -> {
            selectedPeriod = BudgetRepository.shiftPeriod(selectedPeriod, 1);
            tvMonth.setText(BudgetRepository.formatPeriodLabel(selectedPeriod));
            tvCategoryError.setVisibility(View.GONE);
        });
        tvMonth.setOnClickListener(v -> {
            if (periodMode == BudgetRepository.PERIOD_DAY) pickDay();
        });

        loadExpenseCategories();

        edtLimit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tilLimit.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnBack.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> save());
        btnDeleteBudget.setOnClickListener(v -> confirmDelete());
    }

    private void pickDay() {
        Calendar cal = Calendar.getInstance();
        if (selectedPeriod != null && selectedPeriod.length() >= 10) {
            try {
                cal.set(Integer.parseInt(selectedPeriod.substring(0, 4)),
                        Integer.parseInt(selectedPeriod.substring(5, 7)) - 1,
                        Integer.parseInt(selectedPeriod.substring(8, 10)));
            } catch (Exception ignored) {
            }
        }
        new DatePickerDialog(this, (view, y, m, d) -> {
            selectedPeriod = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
            tvMonth.setText(BudgetRepository.formatPeriodLabel(selectedPeriod));
            tvCategoryError.setVisibility(View.GONE);
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void loadExpenseCategories() {
        List<Category> categories = new CategoryRepository(this)
                .getByType(userId, Category.TYPE_EXPENSE);
        chipGroupCategory.removeAllViews();

        if (selectedCategoryId == -1 && !categories.isEmpty()) {
            selectedCategoryId = categories.get(0).id;
        }

        for (Category cat : categories) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setTag(cat.id);
            chip.setText(cat.name);
            chip.setCheckable(true);
            chip.setChipIconResource(CategoryRepository.getIconResId(cat.icon));
            chip.setChipIconTint(ColorStateList.valueOf(CategoryRepository.parseColor(cat.color)));
            chip.setChipIconVisible(true);
            chipGroupCategory.addView(chip);
            if (cat.id == selectedCategoryId) {
                chip.setChecked(true);
            }
        }

        chipGroupCategory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            selectedCategoryId = checkedIds.isEmpty() ? -1
                    : (int) group.findViewById(checkedIds.get(0)).getTag();
            tvCategoryError.setVisibility(View.GONE);
        });
    }

    private void save() {
        if (selectedCategoryId == -1) {
            tvCategoryError.setText(R.string.budget_error_no_category);
            tvCategoryError.setVisibility(View.VISIBLE);
            return;
        }
        if (budgetRepository.exists(userId, selectedCategoryId, selectedPeriod, budgetId)) {
            tvCategoryError.setText(R.string.budget_error_duplicate_period);
            tvCategoryError.setVisibility(View.VISIBLE);
            return;
        }

        String rawLimit = edtLimit.getText() != null ? edtLimit.getText().toString().trim() : "";
        if (rawLimit.isEmpty()) {
            tilLimit.setError(getString(R.string.budget_error_empty_limit));
            edtLimit.requestFocus();
            return;
        }
        long limit = TransactionRepository.parseAmount(rawLimit);
        if (limit <= 0) {
            tilLimit.setError(getString(R.string.budget_error_invalid_limit));
            edtLimit.requestFocus();
            return;
        }

        if (budgetId == -1) {
            budgetRepository.insert(userId, selectedCategoryId, selectedPeriod, limit);
        } else {
            budgetRepository.update(budgetId, userId, selectedCategoryId, selectedPeriod, limit);
        }

        BudgetAlert.checkBudget(this, userId, selectedCategoryId, selectedPeriod);
        Toast.makeText(this, R.string.budget_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.budget_delete)
                .setMessage(R.string.budget_delete_confirm_simple)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.pin_delete, (dialog, which) -> {
                    budgetRepository.delete(budgetId, userId);
                    Toast.makeText(this, R.string.budget_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .show();
    }
}
