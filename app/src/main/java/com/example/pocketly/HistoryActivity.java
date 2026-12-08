package com.example.pocketly;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.util.Pair;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Lịch sử giao dịch (T4) + tìm kiếm và bộ lọc (T5), Thiện phụ trách.
 * Danh sách nhóm theo ngày, lọc nhanh theo ví; bảng lọc kết hợp được nhiều điều kiện cùng lúc.
 */
public class HistoryActivity extends AppCompatActivity {

    private TransactionRepository repository;
    private int userId;

    // Bộ lọc đang áp dụng cho danh sách
    private TransactionRepository.Filter filter = new TransactionRepository.Filter();

    private TransactionAdapter adapter;
    private ChipGroup chipGroupWallet;
    private TextView tvSummary;
    private TextView tvEmpty;
    private TextView tvFilterBadge;
    private RecyclerView rvTransactions;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_HISTORY);

        repository = new TransactionRepository(this);
        userId = CategoryRepository.resolveUserId(this);

        chipGroupWallet = findViewById(R.id.chipGroupWallet);
        tvSummary = findViewById(R.id.tvSummary);
        tvEmpty = findViewById(R.id.tvEmpty);
        tvFilterBadge = findViewById(R.id.tvFilterBadge);
        rvTransactions = findViewById(R.id.rvTransactions);

        // Danh sách: bấm một giao dịch thì mở màn Chi tiết (T3)
        adapter = new TransactionAdapter(t -> {
            Intent intent = new Intent(this, TransactionDetailActivity.class);
            intent.putExtra(TransactionEditActivity.EXTRA_TRANSACTION_ID, t.id);
            startActivity(intent);
        });
        rvTransactions.setLayoutManager(new LinearLayoutManager(this));
        rvTransactions.setAdapter(adapter);

        // Ô tìm kiếm: gõ tới đâu lọc tới đó
        EditText edtSearch = findViewById(R.id.edtSearch);
        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter.keyword = s.toString();
                loadTransactions();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Nút mở bảng lọc
        findViewById(R.id.btnFilter).setOnClickListener(v -> showFilterSheet());

        // Nút mở màn Giao dịch định kỳ (T6)
        findViewById(R.id.btnRecurring).setOnClickListener(v ->
                startActivity(new Intent(this, RecurringActivity.class)));

        // Nút thêm giao dịch mới (transaction_id = -1)
        findViewById(R.id.fabAdd).setOnClickListener(v -> {
            Intent intent = new Intent(this, TransactionEditActivity.class);
            intent.putExtra(TransactionEditActivity.EXTRA_TRANSACTION_ID, -1);
            startActivity(intent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Tạo các giao dịch định kỳ đã đến hạn (T6) rồi mới tải danh sách
        new RecurringRepository(this).generateDue(userId);
        loadWalletChips();
        loadTransactions();
    }

    /** Hàng chip "Tất cả ví" + từng ví để lọc nhanh. */
    private void loadWalletChips() {
        List<Wallet> wallets = new WalletRepository(this).getAll(userId);
        chipGroupWallet.setOnCheckedStateChangeListener(null);
        chipGroupWallet.removeAllViews();

        // Ví đang lọc bị xoá thì quay về "Tất cả ví"
        boolean found = false;
        for (Wallet w : wallets) {
            if (w.id == filter.walletId) found = true;
        }
        if (!found) filter.walletId = -1;

        addWalletChip(-1, getString(R.string.tx_all_wallets));
        for (Wallet w : wallets) {
            addWalletChip(w.id, w.name);
        }

        chipGroupWallet.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            filter.walletId = (int) group.findViewById(checkedIds.get(0)).getTag();
            loadTransactions();
        });
    }

    /** Thêm một chip ví, tag là id ví (-1 = tất cả). */
    private void addWalletChip(int walletId, String name) {
        Chip chip = new Chip(this);
        chip.setId(View.generateViewId());
        chip.setTag(walletId);
        chip.setText(name);
        chip.setCheckable(true);
        chipGroupWallet.addView(chip);
        if (walletId == filter.walletId) chip.setChecked(true);
    }

    /** Truy vấn theo bộ lọc hiện tại rồi hiện lên danh sách. */
    private void loadTransactions() {
        List<Transaction> list = repository.search(userId, filter);

        // Chỉ chia nhóm theo ngày khi đang sắp xếp theo ngày
        boolean groupByDay = filter.sort == TransactionRepository.SORT_NEWEST
                || filter.sort == TransactionRepository.SORT_OLDEST;
        adapter.submitList(list, groupByDay);

        // Tóm tắt kết quả
        long income = 0;
        long expense = 0;
        for (Transaction t : list) {
            if (t.isIncome()) income += t.amount;
            else expense += t.amount;
        }
        tvSummary.setText(getString(R.string.tx_summary_format, list.size(),
                Money.format(income), Money.format(expense)));

        // Không có kết quả thì hiện chữ thông báo
        boolean empty = list.isEmpty();
        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        rvTransactions.setVisibility(empty ? View.GONE : View.VISIBLE);

        // Số điều kiện lọc đang bật hiện ở góc nút lọc
        int active = filter.countActive();
        tvFilterBadge.setVisibility(active > 0 ? View.VISIBLE : View.GONE);
        tvFilterBadge.setText(String.valueOf(active));
    }

    // ===================== BẢNG LỌC (T5) =====================

    /** Mở bảng lọc. Mọi thay đổi ghi vào bản sao "temp", chỉ khi bấm Áp dụng mới dùng. */
    private void showFilterSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.bottom_sheet_filter, null);
        sheet.setContentView(view);

        TransactionRepository.Filter temp = filter.copy();

        ChipGroup chipGroupType = view.findViewById(R.id.chipGroupFilterType);
        ChipGroup chipGroupCategory = view.findViewById(R.id.chipGroupFilterCategory);
        TextInputLayout tilMin = view.findViewById(R.id.tilMinAmount);
        TextInputLayout tilMax = view.findViewById(R.id.tilMaxAmount);
        TextInputEditText edtMin = view.findViewById(R.id.edtMinAmount);
        TextInputEditText edtMax = view.findViewById(R.id.edtMaxAmount);
        ChipGroup chipGroupSort = view.findViewById(R.id.chipGroupSort);

        // ----- Thời gian -----
        showTimeState(view, temp);
        view.findViewById(R.id.chipTimeAll).setOnClickListener(v -> {
            temp.timeMode = TransactionRepository.TIME_ALL;
            temp.fromDate = null;
            temp.toDate = null;
            showTimeState(view, temp);
        });
        view.findViewById(R.id.chipTimeWeek).setOnClickListener(v -> {
            setThisWeek(temp);
            showTimeState(view, temp);
        });
        view.findViewById(R.id.chipTimeMonth).setOnClickListener(v -> {
            setThisMonth(temp);
            showTimeState(view, temp);
        });
        view.findViewById(R.id.chipTimeDay).setOnClickListener(v -> pickOneDay(view, temp));
        view.findViewById(R.id.chipTimeCustom).setOnClickListener(v -> pickDateRange(view, temp));

        // ----- Thu / chi -----
        if (Transaction.TYPE_INCOME.equals(temp.type)) {
            chipGroupType.check(R.id.chipTypeIncome);
        } else if (Transaction.TYPE_EXPENSE.equals(temp.type)) {
            chipGroupType.check(R.id.chipTypeExpense);
        } else {
            chipGroupType.check(R.id.chipTypeAll);
        }
        fillCategoryChips(chipGroupCategory, temp);
        chipGroupType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipTypeIncome)) temp.type = Transaction.TYPE_INCOME;
            else if (checkedIds.contains(R.id.chipTypeExpense)) temp.type = Transaction.TYPE_EXPENSE;
            else temp.type = null;
            // Đổi loại thì chỉ hiện danh mục của loại đó
            fillCategoryChips(chipGroupCategory, temp);
        });

        // ----- Số tiền -----
        if (temp.minAmount >= 0) edtMin.setText(String.valueOf(temp.minAmount));
        if (temp.maxAmount >= 0) edtMax.setText(String.valueOf(temp.maxAmount));

        // ----- Sắp xếp -----
        int[] sortChipIds = {R.id.chipSortNewest, R.id.chipSortOldest,
                R.id.chipSortAmountDesc, R.id.chipSortAmountAsc};
        chipGroupSort.check(sortChipIds[temp.sort]);
        chipGroupSort.setOnCheckedStateChangeListener((group, checkedIds) -> {
            for (int i = 0; i < sortChipIds.length; i++) {
                if (checkedIds.contains(sortChipIds[i])) temp.sort = i;
            }
        });

        // ----- Đặt lại: xoá hết điều kiện trong bảng (giữ ô tìm kiếm và ví) -----
        Button btnReset = view.findViewById(R.id.btnReset);
        btnReset.setOnClickListener(v -> {
            TransactionRepository.Filter clean = new TransactionRepository.Filter();
            clean.keyword = filter.keyword;
            clean.walletId = filter.walletId;
            filter = clean;
            loadTransactions();
            sheet.dismiss();
        });

        // ----- Áp dụng: kiểm tra số tiền rồi dùng bộ lọc mới -----
        Button btnApply = view.findViewById(R.id.btnApply);
        btnApply.setOnClickListener(v -> {
            tilMin.setError(null);
            tilMax.setError(null);
            String rawMin = edtMin.getText() != null ? edtMin.getText().toString().trim() : "";
            String rawMax = edtMax.getText() != null ? edtMax.getText().toString().trim() : "";
            long min = rawMin.isEmpty() ? -1 : TransactionRepository.parseAmount(rawMin);
            long max = rawMax.isEmpty() ? -1 : TransactionRepository.parseAmount(rawMax);
            if (!rawMin.isEmpty() && min < 0) {
                tilMin.setError(getString(R.string.tx_error_amount_invalid));
                return;
            }
            if (!rawMax.isEmpty() && max < 0) {
                tilMax.setError(getString(R.string.tx_error_amount_invalid));
                return;
            }
            if (min >= 0 && max >= 0 && min > max) {
                tilMax.setError(getString(R.string.tx_error_min_max));
                return;
            }
            temp.minAmount = min;
            temp.maxAmount = max;
            // Giữ từ khoá và ví đang chọn ở màn chính
            temp.keyword = filter.keyword;
            temp.walletId = filter.walletId;
            filter = temp;
            loadTransactions();
            sheet.dismiss();
        });

        sheet.show();
    }

    /** Đánh dấu chip thời gian đúng với temp.timeMode và hiện khoảng ngày đang chọn. */
    private void showTimeState(View view, TransactionRepository.Filter temp) {
        int[] chipIds = {R.id.chipTimeAll, R.id.chipTimeDay, R.id.chipTimeWeek,
                R.id.chipTimeMonth, R.id.chipTimeCustom};
        ((ChipGroup) view.findViewById(R.id.chipGroupTime)).check(chipIds[temp.timeMode]);

        TextView tvTimeRange = view.findViewById(R.id.tvTimeRange);
        if (temp.fromDate == null) {
            tvTimeRange.setVisibility(View.GONE);
        } else if (temp.fromDate.equals(temp.toDate)) {
            tvTimeRange.setVisibility(View.VISIBLE);
            tvTimeRange.setText(TransactionEditActivity.toDisplayDate(temp.fromDate));
        } else {
            tvTimeRange.setVisibility(View.VISIBLE);
            tvTimeRange.setText(TransactionEditActivity.toDisplayDate(temp.fromDate) + " - "
                    + TransactionEditActivity.toDisplayDate(temp.toDate));
        }
    }

    /** Tuần này: từ thứ Hai đến Chủ nhật. */
    private void setThisWeek(TransactionRepository.Filter temp) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        // Lùi về thứ Hai của tuần (Chủ nhật thì lùi 6 ngày)
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        int back = dayOfWeek == Calendar.SUNDAY ? 6 : dayOfWeek - Calendar.MONDAY;
        cal.add(Calendar.DAY_OF_MONTH, -back);
        temp.fromDate = fmt.format(cal.getTime());
        cal.add(Calendar.DAY_OF_MONTH, 6);
        temp.toDate = fmt.format(cal.getTime());
        temp.timeMode = TransactionRepository.TIME_WEEK;
    }

    /** Tháng này: từ ngày 1 đến ngày cuối tháng. */
    private void setThisMonth(TransactionRepository.Filter temp) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        temp.fromDate = fmt.format(cal.getTime());
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
        temp.toDate = fmt.format(cal.getTime());
        temp.timeMode = TransactionRepository.TIME_MONTH;
    }

    /** Chọn một ngày cụ thể bằng lịch Material. */
    private void pickOneDay(View view, TransactionRepository.Filter temp) {
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.tx_filter_day)
                .build();
        picker.addOnPositiveButtonClickListener(millis -> {
            temp.fromDate = utcMillisToDate(millis);
            temp.toDate = temp.fromDate;
            temp.timeMode = TransactionRepository.TIME_DAY;
        });
        // Đóng lịch (chọn hoặc huỷ) thì đánh dấu lại chip đúng trạng thái
        picker.addOnDismissListener(d -> showTimeState(view, temp));
        picker.show(getSupportFragmentManager(), "pick_day");
    }

    /** Chọn khoảng ngày tuỳ ý (từ ngày - đến ngày). */
    private void pickDateRange(View view, TransactionRepository.Filter temp) {
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.tx_filter_custom)
                .build();
        picker.addOnPositiveButtonClickListener(range -> {
            if (range.first == null || range.second == null) return;
            temp.fromDate = utcMillisToDate(range.first);
            temp.toDate = utcMillisToDate(range.second);
            temp.timeMode = TransactionRepository.TIME_CUSTOM;
        });
        picker.addOnDismissListener(d -> showTimeState(view, temp));
        picker.show(getSupportFragmentManager(), "pick_range");
    }

    /** MaterialDatePicker trả về mili-giây theo giờ UTC, đổi sang chuỗi yyyy-MM-dd. */
    private static String utcMillisToDate(long millis) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return fmt.format(millis);
    }

    /** Hiện chip danh mục (chọn nhiều). Loại đang lọc là thu/chi thì chỉ hiện danh mục loại đó. */
    private void fillCategoryChips(ChipGroup group, TransactionRepository.Filter temp) {
        CategoryRepository categoryRepository = new CategoryRepository(this);
        List<Category> categories = temp.type == null
                ? categoryRepository.getAll(userId)
                : categoryRepository.getByType(userId, temp.type);

        // Bỏ các danh mục đã chọn nhưng không còn hiện (khác loại)
        List<Integer> visibleIds = new ArrayList<>();
        for (Category c : categories) visibleIds.add(c.id);
        temp.categoryIds.retainAll(visibleIds);

        group.removeAllViews();
        for (Category category : categories) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setText(category.name);
            chip.setCheckable(true);
            chip.setChecked(temp.categoryIds.contains(category.id));
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (checked) {
                    if (!temp.categoryIds.contains(category.id)) temp.categoryIds.add(category.id);
                } else {
                    temp.categoryIds.remove(Integer.valueOf(category.id));
                }
            });
            group.addView(chip);
        }
    }
}
