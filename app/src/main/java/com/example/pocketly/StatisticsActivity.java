package com.example.pocketly;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.HorizontalBarChart;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.listener.OnChartValueSelectedListener;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Thống kê chi tiết: lịch tra cứu ở trên, dưới luôn hiện 3 biểu đồ Ngày / Tháng / Năm theo kiểu đang chọn. */
public class StatisticsActivity extends AppCompatActivity {

    private static final String STATE_YEAR = "state_year";
    private static final String STATE_MONTH = "state_month";
    private static final String STATE_DAY = "state_day";
    private static final String STATE_PERIOD = "state_period";
    private static final String STATE_CHART_TYPE = "state_chart_type";
    private static final String STATE_PIE_TYPE = "state_pie_type";
    private static final String STATE_COMPARE_YEAR = "state_compare_year";
    private static final String STATE_COMPARE_MONTH = "state_compare_month";
    private static final String STATE_COMPARE_CUSTOM = "state_compare_custom";

    private static final int CHART_PIE = 0;
    private static final int CHART_BAR = 1;
    private static final int CHART_HBAR = 2;
    private static final int CHART_LINE = 3;

    private StatisticsRepository repository;
    private CategoryStatAdapter categoryAdapter;

    private TextView tvMonthLabel;
    private TextView tvCompareCurrentMonth;
    private TextView tvCompareTargetMonth;
    private TextView tvLeftIncome;
    private TextView tvLeftExpense;
    private TextView tvLeftSaved;
    private TextView tvLeftSavedRate;
    private TextView tvLeftTxCount;
    private TextView tvStatIncome;
    private TextView tvStatExpense;
    private TextView tvStatNet;
    private TextView tvRightSavedRate;
    private TextView tvRightTxCount;
    private TextView tvIncomeDelta;
    private TextView tvExpenseDelta;
    private TextView tvSavedDelta;

    private ChipGroup chipGroupPieType;
    private ChartCardHolder dayCard;
    private ChartCardHolder monthCard;
    private ChartCardHolder yearCard;

    private TextView tvPieDetailsHeader;
    private TextView tvPieDetailsHint;
    private RecyclerView rvCategoryStats;

