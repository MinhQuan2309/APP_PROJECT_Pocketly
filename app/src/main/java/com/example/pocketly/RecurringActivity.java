package com.example.pocketly;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;
import java.util.Locale;

/**
 * Giao dịch định kỳ (T6, Thiện phụ trách): xem, thêm, sửa, xoá lịch.
 * Giao dịch đến hạn được tự tạo bởi RecurringRepository.generateDue(...).
 */
public class RecurringActivity extends AppCompatActivity {

    private static class FixedPreset {
        final int labelRes;
        final String type;
        final int defaultDay;
        final int iconRes;
        final String[] categoryKeywords;

        FixedPreset(int labelRes, String type, int defaultDay, int iconRes, String... categoryKeywords) {
            this.labelRes = labelRes;
            this.type = type;
            this.defaultDay = defaultDay;
            this.iconRes = iconRes;
            this.categoryKeywords = categoryKeywords;
        }
    }

    private static final FixedPreset[] PRESETS = {
            new FixedPreset(R.string.recurring_preset_rent, Transaction.TYPE_EXPENSE, 5,
                    R.drawable.ic_cat_home, "nhà", "hoá đơn", "hóa đơn"),
            new FixedPreset(R.string.recurring_preset_utilities, Transaction.TYPE_EXPENSE, 10,
                    R.drawable.ic_cat_bills, "hoá đơn", "hóa đơn", "điện"),
            new FixedPreset(R.string.recurring_preset_internet, Transaction.TYPE_EXPENSE, 1,
                    R.drawable.ic_cat_bills, "hoá đơn", "hóa đơn", "mạng"),
            new FixedPreset(R.string.recurring_preset_tuition, Transaction.TYPE_EXPENSE, 15,
                    R.drawable.ic_cat_education, "giáo dục", "học"),
            new FixedPreset(R.string.recurring_preset_commute, Transaction.TYPE_EXPENSE, 1,
                    R.drawable.ic_cat_transport, "di chuyển", "xe"),
            new FixedPreset(R.string.recurring_preset_food, Transaction.TYPE_EXPENSE, 1,
                    R.drawable.ic_cat_food, "ăn uống", "ăn"),
            new FixedPreset(R.string.recurring_preset_service, Transaction.TYPE_EXPENSE, 1,
                    R.drawable.ic_cat_entertainment, "giải trí", "sức khoẻ", "dịch vụ"),
            new FixedPreset(R.string.recurring_preset_salary, Transaction.TYPE_INCOME, 5,
                    R.drawable.ic_cat_salary, "lương", "thưởng")
    };

