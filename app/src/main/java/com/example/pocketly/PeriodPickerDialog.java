package com.example.pocketly;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Dialog lịch drill-down (Năm -> Tháng -> Ngày):
 * bấm tháng mở lưới ngày của tháng đó, bấm ngày hiện lịch sử thu/chi ngay bên dưới.
 */
final class PeriodPickerDialog {

    interface Callbacks {
        void onPeriodSelected(int targetPeriodMode, int year, int month, int day);
        void onTransactionClicked(int transactionId);
    }

    private final Context context;
    private final StatisticsRepository repository;
    private final int userId;
    private final Callbacks callbacks;

    private final int todayYear;
    private final int todayMonth;
    private final int todayDay;

    private final boolean monthOnly;
    private int viewMode;
    private int displayYear;
    private int displayMonth;
    private int displayYearStart;

    private int activeYear;
    private int activeMonth;
    private int activeDay;
    private boolean hasFocusedDay;

    private TextView tvHeader;
    private View layoutWeekdays;
    private LinearLayout layoutGrid;
    private View layoutDayHistory;
    private View layoutDaySummary;
    private TextView tvDayHistoryDate;
    private TextView tvDayHistoryIncome;
    private TextView tvDayHistoryExpense;
    private TextView tvDayHistoryEmpty;
    private LinearLayout layoutDayTxList;
    private TextView btnSecondary;
    private TextView btnPrimary;
    private AlertDialog dialog;

    static void show(Context context, StatisticsRepository repository, int userId,
                     int initialMode, int year, int month, int day, Callbacks callbacks) {
        new PeriodPickerDialog(context, repository, userId, initialMode, year, month, day, false, callbacks).open();
    }

    /** Mở nhanh lưới chọn 12 tháng (dùng khi chọn tháng đối chiếu để so sánh). */
    static void showMonthOnly(Context context, StatisticsRepository repository, int userId,
                              int year, int month, Callbacks callbacks) {
        new PeriodPickerDialog(context, repository, userId,
                StatisticsRepository.PERIOD_MONTH, year, month, 1, true, callbacks).open();
    }

    private PeriodPickerDialog(Context context, StatisticsRepository repository, int userId,
                               int initialMode, int year, int month, int day,
                               boolean monthOnly, Callbacks callbacks) {
        this.context = context;
        this.repository = repository;
        this.userId = userId;
        this.monthOnly = monthOnly;
        this.callbacks = callbacks;

        Calendar now = Calendar.getInstance();
        todayYear = now.get(Calendar.YEAR);
        todayMonth = now.get(Calendar.MONTH) + 1;
        todayDay = now.get(Calendar.DAY_OF_MONTH);

        viewMode = initialMode;
        displayYear = year;
        displayMonth = month;
        displayYearStart = year - 4;

        activeYear = year;
        activeMonth = month;
        activeDay = day;
        hasFocusedDay = (initialMode == StatisticsRepository.PERIOD_DAY);
    }

    private void open() {
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_period_picker, null);
        tvHeader = root.findViewById(R.id.tvPickerHeader);
        layoutWeekdays = root.findViewById(R.id.layoutWeekdays);
        layoutGrid = root.findViewById(R.id.layoutPickerGrid);
        layoutDayHistory = root.findViewById(R.id.layoutDayHistory);
        layoutDaySummary = root.findViewById(R.id.layoutDaySummary);
        tvDayHistoryDate = root.findViewById(R.id.tvDayHistoryDate);
        tvDayHistoryIncome = root.findViewById(R.id.tvDayHistoryIncome);
        tvDayHistoryExpense = root.findViewById(R.id.tvDayHistoryExpense);
        tvDayHistoryEmpty = root.findViewById(R.id.tvDayHistoryEmpty);
        layoutDayTxList = root.findViewById(R.id.layoutDayTxList);
        btnSecondary = root.findViewById(R.id.btnPickerSecondary);
        btnPrimary = root.findViewById(R.id.btnPickerPrimary);

