package com.example.pocketly;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.mikephil.charting.charts.BarChart;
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

/** Thống kê và 3 biểu đồ: Tròn (P2), Cột 6 tháng (P3), Đường số dư (P4) - Phúc phụ trách. */
public class StatisticsActivity extends AppCompatActivity {

    private static final String STATE_YEAR = "state_year";
    private static final String STATE_MONTH = "state_month";
    private static final String STATE_TAB = "state_tab";
    private static final String STATE_PIE_TYPE = "state_pie_type";

    private static final int CHART_PIE = 0;
    private static final int CHART_BAR = 1;
    private static final int CHART_LINE = 2;
    private static final int BAR_MONTH_COUNT = 6;

    private StatisticsRepository repository;
    private CategoryStatAdapter categoryAdapter;

    private TextView tvMonthLabel;
    private TextView tvStatIncome;
    private TextView tvStatExpense;
    private TextView tvStatNet;

    private View layoutPieSection;
    private View layoutBarSection;
    private View layoutLineSection;
    private View cardSeedDemo;

    private PieChart pieChart;
    private TextView tvPieEmpty;
    private TextView tvPieDetailsHeader;
    private RecyclerView rvCategoryStats;

    private BarChart barChart;
    private TextView tvBarEmpty;

    private LineChart lineChart;
    private TextView tvLineEmpty;
    private View layoutBalanceMeta;
    private TextView tvOpeningBalance;
    private TextView tvClosingBalance;