    private int selectedYear;
    private int selectedMonth; // 1..12
    private int selectedDay;   // 1..31
    private int compareYear;
    private int compareMonth;
    private boolean customCompareMonth = false;
    private int periodMode = StatisticsRepository.PERIOD_MONTH;
    private int selectedChartType = CHART_PIE;
    private String pieType = StatisticsRepository.TYPE_EXPENSE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_statistics);
        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_STATISTICS);

        Calendar now = Calendar.getInstance();
        selectedYear = now.get(Calendar.YEAR);
        selectedMonth = now.get(Calendar.MONTH) + 1;
        selectedDay = now.get(Calendar.DAY_OF_MONTH);

        if (savedInstanceState != null) {
            selectedYear = savedInstanceState.getInt(STATE_YEAR, selectedYear);
            selectedMonth = savedInstanceState.getInt(STATE_MONTH, selectedMonth);
            selectedDay = savedInstanceState.getInt(STATE_DAY, selectedDay);
            periodMode = savedInstanceState.getInt(STATE_PERIOD, StatisticsRepository.PERIOD_MONTH);
            selectedChartType = savedInstanceState.getInt(STATE_CHART_TYPE, CHART_PIE);
            pieType = savedInstanceState.getString(STATE_PIE_TYPE, StatisticsRepository.TYPE_EXPENSE);
            customCompareMonth = savedInstanceState.getBoolean(STATE_COMPARE_CUSTOM, false);
            compareYear = savedInstanceState.getInt(STATE_COMPARE_YEAR, selectedYear);
            compareMonth = savedInstanceState.getInt(STATE_COMPARE_MONTH, selectedMonth);
        }
        if (!customCompareMonth) {
            syncDefaultCompareMonth();
        }

        repository = new StatisticsRepository(this);
        bindViews();
        setupActions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAll();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_YEAR, selectedYear);
        outState.putInt(STATE_MONTH, selectedMonth);
        outState.putInt(STATE_DAY, selectedDay);
        outState.putInt(STATE_PERIOD, periodMode);
        outState.putInt(STATE_CHART_TYPE, selectedChartType);
        outState.putString(STATE_PIE_TYPE, pieType);
        outState.putBoolean(STATE_COMPARE_CUSTOM, customCompareMonth);
        outState.putInt(STATE_COMPARE_YEAR, compareYear);
        outState.putInt(STATE_COMPARE_MONTH, compareMonth);
    }

    private void bindViews() {
        tvMonthLabel = findViewById(R.id.tvMonthLabel);
        tvCompareCurrentMonth = findViewById(R.id.tvCompareCurrentMonth);
        tvCompareTargetMonth = findViewById(R.id.tvCompareTargetMonth);
        tvLeftIncome = findViewById(R.id.tvLeftIncome);
        tvLeftExpense = findViewById(R.id.tvLeftExpense);
        tvLeftSaved = findViewById(R.id.tvLeftSaved);
        tvLeftSavedRate = findViewById(R.id.tvLeftSavedRate);
        tvLeftTxCount = findViewById(R.id.tvLeftTxCount);
        tvStatIncome = findViewById(R.id.tvStatIncome);
        tvStatExpense = findViewById(R.id.tvStatExpense);
        tvStatNet = findViewById(R.id.tvStatNet);
        tvRightSavedRate = findViewById(R.id.tvRightSavedRate);
        tvRightTxCount = findViewById(R.id.tvRightTxCount);
        tvIncomeDelta = findViewById(R.id.tvIncomeDelta);
        tvExpenseDelta = findViewById(R.id.tvExpenseDelta);
        tvSavedDelta = findViewById(R.id.tvSavedDelta);

        chipGroupPieType = findViewById(R.id.chipGroupPieType);
        dayCard = new ChartCardHolder(findViewById(R.id.cardChartDay), StatisticsRepository.PERIOD_DAY);
        monthCard = new ChartCardHolder(findViewById(R.id.cardChartMonth), StatisticsRepository.PERIOD_MONTH);
        yearCard = new ChartCardHolder(findViewById(R.id.cardChartYear), StatisticsRepository.PERIOD_YEAR);

        configureChartCard(dayCard);
        configureChartCard(monthCard);
        configureChartCard(yearCard);

        tvPieDetailsHeader = findViewById(R.id.tvPieDetailsHeader);
        tvPieDetailsHint = findViewById(R.id.tvPieDetailsHint);
        rvCategoryStats = findViewById(R.id.rvCategoryStats);
        categoryAdapter = new CategoryStatAdapter(slice -> showCategoryTransactionsDialog(slice, periodMode));
        rvCategoryStats.setLayoutManager(new LinearLayoutManager(this));
        rvCategoryStats.setAdapter(categoryAdapter);
    }

    private void configureChartCard(ChartCardHolder card) {
        int grey500 = ContextCompat.getColor(this, R.color.grey_500);
        int grey100 = ContextCompat.getColor(this, R.color.grey_100);
        int grey900 = ContextCompat.getColor(this, R.color.grey_900);
        int grey0 = ContextCompat.getColor(this, R.color.grey_0);

        card.pieChart.getDescription().setEnabled(false);
        card.pieChart.getLegend().setEnabled(false);
        card.pieChart.setUsePercentValues(true);
        card.pieChart.setDrawHoleEnabled(true);
        card.pieChart.setHoleRadius(56f);
        card.pieChart.setTransparentCircleRadius(61f);
        card.pieChart.setHoleColor(grey0);
        card.pieChart.setDrawEntryLabels(false);
        card.pieChart.setCenterTextColor(grey900);
        card.pieChart.setCenterTextSize(12f);
        card.pieChart.setExtraOffsets(8f, 8f, 8f, 8f);
        card.pieChart.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                int idx = (int) h.getX();
                if (card.lastSlices != null && idx >= 0 && idx < card.lastSlices.size()) {
                    showCategoryTransactionsDialog(card.lastSlices.get(idx), card.cardPeriodMode);
                }
            }

            @Override
            public void onNothingSelected() {
            }
        });

        card.barChart.getDescription().setEnabled(false);
        card.barChart.getLegend().setEnabled(false);
        card.barChart.setDrawGridBackground(false);
        card.barChart.setDrawBarShadow(false);
        card.barChart.setPinchZoom(false);
        card.barChart.setScaleEnabled(false);
        card.barChart.setExtraBottomOffset(6f);

        XAxis barX = card.barChart.getXAxis();
        barX.setPosition(XAxis.XAxisPosition.BOTTOM);
        barX.setGranularity(1f);
        barX.setCenterAxisLabels(true);
        barX.setDrawGridLines(false);
        barX.setTextColor(grey500);
        barX.setTextSize(10f);
        barX.setAxisLineColor(grey100);

        YAxis barLeft = card.barChart.getAxisLeft();
        barLeft.setAxisMinimum(0f);
        barLeft.setTextColor(grey500);
        barLeft.setTextSize(10f);
        barLeft.setGridColor(grey100);
        barLeft.setAxisLineColor(Color.TRANSPARENT);
        barLeft.setValueFormatter(new AxisMoneyFormatter());
        card.barChart.getAxisRight().setEnabled(false);

        card.hBarChart.getDescription().setEnabled(false);
        card.hBarChart.getLegend().setEnabled(false);
        card.hBarChart.setDrawGridBackground(false);
        card.hBarChart.setDrawBarShadow(false);
        card.hBarChart.setDrawValueAboveBar(true);
        card.hBarChart.setPinchZoom(false);
        card.hBarChart.setScaleEnabled(false);
        card.hBarChart.setExtraRightOffset(32f);

        XAxis hBarX = card.hBarChart.getXAxis();
        hBarX.setPosition(XAxis.XAxisPosition.BOTTOM);
        hBarX.setGranularity(1f);
        hBarX.setDrawGridLines(false);
        hBarX.setDrawAxisLine(false);
        hBarX.setTextColor(grey500);
        hBarX.setTextSize(11f);
        card.hBarChart.getAxisLeft().setAxisMinimum(0f);
        card.hBarChart.getAxisLeft().setEnabled(false);

        YAxis hBarBottom = card.hBarChart.getAxisRight();
        hBarBottom.setAxisMinimum(0f);
        hBarBottom.setTextColor(grey500);
        hBarBottom.setTextSize(10f);
        hBarBottom.setGridColor(grey100);
        hBarBottom.setAxisLineColor(Color.TRANSPARENT);
        hBarBottom.setValueFormatter(new AxisMoneyFormatter());

        card.lineChart.getDescription().setEnabled(false);
        card.lineChart.getLegend().setEnabled(false);
        card.lineChart.setDrawGridBackground(false);
        card.lineChart.setPinchZoom(false);
        card.lineChart.setScaleEnabled(false);
        card.lineChart.setExtraBottomOffset(6f);
        card.lineChart.setExtraRightOffset(12f);

        XAxis lineX = card.lineChart.getXAxis();
        lineX.setPosition(XAxis.XAxisPosition.BOTTOM);
        lineX.setGranularity(1f);
        lineX.setDrawGridLines(false);
        lineX.setTextColor(grey500);
        lineX.setTextSize(10f);
        lineX.setAxisLineColor(grey100);

        YAxis lineLeft = card.lineChart.getAxisLeft();
        lineLeft.setTextColor(grey500);
        lineLeft.setTextSize(10f);
        lineLeft.setGridColor(grey100);
        lineLeft.setAxisLineColor(Color.TRANSPARENT);
        lineLeft.setValueFormatter(new AxisMoneyFormatter());
        card.lineChart.getAxisRight().setEnabled(false);
    }

    private void setupActions() {
        findViewById(R.id.btnOpenReport).setOnClickListener(v ->
                startActivity(new Intent(this, ReportActivity.class)));

        ImageButton btnPrev = findViewById(R.id.btnPrevMonth);
        ImageButton btnNext = findViewById(R.id.btnNextMonth);
        btnPrev.setOnClickListener(v -> shiftPeriod(-1));
        btnNext.setOnClickListener(v -> shiftPeriod(1));

        findViewById(R.id.layoutPeriodPicker).setOnClickListener(v -> openPeriodPicker());
        tvCompareCurrentMonth.setOnClickListener(v -> openPrimaryCompareMonthPicker());
        tvCompareTargetMonth.setOnClickListener(v -> openCompareMonthPicker());

        ChipGroup chipGroupChart = findViewById(R.id.chipGroupChart);
        chipGroupChart.check(chartChipIdFor(selectedChartType));
        chipGroupChart.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipBar)) {
                selectedChartType = CHART_BAR;
            } else if (checkedIds.contains(R.id.chipHBar)) {
                selectedChartType = CHART_HBAR;
            } else if (checkedIds.contains(R.id.chipLine)) {
                selectedChartType = CHART_LINE;
            } else {
                selectedChartType = CHART_PIE;
            }
            refreshCharts(CategoryRepository.resolveUserId(this));
        });

        chipGroupPieType.check(StatisticsRepository.TYPE_INCOME.equals(pieType)
                ? R.id.chipPieIncome : R.id.chipPieExpense);
        chipGroupPieType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            pieType = checkedIds.contains(R.id.chipPieIncome)
                    ? StatisticsRepository.TYPE_INCOME
                    : StatisticsRepository.TYPE_EXPENSE;
            refreshCharts(CategoryRepository.resolveUserId(this));
        });
    }

    private int chartChipIdFor(int type) {
        if (type == CHART_BAR) return R.id.chipBar;
        if (type == CHART_HBAR) return R.id.chipHBar;
        if (type == CHART_LINE) return R.id.chipLine;
        return R.id.chipPie;
    }

    private void openPeriodPicker() {
        int userId = CategoryRepository.resolveUserId(this);
        PeriodPickerDialog.show(this, repository, userId, periodMode,
                selectedYear, selectedMonth, selectedDay,
                new PeriodPickerDialog.Callbacks() {
                    @Override
                    public void onPeriodSelected(int targetPeriodMode, int year, int month, int day) {
                        periodMode = targetPeriodMode;
                        selectedYear = year;
                        selectedMonth = month;
                        selectedDay = day;
                        if (!customCompareMonth) syncDefaultCompareMonth();
                        refreshAll();
                    }

                    @Override
                    public void onTransactionClicked(int transactionId) {
                        openTransactionDetail(transactionId);
                    }
                });
    }

    private void openPrimaryCompareMonthPicker() {
        int userId = CategoryRepository.resolveUserId(this);
        PeriodPickerDialog.showMonthOnly(this, repository, userId, selectedYear, selectedMonth,
                new PeriodPickerDialog.Callbacks() {
                    @Override
                    public void onPeriodSelected(int targetPeriodMode, int year, int month, int day) {
                        selectedYear = year;
                        selectedMonth = month;
                        if (!customCompareMonth) syncDefaultCompareMonth();
                        refreshAll();
                    }

                    @Override
                    public void onTransactionClicked(int transactionId) {
                    }
                });
    }

    private void openCompareMonthPicker() {
        int userId = CategoryRepository.resolveUserId(this);
        PeriodPickerDialog.showMonthOnly(this, repository, userId, compareYear, compareMonth,
                new PeriodPickerDialog.Callbacks() {
                    @Override
                    public void onPeriodSelected(int targetPeriodMode, int year, int month, int day) {
                        compareYear = year;
                        compareMonth = month;
                        customCompareMonth = true;
                        refreshMonthComparison(userId);
                    }

                    @Override
                    public void onTransactionClicked(int transactionId) {
                    }
                });
    }

    private void syncDefaultCompareMonth() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, selectedYear);
        cal.set(Calendar.MONTH, selectedMonth - 1);
        cal.add(Calendar.MONTH, -1);
        compareYear = cal.get(Calendar.YEAR);
        compareMonth = cal.get(Calendar.MONTH) + 1;
    }

    private void shiftPeriod(int delta) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, selectedYear);
        cal.set(Calendar.MONTH, selectedMonth - 1);
        int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        cal.set(Calendar.DAY_OF_MONTH, Math.min(selectedDay, maxDay));

        if (periodMode == StatisticsRepository.PERIOD_DAY) {
            cal.add(Calendar.DAY_OF_MONTH, delta);
        } else if (periodMode == StatisticsRepository.PERIOD_YEAR) {
            cal.add(Calendar.YEAR, delta);
        } else {
            cal.add(Calendar.MONTH, delta);
        }

        selectedYear = cal.get(Calendar.YEAR);
        selectedMonth = cal.get(Calendar.MONTH) + 1;
        selectedDay = cal.get(Calendar.DAY_OF_MONTH);
        if (!customCompareMonth) syncDefaultCompareMonth();
        refreshAll();
    }

    private void refreshAll() {
        int userId = CategoryRepository.resolveUserId(this);

        if (periodMode == StatisticsRepository.PERIOD_DAY) {
            tvMonthLabel.setText(StatisticsRepository.formatDayDisplay(selectedYear, selectedMonth, selectedDay));
        } else if (periodMode == StatisticsRepository.PERIOD_YEAR) {
            tvMonthLabel.setText(StatisticsRepository.formatYearDisplay(selectedYear));
        } else {
            tvMonthLabel.setText(StatisticsRepository.formatMonthDisplay(selectedYear, selectedMonth));
        }

        refreshMonthComparison(userId);
        refreshCharts(userId);
    }

    private void refreshMonthComparison(int userId) {
        tvCompareTargetMonth.setText(StatisticsRepository.formatMonthDisplay(compareYear, compareMonth) + " ▾");
        tvCompareCurrentMonth.setText(StatisticsRepository.formatMonthDisplay(selectedYear, selectedMonth) + " ▾");

        StatisticsRepository.PeriodInsights left = repository.getPeriodInsights(
                userId, StatisticsRepository.PERIOD_MONTH, compareYear, compareMonth, 1);
        StatisticsRepository.PeriodInsights right = repository.getPeriodInsights(
                userId, StatisticsRepository.PERIOD_MONTH, selectedYear, selectedMonth, 1);

        // Cột trái: Tháng đối chiếu (mặc định là tháng trước)
        tvLeftIncome.setText(Money.formatSigned(left.income));
        tvLeftExpense.setText(left.expense > 0 ? Money.formatSigned(-left.expense) : Money.format(0L));
        long leftSaved = left.income - left.expense;
        tvLeftSaved.setText(Money.formatSigned(leftSaved));
        tvLeftSaved.setTextColor(ContextCompat.getColor(
                this, leftSaved >= 0 ? R.color.success_300 : R.color.error_300));
        tvLeftSavedRate.setText(formatSavingRate(left.income, leftSaved));
        tvLeftTxCount.setText(getString(R.string.stat_tx_total_format, left.totalTxCount()));

        // Cột phải: Tháng đang chọn trên lịch + % tăng/giảm so với cột trái
        tvStatIncome.setText(Money.formatSigned(right.income));
        tvStatExpense.setText(right.expense > 0 ? Money.formatSigned(-right.expense) : Money.format(0L));
        long rightSaved = right.income - right.expense;
        tvStatNet.setText(Money.formatSigned(rightSaved));
        tvStatNet.setTextColor(ContextCompat.getColor(
                this, rightSaved >= 0 ? R.color.success_300 : R.color.error_300));
        tvRightSavedRate.setText(formatSavingRate(right.income, rightSaved));
        tvRightTxCount.setText(getString(R.string.stat_tx_total_format, right.totalTxCount()));

        bindCompactDelta(tvIncomeDelta, right.income, left.income, true);
        bindCompactDelta(tvExpenseDelta, right.expense, left.expense, false);
        bindCompactDelta(tvSavedDelta, rightSaved, leftSaved, true);
    }

    private String formatSavingRate(long income, long saved) {
        if (income <= 0) return getString(R.string.stat_saving_rate) + ": —";
        double rate = (saved * 100.0) / income;
        return String.format(Locale.US, "%s: %.1f%%", getString(R.string.stat_saving_rate), rate);
    }

    private void refreshCharts(int userId) {
        boolean isCategoryChart = (selectedChartType == CHART_PIE || selectedChartType == CHART_HBAR);
        chipGroupPieType.setVisibility(isCategoryChart ? View.VISIBLE : View.GONE);

        renderChartCard(dayCard, userId);
        renderChartCard(monthCard, userId);
        renderChartCard(yearCard, userId);

        if (isCategoryChart) {
            List<StatisticsRepository.CategorySlice> slices = repository.getCategoryBreakdownForPeriod(
                    userId, periodMode, selectedYear, selectedMonth, selectedDay, pieType);
            boolean hasSlices = !slices.isEmpty();
            tvPieDetailsHeader.setVisibility(hasSlices ? View.VISIBLE : View.GONE);
            tvPieDetailsHint.setVisibility(hasSlices ? View.VISIBLE : View.GONE);
            rvCategoryStats.setVisibility(hasSlices ? View.VISIBLE : View.GONE);
            categoryAdapter.submitList(hasSlices ? slices : null);
        } else {
            tvPieDetailsHeader.setVisibility(View.GONE);
            tvPieDetailsHint.setVisibility(View.GONE);
            rvCategoryStats.setVisibility(View.GONE);
        }
    }

    private void renderChartCard(ChartCardHolder card, int userId) {
        int mode = card.cardPeriodMode;
        if (mode == StatisticsRepository.PERIOD_DAY) {
            card.tvTitle.setText(getString(R.string.stat_card_day_title,
                    StatisticsRepository.formatDayDisplay(selectedYear, selectedMonth, selectedDay)));
        } else if (mode == StatisticsRepository.PERIOD_YEAR) {
            card.tvTitle.setText(getString(R.string.stat_card_year_title,
                    StatisticsRepository.formatYearDisplay(selectedYear)));
        } else {
            card.tvTitle.setText(getString(R.string.stat_card_month_title,
                    StatisticsRepository.formatMonthDisplay(selectedYear, selectedMonth)));
        }

        card.pieChart.setVisibility(View.GONE);
        card.barChart.setVisibility(View.GONE);
        card.hBarChart.setVisibility(View.GONE);
        card.lineChart.setVisibility(View.GONE);
        card.layoutLegend.setVisibility(View.GONE);
        card.tvEmpty.setVisibility(View.GONE);

        if (selectedChartType == CHART_PIE || selectedChartType == CHART_HBAR) {
            StatisticsRepository.PeriodInsights info =
                    repository.getPeriodInsights(userId, mode, selectedYear, selectedMonth, selectedDay);
            card.tvSubtitle.setText(getString(
                    R.string.stat_card_summary_format, Money.format(info.income), Money.format(info.expense)));

            List<StatisticsRepository.CategorySlice> slices = repository.getCategoryBreakdownForPeriod(
                    userId, mode, selectedYear, selectedMonth, selectedDay, pieType);
            card.lastSlices = slices;
            if (slices.isEmpty()) {
                card.tvEmpty.setVisibility(View.VISIBLE);
                return;
            }
            if (selectedChartType == CHART_PIE) {
                card.pieChart.setVisibility(View.VISIBLE);
                bindPieChart(card.pieChart, slices);
            } else {
                card.hBarChart.setVisibility(View.VISIBLE);
                bindHBarChart(card.hBarChart, slices);
            }
            return;
        }

        if (selectedChartType == CHART_BAR) {
            List<StatisticsRepository.MonthTotal> series = (mode == StatisticsRepository.PERIOD_MONTH)
                    ? repository.getMonthWeeklyBarSeries(userId, selectedYear, selectedMonth)
                    : repository.getBarSeriesForPeriod(userId, mode, selectedYear, selectedMonth, selectedDay);

            long sumInc = 0L;
            long sumExp = 0L;
            for (StatisticsRepository.MonthTotal m : series) {
                sumInc += m.income;
                sumExp += m.expense;
            }
            card.tvSubtitle.setText(getString(
                    R.string.stat_card_summary_format, Money.format(sumInc), Money.format(sumExp)));

            if (sumInc == 0L && sumExp == 0L) {
                card.tvEmpty.setVisibility(View.VISIBLE);
                return;
            }
            card.layoutLegend.setVisibility(View.VISIBLE);
            card.barChart.setVisibility(View.VISIBLE);
            bindGroupedBarChart(card.barChart, series);
            return;
        }

        StatisticsRepository.BalanceTrend trend =
                repository.getBalanceTrendForPeriod(userId, mode, selectedYear, selectedMonth, selectedDay);
        long delta = trend.closingBalance - trend.openingBalance;
        card.tvSubtitle.setText(getString(R.string.stat_card_balance_format,
                Money.format(trend.openingBalance),
                Money.format(trend.closingBalance),
                Money.formatSigned(delta)));

        if (!trend.hasTransactionsInMonth || trend.points.isEmpty()) {
            card.tvEmpty.setVisibility(View.VISIBLE);
            return;
        }
        card.lineChart.setVisibility(View.VISIBLE);
        bindLineChart(card.lineChart, trend);
    }

    private void bindPieChart(PieChart chart, List<StatisticsRepository.CategorySlice> slices) {
        List<PieEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        long total = 0L;
        for (StatisticsRepository.CategorySlice slice : slices) {
            entries.add(new PieEntry(slice.total, slice.name));
            colors.add(CategoryRepository.parseColor(slice.color));
            total += slice.total;
        }

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setSliceSpace(2f);
        dataSet.setSelectionShift(5f);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(10f);
        dataSet.setValueFormatter(new PercentFormatter(chart) {
            @Override
            public String getFormattedValue(float value) {
                return value < 6f ? "" : super.getFormattedValue(value);
            }
        });

        String centerPrefix = StatisticsRepository.TYPE_INCOME.equals(pieType)
                ? getString(R.string.stat_income)
                : getString(R.string.stat_expense);
        chart.setCenterText(centerPrefix + "\n" + Money.format(total));
        chart.setData(new PieData(dataSet));
        chart.highlightValues(null);
        chart.animateY(400);
        chart.invalidate();
    }

    private void bindHBarChart(HorizontalBarChart chart, List<StatisticsRepository.CategorySlice> slices) {
        int n = slices.size();
        List<BarEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            StatisticsRepository.CategorySlice slice = slices.get(n - 1 - i);
            entries.add(new BarEntry(i, slice.total));
            colors.add(CategoryRepository.parseColor(slice.color));
            labels.add(slice.name);
        }

        int chartHeightDp = Math.max(170, n * 40 + 40);
        ViewGroup.LayoutParams lp = chart.getLayoutParams();
        lp.height = Math.round(chartHeightDp * getResources().getDisplayMetrics().density);
        chart.setLayoutParams(lp);

        BarDataSet dataSet = new BarDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setDrawValues(true);
        dataSet.setValueTextColor(ContextCompat.getColor(this, R.color.grey_700));
        dataSet.setValueTextSize(10f);
        dataSet.setValueFormatter(new CompactNonZeroFormatter());

        BarData data = new BarData(dataSet);
        data.setBarWidth(0.58f);

        XAxis xAxis = chart.getXAxis();
        xAxis.setLabelCount(n);
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int idx = Math.round(value);
                if (idx >= 0 && idx < labels.size()) return labels.get(idx);
                return "";
            }
        });

        chart.setData(data);
        chart.animateY(400);
        chart.invalidate();
    }

    private void bindGroupedBarChart(BarChart chart, List<StatisticsRepository.MonthTotal> series) {
        List<BarEntry> incomeEntries = new ArrayList<>();
        List<BarEntry> expenseEntries = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < series.size(); i++) {
            StatisticsRepository.MonthTotal m = series.get(i);
            incomeEntries.add(new BarEntry(i, m.income));
            expenseEntries.add(new BarEntry(i, m.expense));
            labels.add(m.shortLabel);
        }

        int grey700 = ContextCompat.getColor(this, R.color.grey_700);
        boolean showValues = series.size() <= 7;

        BarDataSet incomeSet = new BarDataSet(incomeEntries, getString(R.string.stat_income));
        incomeSet.setColor(ContextCompat.getColor(this, R.color.success_300));
        incomeSet.setDrawValues(showValues);
        incomeSet.setValueTextColor(grey700);
        incomeSet.setValueTextSize(9f);
        incomeSet.setValueFormatter(new CompactNonZeroFormatter());

        BarDataSet expenseSet = new BarDataSet(expenseEntries, getString(R.string.stat_expense));
        expenseSet.setColor(ContextCompat.getColor(this, R.color.error_300));
        expenseSet.setDrawValues(showValues);
        expenseSet.setValueTextColor(grey700);
        expenseSet.setValueTextSize(9f);
        expenseSet.setValueFormatter(new CompactNonZeroFormatter());

        BarData data = new BarData(incomeSet, expenseSet);
        data.setBarWidth(0.34f);

        XAxis xAxis = chart.getXAxis();
        xAxis.setAxisMinimum(0f);
        xAxis.setAxisMaximum(series.size());
        xAxis.setLabelCount(series.size());
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int idx = (int) Math.floor(value);
                if (idx >= 0 && idx < labels.size()) return labels.get(idx);
                return "";
            }
        });

        chart.setData(data);
        chart.groupBars(0f, 0.24f, 0.04f);
        chart.animateY(400);
        chart.invalidate();
    }

    private void bindLineChart(LineChart chart, StatisticsRepository.BalanceTrend trend) {
        List<Entry> entries = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < trend.points.size(); i++) {
            StatisticsRepository.BalancePoint pt = trend.points.get(i);
            entries.add(new Entry(i, pt.balance));
            labels.add(pt.label);
        }

        int primary300 = ContextCompat.getColor(this, R.color.primary_300);
        LineDataSet dataSet = new LineDataSet(entries, getString(R.string.stat_line_title));
        dataSet.setMode(LineDataSet.Mode.LINEAR);
        dataSet.setColor(primary300);
        dataSet.setLineWidth(2.4f);
        dataSet.setCircleColor(primary300);
        dataSet.setCircleHoleColor(ContextCompat.getColor(this, R.color.grey_0));
        dataSet.setCircleRadius(3.5f);
        dataSet.setCircleHoleRadius(1.8f);
        dataSet.setDrawValues(false);
        dataSet.setDrawFilled(true);
        dataSet.setFillColor(ContextCompat.getColor(this, R.color.primary_25));
        dataSet.setFillAlpha(170);
        dataSet.setHighLightColor(primary300);

        XAxis xAxis = chart.getXAxis();
        xAxis.setAxisMinimum(0f);
        xAxis.setAxisMaximum(Math.max(1f, labels.size() - 1));
        xAxis.setLabelCount(Math.min(labels.size(), 6), false);
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int idx = Math.round(value);
                if (idx >= 0 && idx < labels.size()) return labels.get(idx);
                return "";
            }
        });

        chart.setData(new LineData(dataSet));
        chart.animateX(400);
        chart.invalidate();
    }

    private void bindCompactDelta(TextView tv, long rightVal, long leftVal, boolean higherIsGood) {
        if (leftVal <= 0) {
            tv.setText("");
            return;
        }
        double pct = ((rightVal - leftVal) * 100.0) / Math.abs(leftVal);
        if (Math.abs(pct) < 0.05) {
            tv.setText("0%");
            tv.setTextColor(ContextCompat.getColor(this, R.color.grey_500));
            return;
        }
        String arrow = pct > 0 ? "▲ +" : "▼ ";
        tv.setText(String.format(Locale.US, "%s%.1f%%", arrow, pct));
        boolean isGood = higherIsGood ? (pct > 0) : (pct < 0);
        tv.setTextColor(ContextCompat.getColor(this, isGood ? R.color.success_300 : R.color.error_300));
    }

    private void showCategoryTransactionsDialog(StatisticsRepository.CategorySlice slice, int targetMode) {
        int userId = CategoryRepository.resolveUserId(this);
        List<StatisticsRepository.CategoryTxItem> txs = repository.getTransactionsForCategoryInPeriod(
                userId, targetMode, selectedYear, selectedMonth, selectedDay, pieType, slice.categoryId);
        if (txs.isEmpty()) return;

        LayoutInflater inflater = LayoutInflater.from(this);
        View root = inflater.inflate(R.layout.dialog_category_transactions, null);

        int catColor = CategoryRepository.parseColor(slice.color);
        View flIconBg = root.findViewById(R.id.flDialogCatIconBg);
        ImageView ivIcon = root.findViewById(R.id.ivDialogCatIcon);
        flIconBg.setBackgroundTintList(ColorStateList.valueOf(ColorUtils.setAlphaComponent(catColor, 38)));
        ivIcon.setImageResource(CategoryRepository.getIconResId(slice.icon));
        ivIcon.setImageTintList(ColorStateList.valueOf(catColor));

        ((TextView) root.findViewById(R.id.tvDialogCatName)).setText(slice.name);
        String periodText = targetMode == StatisticsRepository.PERIOD_DAY
                ? StatisticsRepository.formatDayDisplay(selectedYear, selectedMonth, selectedDay)
                : (targetMode == StatisticsRepository.PERIOD_YEAR
                ? StatisticsRepository.formatYearDisplay(selectedYear)
                : StatisticsRepository.formatMonthDisplay(selectedYear, selectedMonth));
        ((TextView) root.findViewById(R.id.tvDialogCatMeta)).setText(
                getString(R.string.stat_tx_total_format, txs.size()) + " · " + periodText);

        boolean isIncome = StatisticsRepository.TYPE_INCOME.equals(pieType);
        int amountColor = ContextCompat.getColor(this, isIncome ? R.color.success_300 : R.color.error_300);
        TextView tvTotal = root.findViewById(R.id.tvDialogCatTotal);
        tvTotal.setText(Money.formatSigned(isIncome ? slice.total : -slice.total));
        tvTotal.setTextColor(amountColor);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(root)
                .create();

        LinearLayout listContainer = root.findViewById(R.id.layoutDialogTxList);
        for (StatisticsRepository.CategoryTxItem tx : txs) {
            View row = inflater.inflate(R.layout.item_category_tx, listContainer, false);
            String title = (tx.note != null && !tx.note.trim().isEmpty()) ? tx.note.trim() : slice.name;
            String sub = StatisticsRepository.formatDayMonth(tx.date)
                    + (!tx.walletName.isEmpty() ? " · " + tx.walletName : "");

            ((TextView) row.findViewById(R.id.tvTxTitle)).setText(title);
            ((TextView) row.findViewById(R.id.tvTxSub)).setText(sub);
            TextView tvAmount = row.findViewById(R.id.tvTxAmount);
            tvAmount.setText(Money.formatSigned(isIncome ? tx.amount : -tx.amount));
            tvAmount.setTextColor(amountColor);

            row.setOnClickListener(v -> {
                dialog.dismiss();
                openTransactionDetail(tx.id);
            });
            listContainer.addView(row);
        }

        root.findViewById(R.id.btnDialogClose).setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void openTransactionDetail(int transactionId) {
        Intent intent = new Intent(this, TransactionDetailActivity.class);
        intent.putExtra(MainActivity.EXTRA_TRANSACTION_ID, transactionId);
        startActivity(intent);
    }

    private static class ChartCardHolder {
        final int cardPeriodMode;
        final TextView tvTitle;
        final TextView tvSubtitle;
        final View layoutLegend;
        final PieChart pieChart;
        final BarChart barChart;
        final HorizontalBarChart hBarChart;
        final LineChart lineChart;
        final TextView tvEmpty;
        List<StatisticsRepository.CategorySlice> lastSlices;

        ChartCardHolder(View root, int cardPeriodMode) {
            this.cardPeriodMode = cardPeriodMode;
            tvTitle = root.findViewById(R.id.tvCardTitle);
            tvSubtitle = root.findViewById(R.id.tvCardSubtitle);
            layoutLegend = root.findViewById(R.id.layoutCardLegend);
            pieChart = root.findViewById(R.id.cardPieChart);
            barChart = root.findViewById(R.id.cardBarChart);
            hBarChart = root.findViewById(R.id.cardHBarChart);
            lineChart = root.findViewById(R.id.cardLineChart);
            tvEmpty = root.findViewById(R.id.tvCardEmpty);
        }
    }

    private static class AxisMoneyFormatter extends ValueFormatter {
        @Override
        public String getFormattedValue(float value) {
            return StatisticsRepository.formatAxisMoney(value);
        }
    }

    private static class CompactNonZeroFormatter extends ValueFormatter {
        @Override
        public String getFormattedValue(float value) {
            if (value <= 0f) return "";
            return StatisticsRepository.formatAxisMoney(value);
        }
    }
}