        root.findViewById(R.id.btnPickerPrev).setOnClickListener(v -> shiftDisplay(-1));
        root.findViewById(R.id.btnPickerNext).setOnClickListener(v -> shiftDisplay(1));

        // Bấm tiêu đề để lùi cấp: Ngày -> Tháng -> Năm.
        tvHeader.setOnClickListener(v -> {
            if (viewMode == StatisticsRepository.PERIOD_DAY) {
                viewMode = StatisticsRepository.PERIOD_MONTH;
                render();
            } else if (viewMode == StatisticsRepository.PERIOD_MONTH) {
                displayYearStart = displayYear - 4;
                viewMode = StatisticsRepository.PERIOD_YEAR;
                render();
            }
        });

        dialog = new MaterialAlertDialogBuilder(context)
                .setView(root)
                .create();

        render();
        dialog.show();
    }

    private void shiftDisplay(int delta) {
        if (viewMode == StatisticsRepository.PERIOD_DAY) {
            displayMonth += delta;
            if (displayMonth < 1) {
                displayMonth = 12;
                displayYear--;
            } else if (displayMonth > 12) {
                displayMonth = 1;
                displayYear++;
            }
        } else if (viewMode == StatisticsRepository.PERIOD_YEAR) {
            displayYearStart += delta * 12;
        } else {
            displayYear += delta;
        }
        render();
    }

    private void render() {
        layoutGrid.removeAllViews();
        boolean isDay = (viewMode == StatisticsRepository.PERIOD_DAY);
        layoutWeekdays.setVisibility(isDay ? View.VISIBLE : View.GONE);
        layoutDayHistory.setVisibility(isDay ? View.VISIBLE : View.GONE);

        if (isDay) {
            renderDayCalendar();
            renderDayHistory();
        } else if (viewMode == StatisticsRepository.PERIOD_YEAR) {
            renderYearGrid();
        } else {
            renderMonthGrid();
        }
        updateActionButtons();
    }

    private void renderDayCalendar() {
        tvHeader.setText(StatisticsRepository.formatMonthDisplay(displayYear, displayMonth) + " ▾");
        Map<Integer, Integer> flags = repository.getDayActivityFlags(userId, displayYear, displayMonth);

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, displayYear);
        cal.set(Calendar.MONTH, displayMonth - 1);
        int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        int firstOffset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7;

        int rows = (firstOffset + daysInMonth + 6) / 7;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = createRow();
            for (int c = 0; c < 7; c++) {
                int dayNum = r * 7 + c - firstOffset + 1;
                if (dayNum < 1 || dayNum > daysInMonth) {
                    row.addView(createEmptyCell());
                } else {
                    boolean isSelected = hasFocusedDay
                            && displayYear == activeYear
                            && displayMonth == activeMonth
                            && dayNum == activeDay;
                    boolean isToday = (displayYear == todayYear
                            && displayMonth == todayMonth && dayNum == todayDay);
                    int flag = flags.containsKey(dayNum) ? flags.get(dayNum) : 0;
                    final int pickedDay = dayNum;
                    row.addView(createCell(String.valueOf(dayNum), isSelected, isToday, flag, 42,
                            v -> {
                                activeYear = displayYear;
                                activeMonth = displayMonth;
                                activeDay = pickedDay;
                                hasFocusedDay = true;
                                render();
                            }));
                }
            }
            layoutGrid.addView(row);
        }
    }

    private void renderMonthGrid() {
        tvHeader.setText(StatisticsRepository.formatYearDisplay(displayYear) + " ▾");
        Map<Integer, Integer> flags = repository.getMonthActivityFlags(userId, displayYear);

        for (int r = 0; r < 4; r++) {
            LinearLayout row = createRow();
            for (int c = 0; c < 3; c++) {
                int monthNum = r * 3 + c + 1;
                boolean isSelected = (displayYear == activeYear && monthNum == activeMonth);
                boolean isCurrent = (displayYear == todayYear && monthNum == todayMonth);
                int flag = flags.containsKey(monthNum) ? flags.get(monthNum) : 0;
                final int pickedMonth = monthNum;
                String label = context.getString(R.string.stat_month_short_format, monthNum);
                row.addView(createCell(label, isSelected, isCurrent, flag, 50, v -> {
                    if (monthOnly) {
                        selectAndDismiss(StatisticsRepository.PERIOD_MONTH, displayYear, pickedMonth, 1);
                    } else {
                        displayMonth = pickedMonth;
                        hasFocusedDay = (displayYear == activeYear && pickedMonth == activeMonth);
                        viewMode = StatisticsRepository.PERIOD_DAY;
                        render();
                    }
                }));
            }
            layoutGrid.addView(row);
        }
    }

    private void renderYearGrid() {
        int endYear = displayYearStart + 11;
        tvHeader.setText(String.format(Locale.US, "%d – %d", displayYearStart, endYear));
        Map<Integer, Integer> flags = repository.getYearActivityFlags(userId, displayYearStart, endYear);

        for (int r = 0; r < 4; r++) {
            LinearLayout row = createRow();
            for (int c = 0; c < 3; c++) {
                int y = displayYearStart + r * 3 + c;
                boolean isSelected = (y == activeYear);
                boolean isCurrent = (y == todayYear);
                int flag = flags.containsKey(y) ? flags.get(y) : 0;
                final int pickedYear = y;
                // Bấm vào năm mở lưới 12 tháng của năm đó.
                row.addView(createCell(String.valueOf(y), isSelected, isCurrent, flag, 50, v -> {
                    displayYear = pickedYear;
                    viewMode = StatisticsRepository.PERIOD_MONTH;
                    render();
                }));
            }
            layoutGrid.addView(row);
        }
    }

    private void renderDayHistory() {
        layoutDayTxList.removeAllViews();

        boolean showingFocusedInCurrentMonth = hasFocusedDay
                && activeYear == displayYear && activeMonth == displayMonth;

        if (!showingFocusedInCurrentMonth) {
            layoutDaySummary.setVisibility(View.GONE);
            tvDayHistoryEmpty.setVisibility(View.VISIBLE);
            tvDayHistoryEmpty.setText(R.string.stat_pick_day_hint);
            return;
        }

        layoutDaySummary.setVisibility(View.VISIBLE);
        tvDayHistoryDate.setText(StatisticsRepository.formatDayDisplay(activeYear, activeMonth, activeDay));

        List<StatisticsRepository.DayTxItem> items =
                repository.getTransactionsForDay(userId, activeYear, activeMonth, activeDay);

        long totalInc = 0L;
        long totalExp = 0L;
        for (StatisticsRepository.DayTxItem item : items) {
            if (StatisticsRepository.TYPE_INCOME.equals(item.type)) {
                totalInc += item.amount;
            } else {
                totalExp += item.amount;
            }
        }

        tvDayHistoryIncome.setVisibility(totalInc > 0 ? View.VISIBLE : View.GONE);
        if (totalInc > 0) tvDayHistoryIncome.setText(Money.formatSigned(totalInc));

        tvDayHistoryExpense.setVisibility(totalExp > 0 ? View.VISIBLE : View.GONE);
        if (totalExp > 0) tvDayHistoryExpense.setText(Money.formatSigned(-totalExp));

        if (items.isEmpty()) {
            tvDayHistoryEmpty.setVisibility(View.VISIBLE);
            tvDayHistoryEmpty.setText(R.string.stat_pick_day_empty);
            return;
        }

        tvDayHistoryEmpty.setVisibility(View.GONE);
        for (StatisticsRepository.DayTxItem item : items) {
            layoutDayTxList.addView(createDayTxRow(item));
        }
    }

    private View createDayTxRow(StatisticsRepository.DayTxItem item) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), dp(8), dp(6), dp(8));

        TypedValue outValue = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
        row.setBackgroundResource(outValue.resourceId);

        View dot = createDot(CategoryRepository.parseColor(item.categoryColor), 9);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(9), dp(9));
        dotLp.rightMargin = dp(10);
        dot.setLayoutParams(dotLp);
        row.addView(dot);

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvTitle = new TextView(context);
        tvTitle.setText(item.categoryName);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextColor(ContextCompat.getColor(context, R.color.grey_900));
        tvTitle.setMaxLines(1);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(tvTitle);

        String meta = buildMeta(item.note, item.walletName);
        if (!meta.isEmpty()) {
            TextView tvMeta = new TextView(context);
            tvMeta.setText(meta);
            tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            tvMeta.setTextColor(ContextCompat.getColor(context, R.color.grey_500));
            tvMeta.setMaxLines(1);
            tvMeta.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(tvMeta);
        }
        row.addView(texts);

        boolean isIncome = StatisticsRepository.TYPE_INCOME.equals(item.type);
        TextView tvAmount = new TextView(context);
        tvAmount.setText(Money.formatSigned(isIncome ? item.amount : -item.amount));
        tvAmount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tvAmount.setTypeface(null, Typeface.BOLD);
        tvAmount.setTextColor(ContextCompat.getColor(
                context, isIncome ? R.color.success_300 : R.color.error_300));
        LinearLayout.LayoutParams amtLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        amtLp.leftMargin = dp(8);
        tvAmount.setLayoutParams(amtLp);
        row.addView(tvAmount);

        row.setOnClickListener(v -> {
            if (dialog != null) dialog.dismiss();
            callbacks.onTransactionClicked(item.id);
        });
        return row;
    }

    private void updateActionButtons() {
        if (viewMode == StatisticsRepository.PERIOD_DAY) {
            btnSecondary.setVisibility(View.VISIBLE);
            btnSecondary.setText(R.string.stat_pick_view_month);
            btnSecondary.setOnClickListener(v ->
                    selectAndDismiss(StatisticsRepository.PERIOD_MONTH, displayYear, displayMonth,
                            clampDay(displayYear, displayMonth, activeDay)));

            boolean focusedInView = hasFocusedDay && activeYear == displayYear && activeMonth == displayMonth;
            if (focusedInView) {
                btnPrimary.setText(R.string.stat_pick_view_day);
                btnPrimary.setOnClickListener(v ->
                        selectAndDismiss(StatisticsRepository.PERIOD_DAY, activeYear, activeMonth, activeDay));
            } else {
                btnPrimary.setText(R.string.stat_pick_today);
                btnPrimary.setOnClickListener(v -> {
                    displayYear = todayYear;
                    displayMonth = todayMonth;
                    activeYear = todayYear;
                    activeMonth = todayMonth;
                    activeDay = todayDay;
                    hasFocusedDay = true;
                    render();
                });
            }
        } else if (viewMode == StatisticsRepository.PERIOD_MONTH) {
            if (monthOnly) {
                btnSecondary.setVisibility(View.GONE);
                btnPrimary.setText(R.string.stat_pick_this_month);
                btnPrimary.setOnClickListener(v ->
                        selectAndDismiss(StatisticsRepository.PERIOD_MONTH, todayYear, todayMonth, 1));
            } else {
                btnSecondary.setVisibility(View.VISIBLE);
                btnSecondary.setText(R.string.stat_pick_view_year);
                btnSecondary.setOnClickListener(v ->
                        selectAndDismiss(StatisticsRepository.PERIOD_YEAR, displayYear, activeMonth,
                                clampDay(displayYear, activeMonth, activeDay)));

                btnPrimary.setText(R.string.stat_pick_this_month);
                btnPrimary.setOnClickListener(v -> {
                    displayYear = todayYear;
                    displayMonth = todayMonth;
                    activeYear = todayYear;
                    activeMonth = todayMonth;
                    activeDay = todayDay;
                    hasFocusedDay = true;
                    viewMode = StatisticsRepository.PERIOD_DAY;
                    render();
                });
            }
        } else {
            btnSecondary.setVisibility(View.GONE);
            btnPrimary.setText(R.string.stat_pick_this_year);
            btnPrimary.setOnClickListener(v -> {
                if (monthOnly) {
                    displayYear = todayYear;
                    viewMode = StatisticsRepository.PERIOD_MONTH;
                    render();
                } else {
                    selectAndDismiss(StatisticsRepository.PERIOD_YEAR, todayYear, todayMonth, todayDay);
                }
            });
        }
    }

    private LinearLayout createRow() {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        row.setLayoutParams(lp);
        return row;
    }

    private View createEmptyCell() {
        View v = new View(context);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1f));
        return v;
    }

    private View createCell(String text, boolean isSelected, boolean isCurrent, int flags,
                            int heightDp, View.OnClickListener onClick) {
        LinearLayout cell = new LinearLayout(context);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(heightDp), 1f);
        lp.setMargins(dp(2), dp(1), dp(2), dp(1));
        cell.setLayoutParams(lp);

        int primary300 = ContextCompat.getColor(context, R.color.primary_300);
        int grey900 = ContextCompat.getColor(context, R.color.grey_900);
        int grey100 = ContextCompat.getColor(context, R.color.grey_100);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        if (isSelected) {
            bg.setColor(primary300);
        } else if (isCurrent) {
            bg.setColor(Color.TRANSPARENT);
            bg.setStroke(dp(1), primary300);
        } else {
            bg.setColor(Color.TRANSPARENT);
            bg.setStroke(dp(1), viewMode == StatisticsRepository.PERIOD_DAY ? Color.TRANSPARENT : grey100);
        }
        cell.setBackground(bg);

        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, viewMode == StatisticsRepository.PERIOD_DAY ? 13f : 14f);
        tv.setGravity(Gravity.CENTER);
        if (isSelected) {
            tv.setTextColor(Color.WHITE);
            tv.setTypeface(null, Typeface.BOLD);
        } else if (isCurrent) {
            tv.setTextColor(primary300);
            tv.setTypeface(null, Typeface.BOLD);
        } else {
            tv.setTextColor(grey900);
        }
        cell.addView(tv);

        LinearLayout dots = new LinearLayout(context);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dotsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(6));
        dotsLp.topMargin = dp(3);
        dots.setLayoutParams(dotsLp);

        boolean hasIncome = (flags & StatisticsRepository.FLAG_INCOME) != 0;
        boolean hasExpense = (flags & StatisticsRepository.FLAG_EXPENSE) != 0;
        if (hasIncome) {
            dots.addView(createDot(isSelected ? Color.WHITE : ContextCompat.getColor(context, R.color.success_300), 5));
        }
        if (hasExpense) {
            View dot = createDot(isSelected ? Color.WHITE : ContextCompat.getColor(context, R.color.error_300), 5);
            if (hasIncome) {
                ((LinearLayout.LayoutParams) dot.getLayoutParams()).leftMargin = dp(3);
            }
            dots.addView(dot);
        }
        cell.addView(dots);

        cell.setOnClickListener(onClick);
        return cell;
    }

    private View createDot(int color, int sizeDp) {
        View dot = new View(context);
        dot.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(color);
        dot.setBackground(shape);
        return dot;
    }

    private void selectAndDismiss(int targetMode, int year, int month, int day) {
        if (dialog != null) dialog.dismiss();
        callbacks.onPeriodSelected(targetMode, year, month, day);
    }

    private static String buildMeta(String note, String walletName) {
        String cleanNote = note != null ? note.trim() : "";
        String cleanWallet = walletName != null ? walletName.trim() : "";
        if (!cleanNote.isEmpty() && !cleanWallet.isEmpty()) return cleanNote + " · " + cleanWallet;
        return !cleanNote.isEmpty() ? cleanNote : cleanWallet;
    }

    private static int clampDay(int year, int month, int day) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, month - 1);
        return Math.min(day, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