    private int selectedYear;
    private int selectedMonth; // 1..12
    private int selectedTab = CHART_PIE;
    private String pieType = StatisticsRepository.TYPE_EXPENSE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_statistics);
        BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_STATISTICS);

        Calendar now = Calendar.getInstance();
        selectedYear = now.get(Calendar.YEAR);
        selectedMonth = now.get(Calendar.MONTH) + 1;

        if (savedInstanceState != null) {
            selectedYear = savedInstanceState.getInt(STATE_YEAR, selectedYear);
            selectedMonth = savedInstanceState.getInt(STATE_MONTH, selectedMonth);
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
        outState.putInt(STATE_TAB, selectedTab);
        outState.putString(STATE_PIE_TYPE, pieType);
    }

    private void bindViews() {
        tvMonthLabel = findViewById(R.id.tvMonthLabel);
        tvStatIncome = findViewById(R.id.tvStatIncome);
        tvStatExpense = findViewById(R.id.tvStatExpense);
        tvStatNet = findViewById(R.id.tvStatNet);

        layoutPieSection = findViewById(R.id.layoutPieSection);
        layoutBarSection = findViewById(R.id.layoutBarSection);
        layoutLineSection = findViewById(R.id.layoutLineSection);
        cardSeedDemo = findViewById(R.id.cardSeedDemo);

        pieChart = findViewById(R.id.pieChart);
        tvPieEmpty = findViewById(R.id.tvPieEmpty);
        tvPieDetailsHeader = findViewById(R.id.tvPieDetailsHeader);
        rvCategoryStats = findViewById(R.id.rvCategoryStats);

        barChart = findViewById(R.id.barChart);
        tvBarEmpty = findViewById(R.id.tvBarEmpty);

        lineChart = findViewById(R.id.lineChart);
        tvLineEmpty = findViewById(R.id.tvLineEmpty);
        layoutBalanceMeta = findViewById(R.id.layoutBalanceMeta);
        tvOpeningBalance = findViewById(R.id.tvOpeningBalance);
        tvClosingBalance = findViewById(R.id.tvClosingBalance);

        categoryAdapter = new CategoryStatAdapter();
        rvCategoryStats.setLayoutManager(new LinearLayoutManager(this));
        rvCategoryStats.setAdapter(categoryAdapter);
    }

    private void configureCharts() {
        int grey500 = ContextCompat.getColor(this, R.color.grey_500);
        int grey100 = ContextCompat.getColor(this, R.color.grey_100);
        int grey900 = ContextCompat.getColor(this, R.color.grey_900);

        // --- P2: PieChart ---
        pieChart.getDescription().setEnabled(false);
        pieChart.getLegend().setEnabled(false);
        pieChart.setUsePercentValues(true);
        pieChart.setDrawHoleEnabled(true);
        pieChart.setHoleRadius(56f);
        pieChart.setTransparentCircleRadius(61f);
        pieChart.setHoleColor(Color.WHITE);
        pieChart.setDrawEntryLabels(false);
        pieChart.setCenterTextColor(grey900);
        pieChart.setCenterTextSize(13f);
        pieChart.setExtraOffsets(8f, 8f, 8f, 8f);
        pieChart.setNoDataText(getString(R.string.stat_no_month_data));
        pieChart.setNoDataTextColor(grey500);

        // --- P3: BarChart ---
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
        barX.setTextSize(11f);
        barX.setAxisLineColor(grey100);

        YAxis barLeft = barChart.getAxisLeft();
        barLeft.setAxisMinimum(0f);
        barLeft.setTextColor(grey500);
        barLeft.setTextSize(11f);
        barLeft.setGridColor(grey100);
        barLeft.setAxisLineColor(Color.TRANSPARENT);
        barLeft.setValueFormatter(new AxisMoneyFormatter());
        barChart.getAxisRight().setEnabled(false);

        // --- P4: LineChart ---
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
    }

    private void setupActions() {
        ImageButton btnPrev = findViewById(R.id.btnPrevMonth);
        ImageButton btnNext = findViewById(R.id.btnNextMonth);

        btnPrev.setOnClickListener(v -> shiftMonth(-1));
        btnNext.setOnClickListener(v -> shiftMonth(1));

        ChipGroup chipGroupChart = findViewById(R.id.chipGroupChart);
        if (selectedTab == CHART_BAR) {
            chipGroupChart.check(R.id.chipBar);
        } else if (selectedTab == CHART_LINE) {
            chipGroupChart.check(R.id.chipLine);
        } else {
            chipGroupChart.check(R.id.chipPie);
        }
        chipGroupChart.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipBar)) {
                selectedTab = CHART_BAR;
            } else if (checkedIds.contains(R.id.chipLine)) {
                selectedTab = CHART_LINE;
            } else {
                selectedTab = CHART_PIE;
            }
            applySelectedTabVisibility();
            refreshAll();
        });

        ChipGroup chipGroupPieType = findViewById(R.id.chipGroupPieType);
        if (StatisticsRepository.TYPE_INCOME.equals(pieType)) {
            chipGroupPieType.check(R.id.chipPieIncome);
        } else {
            chipGroupPieType.check(R.id.chipPieExpense);
        }
        chipGroupPieType.setOnCheckedStateChangeListener((group, checkedIds) -> {
            pieType = checkedIds.contains(R.id.chipPieIncome)
                    ? StatisticsRepository.TYPE_INCOME
                    : StatisticsRepository.TYPE_EXPENSE;
            loadPieChart(CategoryRepository.resolveUserId(this));
        });

        Button btnSeedDemo = findViewById(R.id.btnSeedDemo);
        btnSeedDemo.setOnClickListener(v -> {
            int userId = CategoryRepository.resolveUserId(this);
            if (repository.seedMultiMonthDemoIfEmpty(userId)) {
                Toast.makeText(this, R.string.stat_seed_demo_done, Toast.LENGTH_SHORT).show();
                refreshAll();
            }
        });
    }

    private void shiftMonth(int delta) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, selectedYear);
        cal.set(Calendar.MONTH, selectedMonth - 1);
        cal.add(Calendar.MONTH, delta);
        selectedYear = cal.get(Calendar.YEAR);
        selectedMonth = cal.get(Calendar.MONTH) + 1;
        refreshAll();
    }

    private void applySelectedTabVisibility() {
        layoutPieSection.setVisibility(selectedTab == CHART_PIE ? View.VISIBLE : View.GONE);
        layoutBarSection.setVisibility(selectedTab == CHART_BAR ? View.VISIBLE : View.GONE);
        layoutLineSection.setVisibility(selectedTab == CHART_LINE ? View.VISIBLE : View.GONE);
    }

    private void refreshAll() {
        int userId = CategoryRepository.resolveUserId(this);
        tvMonthLabel.setText(StatisticsRepository.formatMonthDisplay(selectedYear, selectedMonth));

        // 1. Tóm tắt tháng đang chọn
        StatisticsRepository.MonthTotal summary =
                repository.getMonthTotal(userId, selectedYear, selectedMonth);
        tvStatIncome.setText(Money.formatSigned(summary.income));
        tvStatExpense.setText(summary.expense > 0
                ? Money.formatSigned(-summary.expense)
                : Money.format(0L));

        long net = summary.income - summary.expense;
        tvStatNet.setText(Money.formatSigned(net));
        int netColor = net >= 0 ? R.color.success_300 : R.color.error_300;
        tvStatNet.setTextColor(ContextCompat.getColor(this, netColor));

        // 2. Nạp biểu đồ đang hiển thị
        if (selectedTab == CHART_PIE) {
            loadPieChart(userId);
        } else if (selectedTab == CHART_BAR) {
            loadBarChart(userId);
        } else {
            loadLineChart(userId);
        }

        // 3. Hiện thẻ tạo dữ liệu mẫu chỉ khi user chưa có giao dịch nào
        cardSeedDemo.setVisibility(repository.hasAnyTransaction(userId) ? View.GONE : View.VISIBLE);
    }

    /** P2: Biểu đồ tròn cơ cấu theo danh mục + màu lát cắt đúng màu danh mục. */
    private void loadPieChart(int userId) {
        List<StatisticsRepository.CategorySlice> slices =
                repository.getCategoryBreakdown(userId, selectedYear, selectedMonth, pieType);

        if (slices.isEmpty()) {
            pieChart.clear();
            pieChart.setVisibility(View.GONE);
            tvPieEmpty.setVisibility(View.VISIBLE);
            tvPieDetailsHeader.setVisibility(View.GONE);
            rvCategoryStats.setVisibility(View.GONE);
            categoryAdapter.submitList(null);
            return;
        }

        pieChart.setVisibility(View.VISIBLE);
        tvPieEmpty.setVisibility(View.GONE);
        tvPieDetailsHeader.setVisibility(View.VISIBLE);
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

    /** P3: Biểu đồ cột ghép cặp so sánh Thu và Chi của 6 tháng gần nhất. */
    private void loadBarChart(int userId) {
        List<StatisticsRepository.MonthTotal> months =
                repository.getMonthlyComparison(userId, selectedYear, selectedMonth, BAR_MONTH_COUNT);

        boolean hasAnyData = false;
        List<BarEntry> incomeEntries = new ArrayList<>();
        List<BarEntry> expenseEntries = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        for (int i = 0; i < months.size(); i++) {
            StatisticsRepository.MonthTotal m = months.get(i);
            if (m.income > 0 || m.expense > 0) {
                hasAnyData = true;
            }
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

        BarDataSet incomeSet = new BarDataSet(incomeEntries, getString(R.string.stat_income));
        incomeSet.setColor(incomeColor);
        incomeSet.setValueTextColor(grey700);
        incomeSet.setValueTextSize(9f);
        incomeSet.setValueFormatter(new CompactNonZeroFormatter());

        BarDataSet expenseSet = new BarDataSet(expenseEntries, getString(R.string.stat_expense));
        expenseSet.setColor(expenseColor);
        expenseSet.setValueTextColor(grey700);
        expenseSet.setValueTextSize(9f);
        expenseSet.setValueFormatter(new CompactNonZeroFormatter());

        // Tổng chiều rộng 1 nhóm = groupSpace + 2 * (barWidth + barSpace) = 0.24 + 2*(0.34 + 0.04) = 1.00
        float groupSpace = 0.24f;
        float barSpace = 0.04f;
        float barWidth = 0.34f;

        BarData data = new BarData(incomeSet, expenseSet);
        data.setBarWidth(barWidth);

        XAxis xAxis = barChart.getXAxis();
        xAxis.setAxisMinimum(0f);
        xAxis.setAxisMaximum(months.size());
        xAxis.setLabelCount(months.size());
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int idx = (int) Math.floor(value);
                if (idx >= 0 && idx < labels.size()) {
                    return labels.get(idx);
                }
                return "";
            }
        });

        barChart.setData(data);
        barChart.groupBars(0f, groupSpace, barSpace);
        barChart.animateY(450);
        barChart.invalidate();
    }

    /** P4: Biểu đồ đường xu hướng số dư tích luỹ trong tháng (lên khi thu, xuống khi chi). */
    private void loadLineChart(int userId) {
        StatisticsRepository.BalanceTrend trend =
                repository.getBalanceTrendForMonth(userId, selectedYear, selectedMonth);

        tvOpeningBalance.setText(Money.format(trend.openingBalance));
        tvClosingBalance.setText(Money.format(trend.closingBalance));
        int closingColor = trend.closingBalance < 0 ? R.color.error_300 : R.color.primary_300;
        tvClosingBalance.setTextColor(ContextCompat.getColor(this, closingColor));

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
        dataSet.setCircleHoleColor(Color.WHITE);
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
                if (idx >= 0 && idx < labels.size()) {
                    return labels.get(idx);
                }
                return "";
            }
        });

        lineChart.setData(new LineData(dataSet));
        lineChart.animateX(450);
        lineChart.invalidate();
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
