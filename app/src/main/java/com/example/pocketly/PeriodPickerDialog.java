package com.example.pocketly;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
import java.util.Locale;
import java.util.Map;

/**
 * Dialog lịch chọn Ngày / Tháng / Năm cho màn Thống kê, có chấm đánh dấu kỳ phát sinh thu/chi.
 */
final class PeriodPickerDialog {

    interface OnPeriodSelectedListener {
        void onSelected(int year, int month, int day);
    }

    private final Context context;
    private final StatisticsRepository repository;
    private final int userId;
    private final int periodMode;
    private final int selectedYear;
    private final int selectedMonth;
    private final int selectedDay;
    private final OnPeriodSelectedListener listener;

    private final int todayYear;
    private final int todayMonth;
    private final int todayDay;

    private int displayYear;
    private int displayMonth;
    private int displayYearStart;

    private TextView tvHeader;
    private LinearLayout layoutGrid;
    private AlertDialog dialog;

    static void show(Context context, StatisticsRepository repository, int userId,
                     int periodMode, int year, int month, int day,
                     OnPeriodSelectedListener listener) {
        new PeriodPickerDialog(context, repository, userId, periodMode, year, month, day, listener).open();
    }

    private PeriodPickerDialog(Context context, StatisticsRepository repository, int userId,
                               int periodMode, int year, int month, int day,
                               OnPeriodSelectedListener listener) {
        this.context = context;
        this.repository = repository;
        this.userId = userId;
        this.periodMode = periodMode;
        this.selectedYear = year;
        this.selectedMonth = month;
        this.selectedDay = day;
        this.listener = listener;

        Calendar now = Calendar.getInstance();
        todayYear = now.get(Calendar.YEAR);
        todayMonth = now.get(Calendar.MONTH) + 1;
        todayDay = now.get(Calendar.DAY_OF_MONTH);

        displayYear = year;
        displayMonth = month;
        displayYearStart = year - 4;
    }

    private void open() {
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_period_picker, null);
        tvHeader = root.findViewById(R.id.tvPickerHeader);
        layoutGrid = root.findViewById(R.id.layoutPickerGrid);
        View layoutWeekdays = root.findViewById(R.id.layoutWeekdays);
        TextView btnToday = root.findViewById(R.id.btnPickerToday);

        layoutWeekdays.setVisibility(periodMode == StatisticsRepository.PERIOD_DAY ? View.VISIBLE : View.GONE);

        if (periodMode == StatisticsRepository.PERIOD_DAY) {
            btnToday.setText(R.string.stat_pick_today);
        } else if (periodMode == StatisticsRepository.PERIOD_YEAR) {
            btnToday.setText(R.string.stat_pick_this_year);
        } else {
            btnToday.setText(R.string.stat_pick_this_month);
        }

        root.findViewById(R.id.btnPickerPrev).setOnClickListener(v -> shiftDisplay(-1));
        root.findViewById(R.id.btnPickerNext).setOnClickListener(v -> shiftDisplay(1));
        btnToday.setOnClickListener(v -> {
            selectAndDismiss(todayYear, todayMonth, todayDay);
        });

        dialog = new MaterialAlertDialogBuilder(context)
                .setView(root)
                .create();

