package com.example.pocketly;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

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
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Thống kê chi tiết theo Ngày / Tháng / Năm, chỉ số nổi bật và 3 biểu đồ (P2-P4 nâng cấp). */
public class StatisticsActivity extends AppCompatActivity {

    private static final String STATE_YEAR = "state_year";
    private static final String STATE_MONTH = "state_month";
    private static final String STATE_DAY = "state_day";
    private static final String STATE_PERIOD = "state_period";
    private static final String STATE_TAB = "state_tab";
    private static final String STATE_PIE_TYPE = "state_pie_type";

    private static final int CHART_PIE = 0;
    private static final int CHART_BAR = 1;
    private static final int CHART_LINE = 2;
    private static final int CHART_RANK = 3;
    private static final int CHART_WEEKDAY = 4;
    private static final int CHART_WALLET = 5;

    private static final String[] WEEKDAY_LABELS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

    private StatisticsRepository repository;
    private CategoryStatAdapter categoryAdapter;

    private TextView tvMonthLabel;
    private TextView tvStatIncome;
    private TextView tvStatExpense;
    private TextView tvIncomeDelta;
    private TextView tvExpenseDelta;
    private TextView tvStatNet;

    private TextView tvSavingRate;
    private TextView tvAvgExpenseLabel;
    private TextView tvAvgExpense;
    private TextView tvTxCount;
    private TextView tvTxCountDetail;
    private View layoutMaxExpense;
    private TextView tvMaxExpense;
    private TextView tvMaxExpenseMeta;

    private View layoutPieSection;
    private View layoutBarSection;
    private View layoutLineSection;
    private View layoutRankSection;
    private View layoutWeekdaySection;
    private View layoutWalletSection;

    private PieChart pieChart;
    private TextView tvPieEmpty;
    private TextView tvPieDetailsHeader;
    private TextView tvPieDetailsHint;
    private RecyclerView rvCategoryStats;

    private TextView tvBarTitle;
    private BarChart barChart;
    private TextView tvBarEmpty;

    private LineChart lineChart;
    private TextView tvLineEmpty;
    private View layoutBalanceMeta;
    private TextView tvOpeningBalance;
    private TextView tvClosingBalance;
    private TextView tvBalanceDelta;

    private HorizontalBarChart rankBarChart;
    private TextView tvRankEmpty;

    private BarChart weekdayBarChart;
    private TextView tvWeekdayPeak;
    private TextView tvWeekdayEmpty;

    private BarChart walletBarChart;
    private TextView tvWalletTop;
    private TextView tvWalletEmpty;