    private RecurringRepository repository;
    private int userId;
    private RecurringAdapter adapter;
    private TextView tvEmpty;
    private TextView tvExpenseTotal;
    private TextView tvIncomeTotal;
    private ChipGroup chipGroupPresets;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recurring);

        repository = new RecurringRepository(this);
        userId = CategoryRepository.resolveUserId(this);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvExpenseTotal = findViewById(R.id.tvRecurringExpenseTotal);
        tvIncomeTotal = findViewById(R.id.tvRecurringIncomeTotal);
        chipGroupPresets = findViewById(R.id.chipGroupPresets);

        // Danh sách: bấm vào một lịch để sửa
        RecyclerView rv = findViewById(R.id.rvRecurring);
        adapter = new RecurringAdapter(item -> showEditDialog(item, null));
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAdd).setOnClickListener(v -> showEditDialog(null, null));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadList();
    }

    /** Tạo giao dịch đến hạn (nếu có) rồi tải lại danh sách lịch. */
    private void loadList() {
        int created = repository.generateDue(userId);
        if (created > 0) {
            Toast.makeText(this, getString(R.string.recurring_generated, created),
                    Toast.LENGTH_SHORT).show();
        }
        List<RecurringRepository.Recurring> list = repository.getAll(userId);
        adapter.submitList(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);

        long totalExp = 0L;
        long totalInc = 0L;
        for (RecurringRepository.Recurring item : list) {
            if (item.isIncome()) totalInc += item.amount;
            else totalExp += item.amount;
        }
        tvExpenseTotal.setText(totalExp > 0 ? Money.formatSigned(-totalExp) : Money.format(0L));
        tvIncomeTotal.setText(totalInc > 0 ? Money.formatSigned(totalInc) : Money.format(0L));

        renderPresetChips(list);
    }

    /** Tạo hàng chip mẫu khoản cố định có sẵn; khoản đã tạo hiện dấu tích và bấm để sửa nhanh. */
    private void renderPresetChips(List<RecurringRepository.Recurring> existing) {
        chipGroupPresets.removeAllViews();
        int primary = ContextCompat.getColor(this, R.color.primary_300);
        int success = ContextCompat.getColor(this, R.color.success_300);

        for (FixedPreset preset : PRESETS) {
            String label = getString(preset.labelRes);
            RecurringRepository.Recurring matched = findMatchingRecurring(existing, label);

            Chip chip = new Chip(this);
            chip.setText(label);
            chip.setCheckable(false);
            chip.setChipIconResource(matched != null ? R.drawable.ic_check : preset.iconRes);
            chip.setChipIconTint(ColorStateList.valueOf(matched != null ? success : primary));
            chip.setChipIconVisible(true);
            chip.setOnClickListener(v -> {
                if (matched != null) {
                    showEditDialog(matched, null);
                } else {
                    showEditDialog(null, preset);
                }
            });
            chipGroupPresets.addView(chip);
        }
    }

    private static RecurringRepository.Recurring findMatchingRecurring(
            List<RecurringRepository.Recurring> list, String presetLabel) {
        String target = presetLabel.toLowerCase(Locale.ROOT);
        for (RecurringRepository.Recurring item : list) {
            if (item.note != null && item.note.trim().toLowerCase(Locale.ROOT).equals(target)) {
                return item;
            }
        }
        return null;
    }

    private int findCategoryIdForPreset(FixedPreset preset) {
        List<Category> categories = new CategoryRepository(this).getByType(userId, preset.type);
        for (String kw : preset.categoryKeywords) {
            for (Category c : categories) {
                if (c.name != null && c.name.toLowerCase(Locale.ROOT).contains(kw)) {
                    return c.id;
                }
            }
        }
        return categories.isEmpty() ? -1 : categories.get(0).id;
    }

    /** Hộp thoại thêm (item = null, có thể điền sẵn từ preset) hoặc sửa một lịch định kỳ. */
    private void showEditDialog(RecurringRepository.Recurring item, FixedPreset preset) {
        View view = getLayoutInflater().inflate(R.layout.dialog_recurring, null);
        ChipGroup chipGroupType = view.findViewById(R.id.chipGroupType);
        ChipGroup chipGroupCategory = view.findViewById(R.id.chipGroupCategory);
        ChipGroup chipGroupWallet = view.findViewById(R.id.chipGroupWallet);
        TextInputLayout tilAmount = view.findViewById(R.id.tilAmount);
        TextInputLayout tilDay = view.findViewById(R.id.tilDay);
        TextInputEditText edtAmount = view.findViewById(R.id.edtAmount);
        TextInputEditText edtDay = view.findViewById(R.id.edtDay);
        TextInputEditText edtNote = view.findViewById(R.id.edtNote);
        TextView tvError = view.findViewById(R.id.tvError);

        // Bản ghi đang sửa (thêm mới thì tạo bản trống, hoặc đổ sẵn từ mẫu cố định)
        RecurringRepository.Recurring r = item != null ? item : new RecurringRepository.Recurring();
        r.userId = userId;

        if (item != null) {
            edtAmount.setText(String.valueOf(item.amount));
            edtDay.setText(String.valueOf(item.dayOfMonth));
            edtNote.setText(item.note);
            if (item.isIncome()) chipGroupType.check(R.id.chipIncome);
        } else if (preset != null) {
            r.type = preset.type;
            r.dayOfMonth = preset.defaultDay;
            r.categoryId = findCategoryIdForPreset(preset);
            edtDay.setText(String.valueOf(preset.defaultDay));
            edtNote.setText(getString(preset.labelRes));
            if (Transaction.TYPE_INCOME.equals(preset.type)) {
                chipGroupType.check(R.id.chipIncome);
            }
        }

        // Mảng 1 phần tử để sửa được bên trong lambda
        final String[] type = {r.type};
        final int[] categoryId = {r.categoryId};
        final int[] walletId = {r.walletId};

        fillCategoryChips(chipGroupCategory, type[0], categoryId);
        fillWalletChips(chipGroupWallet, walletId);

        // Đổi thu/chi thì danh mục đổi theo
        chipGroupType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            type[0] = checkedIds.contains(R.id.chipIncome)
                    ? Transaction.TYPE_INCOME : Transaction.TYPE_EXPENSE;
            categoryId[0] = -1;
            fillCategoryChips(chipGroupCategory, type[0], categoryId);
        });

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(item == null ? R.string.recurring_add : R.string.recurring_edit)
                .setView(view)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.tx_save, null); // gắn xử lý sau để không tự đóng khi lỗi
        if (item != null) {
            builder.setNeutralButton(R.string.tx_delete, (d, w) -> confirmDelete(item));
        }
        AlertDialog dialog = builder.create();
        dialog.show();

        // Bấm Lưu: kiểm tra dữ liệu, đúng hết mới lưu và đóng hộp thoại
        Button btnSave = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        btnSave.setOnClickListener(v -> {
            tilAmount.setError(null);
            tilDay.setError(null);
            tvError.setVisibility(View.GONE);

            // Số tiền > 0, chỉ gồm chữ số
            String rawAmount = edtAmount.getText() != null ? edtAmount.getText().toString().trim() : "";
            long amount = TransactionRepository.parseAmount(rawAmount);
            if (rawAmount.isEmpty()) {
                tilAmount.setError(getString(R.string.tx_error_amount_empty));
                return;
            }
            if (amount <= 0) {
                tilAmount.setError(getString(amount == 0
                        ? R.string.tx_error_amount_zero : R.string.tx_error_amount_invalid));
                return;
            }

            // Ngày trong tháng 1 - 31
            String rawDay = edtDay.getText() != null ? edtDay.getText().toString().trim() : "";
            int day = rawDay.matches("^\\d{1,2}$") ? Integer.parseInt(rawDay) : 0;
            if (day < 1 || day > 31) {
                tilDay.setError(getString(R.string.recurring_error_day));
                return;
            }

            // Bắt buộc có danh mục và ví
            if (categoryId[0] == -1) {
                tvError.setText(R.string.tx_error_category);
                tvError.setVisibility(View.VISIBLE);
                return;
            }
            if (walletId[0] == -1) {
                tvError.setText(R.string.tx_error_wallet);
                tvError.setVisibility(View.VISIBLE);
                return;
            }

            r.amount = amount;
            r.dayOfMonth = day;
            r.type = type[0];
            r.categoryId = categoryId[0];
            r.walletId = walletId[0];
            String note = edtNote.getText() != null ? edtNote.getText().toString().trim() : "";
            r.note = note.isEmpty() ? null : note;

            if (item == null) {
                repository.insert(r);
            } else {
                repository.update(r);
            }
            Toast.makeText(this, R.string.recurring_saved, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            loadList();
        });
    }

    /** Chip danh mục theo loại thu/chi, chọn sẵn danh mục cũ hoặc danh mục đầu tiên. */
    private void fillCategoryChips(ChipGroup group, String type, int[] selectedId) {
        List<Category> list = new CategoryRepository(this).getByType(userId, type);
        group.setOnCheckedStateChangeListener(null);
        group.removeAllViews();

        boolean found = false;
        for (Category c : list) {
            if (c.id == selectedId[0]) found = true;
        }
        if (!found) selectedId[0] = list.isEmpty() ? -1 : list.get(0).id;

        for (Category c : list) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setTag(c.id);
            chip.setText(c.name);
            chip.setCheckable(true);
            chip.setChipIconResource(CategoryRepository.getIconResId(c.icon));
            chip.setChipIconTint(ColorStateList.valueOf(CategoryRepository.parseColor(c.color)));
            chip.setChipIconVisible(true);
            group.addView(chip);
            if (c.id == selectedId[0]) chip.setChecked(true);
        }
        group.setOnCheckedStateChangeListener((g, ids) ->
                selectedId[0] = ids.isEmpty() ? -1 : (int) g.findViewById(ids.get(0)).getTag());
    }

    /** Chip ví, chọn sẵn ví cũ hoặc ví đầu tiên. */
    private void fillWalletChips(ChipGroup group, int[] selectedId) {
        List<Wallet> list = new WalletRepository(this).getAll(userId);
        boolean found = false;
        for (Wallet w : list) {
            if (w.id == selectedId[0]) found = true;
        }
        if (!found) selectedId[0] = list.isEmpty() ? -1 : list.get(0).id;

        for (Wallet w : list) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setTag(w.id);
            chip.setText(w.name);
            chip.setCheckable(true);
            group.addView(chip);
            if (w.id == selectedId[0]) chip.setChecked(true);
        }
        group.setOnCheckedStateChangeListener((g, ids) ->
                selectedId[0] = ids.isEmpty() ? -1 : (int) g.findViewById(ids.get(0)).getTag());
    }

    /** Hỏi lại trước khi xoá lịch (giao dịch đã tạo trước đó vẫn giữ). */
    private void confirmDelete(RecurringRepository.Recurring item) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.recurring_delete)
                .setMessage(R.string.recurring_delete_confirm)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.tx_delete, (d, w) -> {
                    repository.delete(item.id, userId);
                    Toast.makeText(this, R.string.recurring_deleted, Toast.LENGTH_SHORT).show();
                    loadList();
                })
                .show();
    }
}
