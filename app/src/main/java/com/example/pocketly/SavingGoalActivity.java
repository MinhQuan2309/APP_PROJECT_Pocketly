package com.example.pocketly;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/** Quản lý mục tiêu tiết kiệm: tạo/sửa/xoá, nạp thêm tiền, tính mức để dành mỗi tháng (P5). */
public class SavingGoalActivity extends AppCompatActivity {

    private SavingGoalRepository repository;
    private SavingGoalAdapter adapter;

    private TextView tvTotalSaved;
    private TextView tvTotalTarget;
    private RecyclerView rvSavingGoals;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_saving_goal);

        repository = new SavingGoalRepository(this);

        ImageButton btnBack = findViewById(R.id.btnBack);
        tvTotalSaved = findViewById(R.id.tvTotalSaved);
        tvTotalTarget = findViewById(R.id.tvTotalTarget);
        rvSavingGoals = findViewById(R.id.rvSavingGoals);
        tvEmpty = findViewById(R.id.tvEmpty);
        Button btnAddGoal = findViewById(R.id.btnAddGoal);

        adapter = new SavingGoalAdapter(new SavingGoalAdapter.Listener() {
            @Override
            public void onDeposit(SavingGoal goal) {
                showDepositDialog(goal);
            }

            @Override
            public void onEdit(SavingGoal goal) {
                showGoalDialog(goal);
            }

            @Override
            public void onDelete(SavingGoal goal) {
                confirmDelete(goal);
            }
        });

        rvSavingGoals.setLayoutManager(new LinearLayoutManager(this));
        rvSavingGoals.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());
        btnAddGoal.setOnClickListener(v -> showGoalDialog(null));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadGoals();
    }

    private void loadGoals() {
        int userId = CategoryRepository.resolveUserId(this);
        List<SavingGoal> goals = repository.getAll(userId);
        adapter.submitList(goals);

        long totalSaved = 0L;
        long totalTarget = 0L;
        for (SavingGoal g : goals) {
            totalSaved += g.savedAmount;
            totalTarget += g.targetAmount;
        }
        int overallPct = totalTarget > 0
                ? (int) Math.min(100L, Math.round(totalSaved * 100.0 / totalTarget))
                : 0;

        tvTotalSaved.setText(Money.format(totalSaved));
        tvTotalTarget.setText(getString(
                R.string.saving_total_sub_format, Money.format(totalTarget), overallPct));

        boolean empty = goals.isEmpty();
        rvSavingGoals.setVisibility(empty ? View.GONE : View.VISIBLE);
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void showGoalDialog(SavingGoal existing) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_saving_goal, null);
        TextInputLayout tilName = view.findViewById(R.id.tilGoalName);
        TextInputEditText etName = view.findViewById(R.id.etGoalName);
        TextInputLayout tilTarget = view.findViewById(R.id.tilGoalTarget);
        TextInputEditText etTarget = view.findViewById(R.id.etGoalTarget);
        TextInputLayout tilSaved = view.findViewById(R.id.tilGoalSaved);
        TextInputEditText etSaved = view.findViewById(R.id.etGoalSaved);
        TextInputLayout tilDeadline = view.findViewById(R.id.tilGoalDeadline);
        TextInputEditText etDeadline = view.findViewById(R.id.etGoalDeadline);

        String defaultDeadline = LocalDate.now().plusMonths(6).toString();
        if (existing != null) {
            etName.setText(existing.name);
            etTarget.setText(String.valueOf(existing.targetAmount));
            etSaved.setText(String.valueOf(existing.savedAmount));
            etDeadline.setText(existing.deadline != null && !existing.deadline.isEmpty()
                    ? existing.deadline : defaultDeadline);
        } else {
            etDeadline.setText(defaultDeadline);
        }

        etDeadline.setOnClickListener(v -> {
            LocalDate init = parseDateOrDefault(textOf(etDeadline), LocalDate.now().plusMonths(6));
            DatePickerDialog picker = new DatePickerDialog(
                    this,
                    (dp, y, m, d) -> etDeadline.setText(
                            String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)),
                    init.getYear(),
                    init.getMonthValue() - 1,
                    init.getDayOfMonth()
            );
            picker.show();
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? R.string.saving_add : R.string.saving_edit)
                .setView(view)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.saving_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnSave.setOnClickListener(v -> {
                tilName.setError(null);
                tilTarget.setError(null);
                tilSaved.setError(null);
                tilDeadline.setError(null);

                String name = textOf(etName).trim();
                String targetRaw = textOf(etTarget);
                String savedRaw = textOf(etSaved).trim();
                String deadline = textOf(etDeadline).trim();

                boolean valid = true;
                if (name.isEmpty()) {
                    tilName.setError(getString(R.string.saving_error_name));
                    valid = false;
                }

                long target = SavingGoalRepository.parseNonNegativeAmount(targetRaw);
                if (target <= 0) {
                    tilTarget.setError(getString(R.string.saving_error_target));
                    valid = false;
                }

                long saved = 0L;
                if (!savedRaw.isEmpty()) {
                    saved = SavingGoalRepository.parseNonNegativeAmount(savedRaw);
                    if (saved < 0) {
                        tilSaved.setError(getString(R.string.saving_error_saved_negative));
                        valid = false;
                    }
                }

                if (deadline.isEmpty()) {
                    tilDeadline.setError(getString(R.string.saving_error_deadline));
                    valid = false;
                }

                if (!valid) return;

                int userId = CategoryRepository.resolveUserId(this);
                if (existing == null) {
                    repository.insert(new SavingGoal(0, userId, name, target, saved, deadline));
                } else {
                    existing.name = name;
                    existing.targetAmount = target;
                    existing.savedAmount = saved;
                    existing.deadline = deadline;
                    repository.update(existing);
                }

                Toast.makeText(this, R.string.saving_saved, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                loadGoals();
            });
        });

        dialog.show();
    }

    private void showDepositDialog(SavingGoal goal) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_saving_deposit, null);
        TextInputLayout tilAmount = view.findViewById(R.id.tilDepositAmount);
        TextInputEditText etAmount = view.findViewById(R.id.etDepositAmount);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.saving_deposit_title, goal.name))
                .setView(view)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.saving_deposit, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button btnOk = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnOk.setOnClickListener(v -> {
                tilAmount.setError(null);
                long amount = SavingGoalRepository.parseNonNegativeAmount(textOf(etAmount));
                if (amount <= 0) {
                    tilAmount.setError(getString(R.string.saving_error_deposit));
                    return;
                }

                int userId = CategoryRepository.resolveUserId(this);
                repository.addDeposit(goal.id, userId, amount);
                Toast.makeText(this,
                        getString(R.string.saving_deposit_done, Money.format(amount)),
                        Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                loadGoals();
            });
        });

        dialog.show();
    }

    private void confirmDelete(SavingGoal goal) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.saving_delete)
                .setMessage(getString(R.string.saving_delete_confirm, goal.name))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.pin_delete, (dialog, which) -> {
                    int userId = CategoryRepository.resolveUserId(this);
                    repository.delete(goal.id, userId);
                    Toast.makeText(this, R.string.saving_deleted, Toast.LENGTH_SHORT).show();
                    loadGoals();
                })
                .show();
    }

    private static String textOf(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString();
    }

    private static LocalDate parseDateOrDefault(String raw, LocalDate fallback) {
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            return fallback;
        }
    }
}