    private int selectedYear;
    private int selectedMonth; // 1..12
    private int selectedDay;   // 1..31
    private int periodMode = StatisticsRepository.PERIOD_MONTH;
    private int selectedTab = CHART_PIE;
    private String pieType = StatisticsRepository.TYPE_EXPENSE;
    private int topExpenseTxId = -1;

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
            selectedTab = savedInstanceState.getInt(STATE_TAB, CHART_PIE);
            pieType = savedInstanceState.getString(STATE_PIE_TYPE, StatisticsRepository.TYPE_EXPENSE);
        }

        repository = new StatisticsRepository(this);
        bindViews();
        configureCharts();
        setupActions();
        applySelectedTabVisibility();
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
        outState.putInt(STATE_TAB, selectedTab);
        outState.putString(STATE_PIE_TYPE, pieType);
    }

    private void bindViews() {
        tvMonthLabel = findViewById(R.id.tvMonthLabel);
        tvStatIncome = findViewById(R.id.tvStatIncome);
        tvStatExpense = findViewById(R.id.tvStatExpense);
        tvIncomeDelta = findViewById(R.id.tvIncomeDelta);
        tvExpenseDelta = findViewById(R.id.tvExpenseDelta);
        tvStatNet = findViewById(R.id.tvStatNet);

        tvSavingRate = findViewById(R.id.tvSavingRate);
        tvAvgExpenseLabel = findViewById(R.id.tvAvgExpenseLabel);
        tvAvgExpense = findViewById(R.id.tvAvgExpense);
        tvTxCount = findViewById(R.id.tvTxCount);
        tvTxCountDetail = findViewById(R.id.tvTxCountDetail);
        layoutMaxExpense = findViewById(R.id.layoutMaxExpense);
        tvMaxExpense = findViewById(R.id.tvMaxExpense);
        tvMaxExpenseMeta = findViewById(R.id.tvMaxExpenseMeta);

        layoutPieSection = findViewById(R.id.layoutPieSection);
        layoutBarSection = findViewById(R.id.layoutBarSection);
        layoutLineSection = findViewById(R.id.layoutLineSection);
        layoutRankSection = findViewById(R.id.layoutRankSection);
        layoutWeekdaySection = findViewById(R.id.layoutWeekdaySection);
        layoutWalletSection = findViewById(R.id.layoutWalletSection);

        pieChart = findViewById(R.id.pieChart);
        tvPieEmpty = findViewById(R.id.tvPieEmpty);
        tvPieDetailsHeader = findViewById(R.id.tvPieDetailsHeader);
        tvPieDetailsHint = findViewById(R.id.tvPieDetailsHint);
        rvCategoryStats = findViewById(R.id.rvCategoryStats);

        tvBarTitle = findViewById(R.id.tvBarTitle);
        barChart = findViewById(R.id.barChart);
        tvBarEmpty = findViewById(R.id.tvBarEmpty);

        lineChart = findViewById(R.id.lineChart);
        tvLineEmpty = findViewById(R.id.tvLineEmpty);
        layoutBalanceMeta = findViewById(R.id.layoutBalanceMeta);
        tvOpeningBalance = findViewById(R.id.tvOpeningBalance);
        tvClosingBalance = findViewById(R.id.tvClosingBalance);
        tvBalanceDelta = findViewById(R.id.tvBalanceDelta);

        rankBarChart = findViewById(R.id.rankBarChart);
        tvRankEmpty = findViewById(R.id.tvRankEmpty);

        weekdayBarChart = findViewById(R.id.weekdayBarChart);
        tvWeekdayPeak = findViewById(R.id.tvWeekdayPeak);
        tvWeekdayEmpty = findViewById(R.id.tvWeekdayEmpty);

        walletBarChart = findViewById(R.id.walletBarChart);
        tvWalletTop = findViewById(R.id.tvWalletTop);
        tvWalletEmpty = findViewById(R.id.tvWalletEmpty);

        categoryAdapter = new CategoryStatAdapter(this::showCategoryTransactionsDialog);
        rvCategoryStats.setLayoutManager(new LinearLayoutManager(this));
        rvCategoryStats.setAdapter(categoryAdapter);
    }

    private void configureCharts() {
        int grey500 = ContextCompat.getColor(this, R.color.grey_500);
        int grey100 = ContextCompat.getColor(this, R.color.grey_100);
        int grey900 = ContextCompat.getColor(this, R.color.grey_900);
        int grey0 = ContextCompat.getColor(this, R.color.grey_0);

        pieChart.getDescription().setEnabled(false);
        pieChart.getLegend().setEnabled(false);
        pieChart.setUsePercentValues(true);
        pieChart.setDrawHoleEnabled(true);
        pieChart.setHoleRadius(56f);
        pieChart.setTransparentCircleRadius(61f);
        pieChart.setHoleColor(grey0);
        pieChart.setDrawEntryLabels(false);
        pieChart.setCenterTextColor(grey900);
        pieChart.setCenterTextSize(13f);
        pieChart.setExtraOffsets(8f, 8f, 8f, 8f);
        pieChart.setNoDataText(getString(R.string.stat_no_month_data));
        pieChart.setNoDataTextColor(grey500);

        barChart.getDescription().setEnabled(false);
        barChart.getLegend().setEnabled(false);
        barChart.setDrawGridBackground(false);
        barChart.setDrawBarShadow(false);
        barChart.setPinchZoom(false);
        barChart.setScaleEnabled(false);
        barChart.setExtraBottomOffset(6f);

        XAxis barX = barChart.getXAxis();
        barX.setPosition(XAxis.XAxisPosition.BOTTOM);
        barX.setGranularity(1f);
        barX.setCenterAxisLabels(true);
        barX.setDrawGridLines(false);
        barX.setTextColor(grey500);
        barX.setTextSize(10f);
        barX.setAxisLineColor(grey100);

        YAxis barLeft = barChart.getAxisLeft();
        barLeft.setAxisMinimum(0f);
        barLeft.setTextColor(grey500);
        barLeft.setTextSize(11f);
        barLeft.setGridColor(grey100);
        barLeft.setAxisLineColor(Color.TRANSPARENT);
        barLeft.setValueFormatter(new AxisMoneyFormatter());
        barChart.getAxisRight().setEnabled(false);

        lineChart.getDescription().setEnabled(false);
        lineChart.getLegend().setEnabled(false);
        lineChart.setDrawGridBackground(false);
        lineChart.setPinchZoom(false);
        lineChart.setScaleEnabled(false);
        lineChart.setExtraBottomOffset(6f);
        lineChart.setExtraRightOffset(12f);

        XAxis lineX = lineChart.getXAxis();
        lineX.setPosition(XAxis.XAxisPosition.BOTTOM);
        lineX.setGranularity(1f);
        lineX.setDrawGridLines(false);
        lineX.setTextColor(grey500);
        lineX.setTextSize(11f);
        lineX.setAxisLineColor(grey100);

        YAxis lineLeft = lineChart.getAxisLeft();
        lineLeft.setTextColor(grey500);
        lineLeft.setTextSize(11f);
        lineLeft.setGridColor(grey100);
        lineLeft.setAxisLineColor(Color.TRANSPARENT);
        lineLeft.setValueFormatter(new AxisMoneyFormatter());
        lineChart.getAxisRight().setEnabled(false);

        configureRankChart(grey500, grey100);
        configureSimpleBarChart(weekdayBarChart, grey500, grey100, false);
        configureSimpleBarChart(walletBarChart, grey500, grey100, true);
    }

    private void configureRankChart(int grey500, int grey100) {
        rankBarChart.getDescription().setEnabled(false);
        rankBarChart.getLegend().setEnabled(false);
        rankBarChart.setDrawGridBackground(false);
        rankBarChart.setDrawBarShadow(false);
        rankBarChart.setDrawValueAboveBar(true);
        rankBarChart.setPinchZoom(false);
        rankBarChart.setScaleEnabled(false);
        rankBarChart.setExtraRightOffset(32f);

        XAxis x = rankBarChart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setGranularity(1f);
        x.setDrawGridLines(false);
        x.setDrawAxisLine(false);
        x.setTextColor(grey500);
        x.setTextSize(11f);

        rankBarChart.getAxisLeft().setAxisMinimum(0f);
        rankBarChart.getAxisLeft().setEnabled(false);

        YAxis bottom = rankBarChart.getAxisRight();
        bottom.setAxisMinimum(0f);
        bottom.setTextColor(grey500);
        bottom.setTextSize(10f);
        bottom.setGridColor(grey100);
        bottom.setAxisLineColor(Color.TRANSPARENT);
        bottom.setValueFormatter(new AxisMoneyFormatter());
    }

    private void configureSimpleBarChart(BarChart chart, int grey500, int grey100, boolean grouped) {
        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.setDrawGridBackground(false);
        chart.setDrawBarShadow(false);
        chart.setPinchZoom(false);
        chart.setScaleEnabled(false);
        chart.setExtraBottomOffset(6f);

        XAxis x = chart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setGranularity(1f);
        x.setCenterAxisLabels(grouped);
        x.setDrawGridLines(false);
        x.setTextColor(grey500);
        x.setTextSize(11f);
        x.setAxisLineColor(grey100);

        YAxis left = chart.getAxisLeft();
        left.setAxisMinimum(0f);
        left.setTextColor(grey500);
        left.setTextSize(11f);
        left.setGridColor(grey100);
        left.setAxisLineColor(Color.TRANSPARENT);
        left.setValueFormatter(new AxisMoneyFormatter());
        chart.getAxisRight().setEnabled(false);
    }

    private void setupActions() {
        findViewById(R.id.btnOpenReport).setOnClickListener(v ->
                startActivity(new Intent(this, ReportActivity.class)));

        ImageButton btnPrev = findViewById(R.id.btnPrevMonth);
        ImageButton btnNext = findViewById(R.id.btnNextMonth);
        btnPrev.setOnClickListener(v -> shiftPeriod(-1));
        btnNext.setOnClickListener(v -> shiftPeriod(1));

        findViewById(R.id.layoutPeriodPicker).setOnClickListener(v -> openPeriodPicker());

        layoutMaxExpense.setOnClickListener(v -> {
            if (topExpenseTxId != -1) {
                openTransactionDetail(topExpenseTxId);
            }
        });

        ChipGroup chipGroupChart = findViewById(R.id.chipGroupChart);
        chipGroupChart.check(chartChipIdFor(selectedTab));
        chipGroupChart.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipRank)) {
                selectedTab = CHART_RANK;
            } else if (checkedIds.contains(R.id.chipBar)) {
                selectedTab = CHART_BAR;
            } else if (checkedIds.contains(R.id.chipLine)) {
                selectedTab = CHART_LINE;
            } else if (checkedIds.contains(R.id.chipWeekday)) {
                selectedTab = CHART_WEEKDAY;
            } else if (checkedIds.contains(R.id.chipWallet)) {
                selectedTab = CHART_WALLET;
            } else {
                selectedTab = CHART_PIE;
            }
            applySelectedTabVisibility();
            refreshAll();
        });

        ChipGroup chipGroupPieType = findViewById(R.id.chipGroupPieType);
        ChipGroup chipGroupRankType = findViewById(R.id.chipGroupRankType);
        boolean isIncomeType = StatisticsRepository.TYPE_INCOME.equals(pieType);
        chipGroupPieType.check(isIncomeType ? R.id.chipPieIncome : R.id.chipPieExpense);
        chipGroupRankType.check(isIncomeType ? R.id.chipRankIncome : R.id.chipRankExpense);

        chipGroupPieType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            String next = checkedIds.contains(R.id.chipPieIncome)
                    ? StatisticsRepository.TYPE_INCOME
                    : StatisticsRepository.TYPE_EXPENSE;
            if (!next.equals(pieType)) {
                pieType = next;
                chipGroupRankType.check(StatisticsRepository.TYPE_INCOME.equals(pieType)
                        ? R.id.chipRankIncome : R.id.chipRankExpense);
            }
            loadPieChart(CategoryRepository.resolveUserId(this));
        });

        chipGroupRankType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            String next = checkedIds.contains(R.id.chipRankIncome)
                    ? StatisticsRepository.TYPE_INCOME
                    : StatisticsRepository.TYPE_EXPENSE;
            if (!next.equals(pieType)) {
                pieType = next;
                chipGroupPieType.check(StatisticsRepository.TYPE_INCOME.equals(pieType)
                        ? R.id.chipPieIncome : R.id.chipPieExpense);
            }
            loadRankChart(CategoryRepository.resolveUserId(this));
        });
    }

    private int chartChipIdFor(int tab) {
        if (tab == CHART_RANK) return R.id.chipRank;
        if (tab == CHART_BAR) return R.id.chipBar;
        if (tab == CHART_LINE) return R.id.chipLine;
        if (tab == CHART_WEEKDAY) return R.id.chipWeekday;
        if (tab == CHART_WALLET) return R.id.chipWallet;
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
                        refreshAll();
                    }

                    @Override
                    public void onTransactionClicked(int transactionId) {
                        openTransactionDetail(transactionId);
                    }
                });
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
        refreshAll();
    }

    private void applySelectedTabVisibility() {
        layoutPieSection.setVisibility(selectedTab == CHART_PIE ? View.VISIBLE : View.GONE);
        layoutRankSection.setVisibility(selectedTab == CHART_RANK ? View.VISIBLE : View.GONE);
        layoutBarSection.setVisibility(selectedTab == CHART_BAR ? View.VISIBLE : View.GONE);
        layoutLineSection.setVisibility(selectedTab == CHART_LINE ? View.VISIBLE : View.GONE);
        layoutWeekdaySection.setVisibility(selectedTab == CHART_WEEKDAY ? View.VISIBLE : View.GONE);
        layoutWalletSection.setVisibility(selectedTab == CHART_WALLET ? View.VISIBLE : View.GONE);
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

        StatisticsRepository.PeriodInsights info =
                repository.getPeriodInsights(userId, periodMode, selectedYear, selectedMonth, selectedDay);

        tvStatIncome.setText(Money.formatSigned(info.income));
        tvStatExpense.setText(info.expense > 0 ? Money.formatSigned(-info.expense) : Money.format(0L));

        bindDelta(tvIncomeDelta, info.income, info.prevIncome, true);
        bindDelta(tvExpenseDelta, info.expense, info.prevExpense, false);

        long net = info.income - info.expense;
        tvStatNet.setText(Money.formatSigned(net));
        tvStatNet.setTextColor(ContextCompat.getColor(
                this, net >= 0 ? R.color.success_300 : R.color.error_300));

        renderInsightsCard(info);

        if (selectedTab == CHART_PIE) {
            loadPieChart(userId);
        } else if (selectedTab == CHART_RANK) {
            loadRankChart(userId);
        } else if (selectedTab == CHART_BAR) {
            loadBarChart(userId);
        } else if (selectedTab == CHART_LINE) {
            loadLineChart(userId);
        } else if (selectedTab == CHART_WEEKDAY) {
            loadWeekdayChart(userId);
        } else {
            loadWalletChart(userId);
        }
    }

    private void bindDelta(TextView tv, long current, long previous, boolean higherIsGood) {
        if (previous <= 0) {
            if (current <= 0) {
                tv.setText(R.string.stat_delta_flat);
                tv.setTextColor(ContextCompat.getColor(this, R.color.grey_500));
            } else {
                tv.setText(R.string.stat_delta_from_zero);
                int color = higherIsGood ? R.color.success_300 : R.color.error_300;
                tv.setTextColor(ContextCompat.getColor(this, color));
            }
            return;
        }

        double pct = ((current - previous) * 100.0) / previous;
        if (Math.abs(pct) < 0.05) {
            tv.setText(R.string.stat_delta_flat);
            tv.setTextColor(ContextCompat.getColor(this, R.color.grey_500));
            return;
        }

        String arrow = pct > 0 ? "▲ +" : "▼ ";
        tv.setText(String.format(Locale.US, "%s%.1f%% %s", arrow, pct, getString(R.string.stat_vs_prev)));
        boolean isGood = higherIsGood ? (pct > 0) : (pct < 0);
        tv.setTextColor(ContextCompat.getColor(this, isGood ? R.color.success_300 : R.color.error_300));
    }

    private void renderInsightsCard(StatisticsRepository.PeriodInsights info) {
        if (info.income <= 0) {
            tvSavingRate.setText("—");
            tvSavingRate.setTextColor(ContextCompat.getColor(this, R.color.grey_500));
        } else {
            double rate = ((info.income - info.expense) * 100.0) / info.income;
            tvSavingRate.setText(String.format(Locale.US, "%.1f%%", rate));
            int rateColor = rate >= 20.0 ? R.color.success_300
                    : (rate >= 0.0 ? R.color.warning_300 : R.color.error_300);
            tvSavingRate.setTextColor(ContextCompat.getColor(this, rateColor));
        }

        if (periodMode == StatisticsRepository.PERIOD_DAY) {
            tvAvgExpenseLabel.setText(R.string.stat_avg_per_tx);
        } else if (periodMode == StatisticsRepository.PERIOD_YEAR) {
            tvAvgExpenseLabel.setText(R.string.stat_avg_per_month);
        } else {
            tvAvgExpenseLabel.setText(R.string.stat_avg_per_day);
        }
        tvAvgExpense.setText(Money.format(info.avgExpensePerUnit));

        tvTxCount.setText(getString(R.string.stat_tx_total_format, info.totalTxCount()));
        tvTxCountDetail.setText(getString(R.string.stat_tx_split_format, info.incomeCount, info.expenseCount));

        topExpenseTxId = info.topExpenseTxId;
        if (info.topExpenseTxId == -1) {
            tvMaxExpense.setText("—");
            tvMaxExpenseMeta.setText(R.string.stat_none);
        } else {
            tvMaxExpense.setText(Money.format(info.topExpenseAmount));
            tvMaxExpenseMeta.setText(info.topExpenseCategory + " · "
                    + StatisticsRepository.formatDayMonth(info.topExpenseDate));
        }
    }

    private void loadPieChart(int userId) {
        List<StatisticsRepository.CategorySlice> slices = repository.getCategoryBreakdownForPeriod(
                userId, periodMode, selectedYear, selectedMonth, selectedDay, pieType);

        if (slices.isEmpty()) {
            pieChart.clear();
            pieChart.setVisibility(View.GONE);
            tvPieEmpty.setVisibility(View.VISIBLE);
            tvPieDetailsHeader.setVisibility(View.GONE);
            tvPieDetailsHint.setVisibility(View.GONE);
            rvCategoryStats.setVisibility(View.GONE);
            categoryAdapter.submitList(null);
            return;
        }

        pieChart.setVisibility(View.VISIBLE);
        tvPieEmpty.setVisibility(View.GONE);
        tvPieDetailsHeader.setVisibility(View.VISIBLE);
        tvPieDetailsHint.setVisibility(View.VISIBLE);
        rvCategoryStats.setVisibility(View.VISIBLE);
        categoryAdapter.submitList(slices);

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
        dataSet.setSelectionShift(6f);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(11f);
        dataSet.setValueFormatter(new PercentFormatter(pieChart) {
            @Override
            public String getFormattedValue(float value) {
                return value < 6f ? "" : super.getFormattedValue(value);
            }
        });

        String centerPrefix = StatisticsRepository.TYPE_INCOME.equals(pieType)
                ? getString(R.string.stat_income)
                : getString(R.string.stat_expense);
        pieChart.setCenterText(centerPrefix + "\n" + Money.format(total));
        pieChart.setData(new PieData(dataSet));
        pieChart.highlightValues(null);
        pieChart.animateY(450);
        pieChart.invalidate();
    }

    private void showCategoryTransactionsDialog(StatisticsRepository.CategorySlice slice) {
        int userId = CategoryRepository.resolveUserId(this);
        List<StatisticsRepository.CategoryTxItem> txs = repository.getTransactionsForCategoryInPeriod(
                userId, periodMode, selectedYear, selectedMonth, selectedDay, pieType, slice.categoryId);
        if (txs.isEmpty()) return;

        String[] lines = new String[txs.size()];
        for (int i = 0; i < txs.size(); i++) {
            StatisticsRepository.CategoryTxItem tx = txs.get(i);
            String desc = (tx.note != null && !tx.note.trim().isEmpty()) ? tx.note.trim() : slice.name;
            String walletPart = !tx.walletName.isEmpty() ? " (" + tx.walletName + ")" : "";
            lines[i] = StatisticsRepository.formatDayMonth(tx.date) + " · " + desc + walletPart
                    + "\n" + Money.format(tx.amount);
        }

        new AlertDialog.Builder(this)
                .setTitle(slice.name + " · " + Money.format(slice.total))
                .setItems(lines, (dialog, which) -> openTransactionDetail(txs.get(which).id))
                .setPositiveButton(R.string.stat_close, null)
                .show();
    }

    private void openTransactionDetail(int transactionId) {
        Intent intent = new Intent(this, TransactionDetailActivity.class);
        intent.putExtra(MainActivity.EXTRA_TRANSACTION_ID, transactionId);
        startActivity(intent);
    }

    private void loadBarChart(int userId) {
        if (periodMode == StatisticsRepository.PERIOD_DAY) {
            tvBarTitle.setText(R.string.stat_bar_title_7days);
        } else if (periodMode == StatisticsRepository.PERIOD_YEAR) {
            tvBarTitle.setText(getString(R.string.stat_bar_title_year, selectedYear));
        } else {
            tvBarTitle.setText(R.string.stat_bar_title);
        }

        List<StatisticsRepository.MonthTotal> series =
                repository.getBarSeriesForPeriod(userId, periodMode, selectedYear, selectedMonth, selectedDay);

        boolean hasAnyData = false;
        List<BarEntry> incomeEntries = new ArrayList<>();
        List<BarEntry> expenseEntries = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        for (int i = 0; i < series.size(); i++) {
            StatisticsRepository.MonthTotal m = series.get(i);
            if (m.income > 0 || m.expense > 0) hasAnyData = true;
            incomeEntries.add(new BarEntry(i, m.income));
            expenseEntries.add(new BarEntry(i, m.expense));
            labels.add(m.shortLabel);
        }

        if (!hasAnyData) {
            barChart.clear();
            barChart.setVisibility(View.GONE);
            tvBarEmpty.setVisibility(View.VISIBLE);
            return;
        }

        barChart.setVisibility(View.VISIBLE);
        tvBarEmpty.setVisibility(View.GONE);

        int incomeColor = ContextCompat.getColor(this, R.color.success_300);
        int expenseColor = ContextCompat.getColor(this, R.color.error_300);
        int grey700 = ContextCompat.getColor(this, R.color.grey_700);
        boolean showBarValues = series.size() <= 7;

        BarDataSet incomeSet = new BarDataSet(incomeEntries, getString(R.string.stat_income));
        incomeSet.setColor(incomeColor);
        incomeSet.setDrawValues(showBarValues);
        incomeSet.setValueTextColor(grey700);
        incomeSet.setValueTextSize(9f);
        incomeSet.setValueFormatter(new CompactNonZeroFormatter());

        BarDataSet expenseSet = new BarDataSet(expenseEntries, getString(R.string.stat_expense));
        expenseSet.setColor(expenseColor);
        expenseSet.setDrawValues(showBarValues);
        expenseSet.setValueTextColor(grey700);
        expenseSet.setValueTextSize(9f);
        expenseSet.setValueFormatter(new CompactNonZeroFormatter());

        float groupSpace = 0.24f;
        float barSpace = 0.04f;
        float barWidth = 0.34f;

        BarData data = new BarData(incomeSet, expenseSet);
        data.setBarWidth(barWidth);

        XAxis xAxis = barChart.getXAxis();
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

        barChart.setData(data);
        barChart.groupBars(0f, groupSpace, barSpace);
        barChart.animateY(450);
        barChart.invalidate();
    }

    private void loadLineChart(int userId) {
        StatisticsRepository.BalanceTrend trend = repository.getBalanceTrendForPeriod(
                userId, periodMode, selectedYear, selectedMonth, selectedDay);

        tvOpeningBalance.setText(Money.format(trend.openingBalance));
        tvClosingBalance.setText(Money.format(trend.closingBalance));
        int closingColor = trend.closingBalance < 0 ? R.color.error_300 : R.color.primary_300;
        tvClosingBalance.setTextColor(ContextCompat.getColor(this, closingColor));

        long delta = trend.closingBalance - trend.openingBalance;
        tvBalanceDelta.setText(getString(R.string.stat_balance_delta_format, Money.formatSigned(delta)));
        tvBalanceDelta.setTextColor(ContextCompat.getColor(
                this, delta >= 0 ? R.color.success_300 : R.color.error_300));

        if (!trend.hasTransactionsInMonth || trend.points.isEmpty()) {
            lineChart.clear();
            lineChart.setVisibility(View.GONE);
            tvLineEmpty.setVisibility(View.VISIBLE);
            layoutBalanceMeta.setVisibility(View.VISIBLE);
            return;
        }

        lineChart.setVisibility(View.VISIBLE);
        tvLineEmpty.setVisibility(View.GONE);
        layoutBalanceMeta.setVisibility(View.VISIBLE);

        List<Entry> entries = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < trend.points.size(); i++) {
            StatisticsRepository.BalancePoint pt = trend.points.get(i);
            entries.add(new Entry(i, pt.balance));
            labels.add(pt.label);
        }

        int primary300 = ContextCompat.getColor(this, R.color.primary_300);
        int primary25 = ContextCompat.getColor(this, R.color.primary_25);

        LineDataSet dataSet = new LineDataSet(entries, getString(R.string.stat_line_title));
        dataSet.setMode(LineDataSet.Mode.LINEAR);
        dataSet.setColor(primary300);
        dataSet.setLineWidth(2.5f);
        dataSet.setCircleColor(primary300);
        dataSet.setCircleHoleColor(ContextCompat.getColor(this, R.color.grey_0));
        dataSet.setCircleRadius(4f);
        dataSet.setCircleHoleRadius(2f);
        dataSet.setDrawValues(false);
        dataSet.setDrawFilled(true);
        dataSet.setFillColor(primary25);
        dataSet.setFillAlpha(170);
        dataSet.setHighLightColor(primary300);

        XAxis xAxis = lineChart.getXAxis();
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

        lineChart.setData(new LineData(dataSet));
        lineChart.animateX(450);
        lineChart.invalidate();
    }

    private void loadRankChart(int userId) {
        List<StatisticsRepository.CategorySlice> slices = repository.getCategoryBreakdownForPeriod(
                userId, periodMode, selectedYear, selectedMonth, selectedDay, pieType);

        if (slices.isEmpty()) {
            rankBarChart.clear();
            rankBarChart.setVisibility(View.GONE);
            tvRankEmpty.setVisibility(View.VISIBLE);
            return;
        }

        rankBarChart.setVisibility(View.VISIBLE);
        tvRankEmpty.setVisibility(View.GONE);

        // HorizontalBarChart vẽ từ dưới lên nên đảo ngược để danh mục lớn nhất nằm trên cùng.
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

        int chartHeightDp = Math.max(200, n * 44 + 48);
        ViewGroup.LayoutParams lp = rankBarChart.getLayoutParams();
        lp.height = Math.round(chartHeightDp * getResources().getDisplayMetrics().density);
        rankBarChart.setLayoutParams(lp);

        BarDataSet dataSet = new BarDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setDrawValues(true);
        dataSet.setValueTextColor(ContextCompat.getColor(this, R.color.grey_700));
        dataSet.setValueTextSize(10f);
        dataSet.setValueFormatter(new CompactNonZeroFormatter());

        BarData data = new BarData(dataSet);
        data.setBarWidth(0.58f);

        XAxis xAxis = rankBarChart.getXAxis();
        xAxis.setLabelCount(n);
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int idx = Math.round(value);
                if (idx >= 0 && idx < labels.size()) return labels.get(idx);
                return "";
            }
        });

        rankBarChart.setData(data);
        rankBarChart.animateY(450);
        rankBarChart.invalidate();
    }

    private void loadWeekdayChart(int userId) {
        long[] totals = repository.getWeekdayExpensesForPeriod(
                userId, periodMode, selectedYear, selectedMonth, selectedDay);

        long maxVal = 0L;
        int peakIdx = -1;
        for (int i = 0; i < totals.length; i++) {
            if (totals[i] > maxVal) {
                maxVal = totals[i];
                peakIdx = i;
            }
        }

        if (maxVal <= 0L) {
            weekdayBarChart.clear();
            weekdayBarChart.setVisibility(View.GONE);
            tvWeekdayPeak.setVisibility(View.GONE);
            tvWeekdayEmpty.setVisibility(View.VISIBLE);
            return;
        }

        weekdayBarChart.setVisibility(View.VISIBLE);
        tvWeekdayPeak.setVisibility(View.VISIBLE);
        tvWeekdayEmpty.setVisibility(View.GONE);
        tvWeekdayPeak.setText(getString(
                R.string.stat_weekday_peak_format, WEEKDAY_LABELS[peakIdx], Money.format(maxVal)));

        int normalColor = ContextCompat.getColor(this, R.color.primary_200);
        int peakColor = ContextCompat.getColor(this, R.color.error_300);

        List<BarEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (int i = 0; i < totals.length; i++) {
            entries.add(new BarEntry(i, totals[i]));
            colors.add(i == peakIdx ? peakColor : normalColor);
        }

        BarDataSet dataSet = new BarDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setDrawValues(true);
        dataSet.setValueTextColor(ContextCompat.getColor(this, R.color.grey_700));
        dataSet.setValueTextSize(9f);
        dataSet.setValueFormatter(new CompactNonZeroFormatter());

        BarData data = new BarData(dataSet);
        data.setBarWidth(0.55f);

        XAxis xAxis = weekdayBarChart.getXAxis();
        xAxis.setAxisMinimum(-0.5f);
        xAxis.setAxisMaximum(6.5f);
        xAxis.setLabelCount(7);
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int idx = Math.round(value);
                if (idx >= 0 && idx < WEEKDAY_LABELS.length) return WEEKDAY_LABELS[idx];
                return "";
            }
        });

        weekdayBarChart.setData(data);
        weekdayBarChart.animateY(450);
        weekdayBarChart.invalidate();
    }

    private void loadWalletChart(int userId) {
        List<StatisticsRepository.WalletStat> wallets = repository.getWalletBreakdownForPeriod(
                userId, periodMode, selectedYear, selectedMonth, selectedDay);

        if (wallets.isEmpty()) {
            walletBarChart.clear();
            walletBarChart.setVisibility(View.GONE);
            tvWalletTop.setVisibility(View.GONE);
            tvWalletEmpty.setVisibility(View.VISIBLE);
            return;
        }

        walletBarChart.setVisibility(View.VISIBLE);
        tvWalletTop.setVisibility(View.VISIBLE);
        tvWalletEmpty.setVisibility(View.GONE);

        StatisticsRepository.WalletStat topWallet = wallets.get(0);
        tvWalletTop.setText(getString(R.string.stat_wallet_top_format, topWallet.name, topWallet.txCount));

        List<BarEntry> incomeEntries = new ArrayList<>();
        List<BarEntry> expenseEntries = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < wallets.size(); i++) {
            StatisticsRepository.WalletStat w = wallets.get(i);
            incomeEntries.add(new BarEntry(i, w.income));
            expenseEntries.add(new BarEntry(i, w.expense));
            labels.add(w.name);
        }

        int grey700 = ContextCompat.getColor(this, R.color.grey_700);
        BarDataSet incomeSet = new BarDataSet(incomeEntries, getString(R.string.stat_income));
        incomeSet.setColor(ContextCompat.getColor(this, R.color.success_300));
        incomeSet.setDrawValues(true);
        incomeSet.setValueTextColor(grey700);
        incomeSet.setValueTextSize(9f);
        incomeSet.setValueFormatter(new CompactNonZeroFormatter());

        BarDataSet expenseSet = new BarDataSet(expenseEntries, getString(R.string.stat_expense));
        expenseSet.setColor(ContextCompat.getColor(this, R.color.error_300));
        expenseSet.setDrawValues(true);
        expenseSet.setValueTextColor(grey700);
        expenseSet.setValueTextSize(9f);
        expenseSet.setValueFormatter(new CompactNonZeroFormatter());

        float groupSpace = 0.24f;
        float barSpace = 0.04f;
        float barWidth = 0.34f;

        BarData data = new BarData(incomeSet, expenseSet);
        data.setBarWidth(barWidth);

        XAxis xAxis = walletBarChart.getXAxis();
        xAxis.setAxisMinimum(0f);
        xAxis.setAxisMaximum(wallets.size());
        xAxis.setLabelCount(wallets.size());
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int idx = (int) Math.floor(value);
                if (idx >= 0 && idx < labels.size()) return labels.get(idx);
                return "";
            }
        });

        walletBarChart.setData(data);
        walletBarChart.groupBars(0f, groupSpace, barSpace);
        walletBarChart.animateY(450);
        walletBarChart.invalidate();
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