        render();
        dialog.show();
    }

    private void shiftDisplay(int delta) {
        if (periodMode == StatisticsRepository.PERIOD_DAY) {
            displayMonth += delta;
            if (displayMonth < 1) {
                displayMonth = 12;
                displayYear--;
            } else if (displayMonth > 12) {
                displayMonth = 1;
                displayYear++;
            }
        } else if (periodMode == StatisticsRepository.PERIOD_YEAR) {
            displayYearStart += delta * 12;
        } else {
            displayYear += delta;
        }
        render();
    }

    private void render() {
        layoutGrid.removeAllViews();
        if (periodMode == StatisticsRepository.PERIOD_DAY) {
            renderDayCalendar();
        } else if (periodMode == StatisticsRepository.PERIOD_YEAR) {
            renderYearGrid();
        } else {
            renderMonthGrid();
        }
    }

    private void renderDayCalendar() {
        tvHeader.setText(StatisticsRepository.formatMonthDisplay(displayYear, displayMonth));
        Map<Integer, Integer> flags = repository.getDayActivityFlags(userId, displayYear, displayMonth);

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, displayYear);
        cal.set(Calendar.MONTH, displayMonth - 1);
        int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        // Quy đổi Calendar.DAY_OF_WEEK sang cột bắt đầu từ Thứ 2 (0 = T2 .. 6 = CN).
        int firstOffset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7;

        int totalCells = firstOffset + daysInMonth;
        int rows = (totalCells + 6) / 7;

        for (int r = 0; r < rows; r++) {
            LinearLayout row = createRow();
            for (int c = 0; c < 7; c++) {
                int dayNum = r * 7 + c - firstOffset + 1;
                if (dayNum < 1 || dayNum > daysInMonth) {
                    row.addView(createEmptyCell());
                } else {
                    boolean isSelected = (displayYear == selectedYear
                            && displayMonth == selectedMonth && dayNum == selectedDay);
                    boolean isToday = (displayYear == todayYear
                            && displayMonth == todayMonth && dayNum == todayDay);
                    int flag = flags.containsKey(dayNum) ? flags.get(dayNum) : 0;
                    final int pickedDay = dayNum;
                    row.addView(createCell(String.valueOf(dayNum), isSelected, isToday, flag, 44,
                            v -> selectAndDismiss(displayYear, displayMonth, pickedDay)));
                }
            }
            layoutGrid.addView(row);
        }
    }

    private void renderMonthGrid() {
        tvHeader.setText(StatisticsRepository.formatYearDisplay(displayYear));
        Map<Integer, Integer> flags = repository.getMonthActivityFlags(userId, displayYear);

        for (int r = 0; r < 4; r++) {
            LinearLayout row = createRow();
            for (int c = 0; c < 3; c++) {
                int monthNum = r * 3 + c + 1;
                boolean isSelected = (displayYear == selectedYear && monthNum == selectedMonth);
                boolean isCurrent = (displayYear == todayYear && monthNum == todayMonth);
                int flag = flags.containsKey(monthNum) ? flags.get(monthNum) : 0;
                final int pickedMonth = monthNum;
                String label = context.getString(R.string.stat_month_short_format, monthNum);
                row.addView(createCell(label, isSelected, isCurrent, flag, 52,
                        v -> selectAndDismiss(displayYear, pickedMonth, clampDay(displayYear, pickedMonth, selectedDay))));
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
                boolean isSelected = (y == selectedYear);
                boolean isCurrent = (y == todayYear);
                int flag = flags.containsKey(y) ? flags.get(y) : 0;
                final int pickedYear = y;
                row.addView(createCell(String.valueOf(y), isSelected, isCurrent, flag, 52,
                        v -> selectAndDismiss(pickedYear, selectedMonth, clampDay(pickedYear, selectedMonth, selectedDay))));
            }
            layoutGrid.addView(row);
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
        v.setLayoutParams(new LinearLayout.LayoutParams(0, dp(44), 1f));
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

        if (isSelected) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(primary300);
            bg.setCornerRadius(dp(12));
            cell.setBackground(bg);
        } else if (isCurrent) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.TRANSPARENT);
            bg.setStroke(dp(1), primary300);
            bg.setCornerRadius(dp(12));
            cell.setBackground(bg);
        } else {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.TRANSPARENT);
            bg.setStroke(dp(1), periodMode == StatisticsRepository.PERIOD_DAY ? Color.TRANSPARENT : grey100);
            bg.setCornerRadius(dp(12));
            cell.setBackground(bg);
        }

        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, periodMode == StatisticsRepository.PERIOD_DAY ? 13f : 14f);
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
            dots.addView(createDot(isSelected ? Color.WHITE : ContextCompat.getColor(context, R.color.success_300)));
        }
        if (hasExpense) {
            View dot = createDot(isSelected ? Color.WHITE : ContextCompat.getColor(context, R.color.error_300));
            if (hasIncome) {
                ((LinearLayout.LayoutParams) dot.getLayoutParams()).leftMargin = dp(3);
            }
            dots.addView(dot);
        }
        cell.addView(dots);

        cell.setOnClickListener(onClick);
        return cell;
    }

    private View createDot(int color) {
        View dot = new View(context);
        dot.setLayoutParams(new LinearLayout.LayoutParams(dp(5), dp(5)));
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(color);
        dot.setBackground(shape);
        return dot;
    }

    private void selectAndDismiss(int year, int month, int day) {
        if (dialog != null) dialog.dismiss();
        listener.onSelected(year, month, day);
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
