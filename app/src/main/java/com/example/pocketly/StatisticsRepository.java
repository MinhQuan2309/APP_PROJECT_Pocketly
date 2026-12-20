package com.example.pocketly;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Truy vấn SQLite phục vụ màn hình Thống kê chi tiết (Ngày / Tháng / Năm, so sánh kỳ trước và 3 biểu đồ).
 */
public class StatisticsRepository {

    public static final String TYPE_INCOME = "income";
    public static final String TYPE_EXPENSE = "expense";

    public static final int PERIOD_DAY = 0;
    public static final int PERIOD_MONTH = 1;
    public static final int PERIOD_YEAR = 2;

    public static final int FLAG_INCOME = 1;
    public static final int FLAG_EXPENSE = 2;

    public static class MonthTotal {
        public final String yearMonth;
        public final String shortLabel;
        public final long income;
        public final long expense;

        public MonthTotal(String yearMonth, String shortLabel, long income, long expense) {
            this.yearMonth = yearMonth;
            this.shortLabel = shortLabel;
            this.income = income;
            this.expense = expense;
        }
    }

    public static class CategorySlice {
        public final int categoryId;
        public final String name;
        public final String icon;
        public final String color;
        public final long total;
        public final float percentage;
        public final int txCount;

        public CategorySlice(int categoryId, String name, String icon, String color,
                             long total, float percentage) {
            this(categoryId, name, icon, color, total, percentage, 0);
        }

        public CategorySlice(int categoryId, String name, String icon, String color,
                             long total, float percentage, int txCount) {
            this.categoryId = categoryId;
            this.name = name;
            this.icon = icon;
            this.color = color;
            this.total = total;
            this.percentage = percentage;
            this.txCount = txCount;
        }
    }

    public static class CategoryTxItem {
        public final int id;
        public final long amount;
        public final String date;
        public final String note;
        public final String walletName;

        public CategoryTxItem(int id, long amount, String date, String note, String walletName) {
            this.id = id;
            this.amount = amount;
            this.date = date;
            this.note = note;
            this.walletName = walletName;
        }
    }

    public static class DayTxItem {
        public final int id;
        public final String type;
        public final long amount;
        public final String categoryName;
        public final String categoryColor;
        public final String note;
        public final String walletName;

        public DayTxItem(int id, String type, long amount, String categoryName,
                         String categoryColor, String note, String walletName) {
            this.id = id;
            this.type = type;
            this.amount = amount;
            this.categoryName = categoryName;
            this.categoryColor = categoryColor;
            this.note = note;
            this.walletName = walletName;
        }
    }

    public static class PeriodInsights {
        public long income;
        public long expense;
        public long prevIncome;
        public long prevExpense;
        public int incomeCount;
        public int expenseCount;
        public long avgExpensePerUnit;
        public int topExpenseTxId = -1;
        public String topExpenseCategory;
        public long topExpenseAmount;
        public String topExpenseDate;

        public int totalTxCount() {
            return incomeCount + expenseCount;
        }
    }

    public static class BalancePoint {
        public final String date;
        public final String label;
        public final long balance;

        public BalancePoint(String date, String label, long balance) {
            this.date = date;
            this.label = label;
            this.balance = balance;
        }
    }

    public static class BalanceTrend {
        public final long openingBalance;
        public final long closingBalance;
        public final boolean hasTransactionsInMonth;
        public final List<BalancePoint> points;

        public BalanceTrend(long openingBalance, long closingBalance,
                            boolean hasTransactionsInMonth, List<BalancePoint> points) {
            this.openingBalance = openingBalance;
            this.closingBalance = closingBalance;
            this.hasTransactionsInMonth = hasTransactionsInMonth;
            this.points = points;
        }
    }

    private final Context context;

    public StatisticsRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    public boolean hasAnyTransaction(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        try (Cursor c = db.rawQuery(
                "SELECT 1 FROM transactions WHERE user_id = ? LIMIT 1",
                new String[]{String.valueOf(userId)})) {
            return c.moveToFirst();
        }
    }

    /** Tổng thu và chi của một tháng ("yyyy-MM"). */
    public MonthTotal getMonthTotal(int userId, int year, int month1To12) {
        String ym = formatYearMonth(year, month1To12);
        String shortLabel = formatShortMonth(year, month1To12);
        long[] pair = queryTotalsByPrefix(userId, ym);
        return new MonthTotal(ym, shortLabel, pair[0], pair[1]);
    }

    /** Tổng hợp chi tiết theo kỳ Ngày / Tháng / Năm kèm so sánh kỳ trước và khoản chi lớn nhất. */
    public PeriodInsights getPeriodInsights(int userId, int periodMode, int year, int month, int day) {
        String prefix = periodPrefix(periodMode, year, month, day);
        String prevPrefix = previousPeriodPrefix(periodMode, year, month, day);

        PeriodInsights info = new PeriodInsights();
        SQLiteDatabase db = DatabaseHelper.open(context);
        int len = prefix.length();

        String sumSql = "SELECT "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN type = 'expense' THEN 1 ELSE 0 END), 0) "
                + "FROM transactions WHERE user_id = ? AND substr(date, 1, " + len + ") = ?";
        try (Cursor c = db.rawQuery(sumSql, new String[]{String.valueOf(userId), prefix})) {
            if (c.moveToFirst()) {
                info.income = c.getLong(0);
                info.expense = c.getLong(1);
                info.incomeCount = c.getInt(2);
                info.expenseCount = c.getInt(3);
            }
        }

        long[] prev = queryTotalsByPrefix(userId, prevPrefix);
        info.prevIncome = prev[0];
        info.prevExpense = prev[1];

        String maxSql = "SELECT t.id, COALESCE(c.name, 'Khác'), t.amount, t.date "
                + "FROM transactions t "
                + "LEFT JOIN categories c ON c.id = t.category_id AND c.user_id = t.user_id "
                + "WHERE t.user_id = ? AND t.type = 'expense' AND substr(t.date, 1, " + len + ") = ? "
                + "ORDER BY t.amount DESC, t.date DESC LIMIT 1";
        try (Cursor c = db.rawQuery(maxSql, new String[]{String.valueOf(userId), prefix})) {
            if (c.moveToFirst()) {
                info.topExpenseTxId = c.getInt(0);
                info.topExpenseCategory = c.getString(1);
                info.topExpenseAmount = c.getLong(2);
                info.topExpenseDate = c.getString(3);
            }
        }

        if (periodMode == PERIOD_DAY) {
            info.avgExpensePerUnit = info.expenseCount > 0 ? info.expense / info.expenseCount : 0L;
        } else if (periodMode == PERIOD_MONTH) {
            int daysDivisor = elapsedDaysInMonth(year, month);
            info.avgExpensePerUnit = daysDivisor > 0 ? info.expense / daysDivisor : 0L;
        } else {
            int monthsDivisor = elapsedMonthsInYear(year);
            info.avgExpensePerUnit = monthsDivisor > 0 ? info.expense / monthsDivisor : 0L;
        }

        return info;
    }

    public List<CategorySlice> getCategoryBreakdown(int userId, int year, int month1To12, String type) {
        return getCategoryBreakdownForPeriod(userId, PERIOD_MONTH, year, month1To12, 1, type);
    }

    /** Cơ cấu theo từng danh mục trong kỳ Ngày / Tháng / Năm, kèm số lượt giao dịch. */
    public List<CategorySlice> getCategoryBreakdownForPeriod(int userId, int periodMode,
                                                             int year, int month, int day, String type) {
        String prefix = periodPrefix(periodMode, year, month, day);
        int len = prefix.length();
        SQLiteDatabase db = DatabaseHelper.open(context);

        List<Object[]> rawRows = new ArrayList<>();
        long grandTotal = 0L;

        String sql = "SELECT t.category_id, "
                + "COALESCE(c.name, 'Khác'), c.icon, c.color, "
                + "SUM(t.amount) AS total, COUNT(t.id) AS cnt "
                + "FROM transactions t "
                + "LEFT JOIN categories c ON c.id = t.category_id AND c.user_id = t.user_id "
                + "WHERE t.user_id = ? AND t.type = ? AND substr(t.date, 1, " + len + ") = ? "
                + "GROUP BY t.category_id, c.name, c.icon, c.color "
                + "HAVING total > 0 "
                + "ORDER BY total DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), type, prefix})) {
            while (c.moveToNext()) {
                long total = c.getLong(4);
                grandTotal += total;
                rawRows.add(new Object[]{
                        c.getInt(0),
                        c.getString(1),
                        c.getString(2),
                        c.getString(3),
                        total,
                        c.getInt(5)
                });
            }
        }

        List<CategorySlice> result = new ArrayList<>();
        for (Object[] row : rawRows) {
            long total = (Long) row[4];
            float pct = grandTotal > 0 ? (total * 100f / grandTotal) : 0f;
            result.add(new CategorySlice(
                    (Integer) row[0],
                    (String) row[1],
                    (String) row[2],
                    (String) row[3],
                    total,
                    pct,
                    (Integer) row[5]
            ));
        }
        return result;
    }

    /** Cơ cấu theo từng danh mục trong khoảng ngày [startIso..endIso], dùng đồng bộ cho chuỗi 7 ngày. */
    public List<CategorySlice> getCategoryBreakdownForRange(int userId, String startIso,
                                                            String endIso, String type) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<Object[]> rawRows = new ArrayList<>();
        long grandTotal = 0L;

        String sql = "SELECT t.category_id, "
                + "COALESCE(c.name, 'Khác'), c.icon, c.color, "
                + "SUM(t.amount) AS total, COUNT(t.id) AS cnt "
                + "FROM transactions t "
                + "LEFT JOIN categories c ON c.id = t.category_id AND c.user_id = t.user_id "
                + "WHERE t.user_id = ? AND t.type = ? AND substr(t.date, 1, 10) BETWEEN ? AND ? "
                + "GROUP BY t.category_id, c.name, c.icon, c.color "
                + "HAVING total > 0 ORDER BY total DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), type, startIso, endIso})) {
            while (c.moveToNext()) {
                long total = c.getLong(4);
                grandTotal += total;
                rawRows.add(new Object[]{
                        c.getInt(0), c.getString(1), c.getString(2), c.getString(3), total, c.getInt(5)
                });
            }
        }

        List<CategorySlice> result = new ArrayList<>();
        for (Object[] row : rawRows) {
            long total = (Long) row[4];
            float pct = grandTotal > 0 ? (total * 100f / grandTotal) : 0f;
            result.add(new CategorySlice(
                    (Integer) row[0], (String) row[1], (String) row[2],
                    (String) row[3], total, pct, (Integer) row[5]));
        }
        return result;
    }

    /** Lấy danh sách giao dịch thuộc 1 danh mục trong khoảng ngày [startIso..endIso]. */
    public List<CategoryTxItem> getTransactionsForCategoryInRange(int userId, String startIso,
                                                                  String endIso, String type, int categoryId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<CategoryTxItem> list = new ArrayList<>();
        String sql = "SELECT t.id, t.amount, t.date, t.note, COALESCE(w.name, '') "
                + "FROM transactions t "
                + "LEFT JOIN wallets w ON w.id = t.wallet_id AND w.user_id = t.user_id "
                + "WHERE t.user_id = ? AND t.type = ? AND t.category_id = ? "
                + "AND substr(t.date, 1, 10) BETWEEN ? AND ? "
                + "ORDER BY t.date DESC, t.id DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{
                String.valueOf(userId), type, String.valueOf(categoryId), startIso, endIso})) {
            while (c.moveToNext()) {
                list.add(new CategoryTxItem(
                        c.getInt(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4)));
            }
        }
        return list;
    }

    /** Lấy danh sách giao dịch thuộc 1 danh mục trong kỳ đang chọn để xem chi tiết khi bấm vào. */
    public List<CategoryTxItem> getTransactionsForCategoryInPeriod(int userId, int periodMode,
                                                                   int year, int month, int day,
                                                                   String type, int categoryId) {
        String prefix = periodPrefix(periodMode, year, month, day);
        int len = prefix.length();
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<CategoryTxItem> list = new ArrayList<>();

        String sql = "SELECT t.id, t.amount, t.date, t.note, COALESCE(w.name, '') "
                + "FROM transactions t "
                + "LEFT JOIN wallets w ON w.id = t.wallet_id AND w.user_id = t.user_id "
                + "WHERE t.user_id = ? AND t.type = ? AND t.category_id = ? "
                + "AND substr(t.date, 1, " + len + ") = ? "
                + "ORDER BY t.date DESC, t.id DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{
                String.valueOf(userId), type, String.valueOf(categoryId), prefix})) {
            while (c.moveToNext()) {
                list.add(new CategoryTxItem(
                        c.getInt(0),
                        c.getLong(1),
                        c.getString(2),
                        c.getString(3),
                        c.getString(4)
                ));
            }
        }
        return list;
    }

    public List<MonthTotal> getMonthlyComparison(int userId, int endYear, int endMonth1To12, int monthCount) {
        List<String> keys = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, endYear);
        cal.set(Calendar.MONTH, endMonth1To12 - 1);
        cal.add(Calendar.MONTH, -(monthCount - 1));

        for (int i = 0; i < monthCount; i++) {
            int y = cal.get(Calendar.YEAR);
            int m = cal.get(Calendar.MONTH) + 1;
            keys.add(formatYearMonth(y, m));
            labels.add(formatShortMonth(y, m));
            cal.add(Calendar.MONTH, 1);
        }

        return fillGroupedTotals(userId, keys, labels, 7);
    }

    /**
     * Dữ liệu biểu đồ cột theo kỳ:
     * - Ngày: 7 ngày gần nhất kết thúc tại ngày đang chọn
     * - Tháng: 6 tháng gần nhất kết thúc tại tháng đang chọn
     * - Năm: 12 tháng (T1..T12) của năm đang chọn
     */
    public List<MonthTotal> getBarSeriesForPeriod(int userId, int periodMode, int year, int month, int day) {
        if (periodMode == PERIOD_DAY) {
            List<String> keys = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            Calendar cal = calendarOf(year, month, day);
            cal.add(Calendar.DAY_OF_MONTH, -6);
            for (int i = 0; i < 7; i++) {
                String iso = formatIsoDate(
                        cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
                keys.add(iso);
                labels.add(formatDayMonth(iso));
                cal.add(Calendar.DAY_OF_MONTH, 1);
            }
            return fillGroupedTotals(userId, keys, labels, 10);
        }

        if (periodMode == PERIOD_YEAR) {
            List<String> keys = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (int m = 1; m <= 12; m++) {
                keys.add(formatYearMonth(year, m));
                labels.add("T" + m);
            }
            return fillGroupedTotals(userId, keys, labels, 7);
        }

        return getMonthlyComparison(userId, year, month, 6);
    }

    /** Chia 1 tháng thành 4 tuần (1-7, 8-14, 15-21, 22-cuối tháng) cho biểu đồ cột của tháng. */
    public List<MonthTotal> getMonthWeeklyBarSeries(int userId, int year, int month1To12) {
        Calendar cal = calendarOf(year, month1To12, 1);
        int lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        String ym = formatYearMonth(year, month1To12);

        long[] inc = new long[4];
        long[] exp = new long[4];
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = "SELECT CAST(substr(date, 9, 2) AS INTEGER) AS d, "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) "
                + "FROM transactions WHERE user_id = ? AND substr(date, 1, 7) = ? GROUP BY d";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), ym})) {
            while (c.moveToNext()) {
                int d = c.getInt(0);
                int bucket = Math.min(3, Math.max(0, (d - 1) / 7));
                inc[bucket] += c.getLong(1);
                exp[bucket] += c.getLong(2);
            }
        }

        String[] labels = {"1–7", "8–14", "15–21", "22–" + lastDay};
        List<MonthTotal> result = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            result.add(new MonthTotal(ym + "-w" + (i + 1), labels[i], inc[i], exp[i]));
        }
        return result;
    }

    public BalanceTrend getBalanceTrendForMonth(int userId, int year, int month1To12) {
        return getBalanceTrendForPeriod(userId, PERIOD_MONTH, year, month1To12, 1);
    }

    /** Xu hướng số dư cộng dồn theo kỳ Ngày (7 ngày gần nhất), Tháng (từng ngày), hoặc Năm (12 tháng). */
    public BalanceTrend getBalanceTrendForPeriod(int userId, int periodMode, int year, int month, int day) {
        SQLiteDatabase db = DatabaseHelper.open(context);

        long initialWallets = 0L;
        try (Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(initial_balance), 0) FROM wallets WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) initialWallets = c.getLong(0);
        }

        String startDate;
        String endDate;
        if (periodMode == PERIOD_DAY) {
            Calendar end = calendarOf(year, month, day);
            Calendar start = (Calendar) end.clone();
            start.add(Calendar.DAY_OF_MONTH, -6);
            startDate = formatIsoDate(
                    start.get(Calendar.YEAR), start.get(Calendar.MONTH) + 1, start.get(Calendar.DAY_OF_MONTH));
            endDate = formatIsoDate(year, month, day);
        } else if (periodMode == PERIOD_YEAR) {
            startDate = String.format(Locale.US, "%04d-01-01", year);
            endDate = String.format(Locale.US, "%04d-12-31", year);
        } else {
            String ym = formatYearMonth(year, month);
            startDate = ym + "-01";
            endDate = ym + "-31";
        }

        long deltaBefore = 0L;
        String beforeSql = "SELECT "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0) "
                + "- COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) "
                + "FROM transactions WHERE user_id = ? AND date < ?";
        try (Cursor c = db.rawQuery(beforeSql, new String[]{String.valueOf(userId), startDate})) {
            if (c.moveToFirst()) deltaBefore = c.getLong(0);
        }
        long openingBalance = initialWallets + deltaBefore;

        int keyLen = (periodMode == PERIOD_YEAR) ? 7 : 10;
        List<String> buckets = new ArrayList<>();
        List<Long> deltas = new ArrayList<>();
        String groupSql = "SELECT substr(date, 1, " + keyLen + ") AS bucket, "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0) "
                + "- COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) "
                + "FROM transactions "
                + "WHERE user_id = ? AND date BETWEEN ? AND ? "
                + "GROUP BY bucket ORDER BY bucket ASC";
        try (Cursor c = db.rawQuery(groupSql, new String[]{String.valueOf(userId), startDate, endDate})) {
            while (c.moveToNext()) {
                buckets.add(c.getString(0));
                deltas.add(c.getLong(1));
            }
        }

        List<BalancePoint> points = new ArrayList<>();
        if (buckets.isEmpty()) {
            return new BalanceTrend(openingBalance, openingBalance, false, points);
        }

        points.add(new BalancePoint(startDate, "Đầu", openingBalance));
        long running = openingBalance;
        for (int i = 0; i < buckets.size(); i++) {
            running += deltas.get(i);
            String key = buckets.get(i);
            String label = (periodMode == PERIOD_YEAR)
                    ? "T" + Integer.parseInt(key.substring(5, 7))
                    : formatDayMonth(key);
            points.add(new BalancePoint(key, label, running));
        }

        return new BalanceTrend(openingBalance, running, true, points);
    }

    /** Lấy toàn bộ giao dịch thu/chi của một ngày cụ thể để hiển thị ngay trong lịch. */
    public List<DayTxItem> getTransactionsForDay(int userId, int year, int month1To12, int day) {
        String iso = formatIsoDate(year, month1To12, day);
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<DayTxItem> list = new ArrayList<>();
        String sql = "SELECT t.id, t.type, t.amount, COALESCE(c.name, 'Khác'), c.color, "
                + "t.note, COALESCE(w.name, '') "
                + "FROM transactions t "
                + "LEFT JOIN categories c ON c.id = t.category_id AND c.user_id = t.user_id "
                + "LEFT JOIN wallets w ON w.id = t.wallet_id AND w.user_id = t.user_id "
                + "WHERE t.user_id = ? AND substr(t.date, 1, 10) = ? "
                + "ORDER BY t.id DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), iso})) {
            while (c.moveToNext()) {
                list.add(new DayTxItem(
                        c.getInt(0),
                        c.getString(1),
                        c.getLong(2),
                        c.getString(3),
                        c.getString(4),
                        c.getString(5),
                        c.getString(6)
                ));
            }
        }
        return list;
    }

    /** Đánh dấu ngày trong tháng (1..31) có thu/chi để hiển thị chấm trên lịch. */
    public Map<Integer, Integer> getDayActivityFlags(int userId, int year, int month1To12) {
        String ym = formatYearMonth(year, month1To12);
        return queryActivityFlags(userId,
                "SELECT CAST(substr(date, 9, 2) AS INTEGER) AS k, "
                        + "MAX(CASE WHEN type = 'income' THEN 1 ELSE 0 END), "
                        + "MAX(CASE WHEN type = 'expense' THEN 1 ELSE 0 END) "
                        + "FROM transactions WHERE user_id = ? AND substr(date, 1, 7) = ? GROUP BY k",
                new String[]{String.valueOf(userId), ym});
    }

    /** Đánh dấu tháng trong năm (1..12) có thu/chi. */
    public Map<Integer, Integer> getMonthActivityFlags(int userId, int year) {
        String y = String.format(Locale.US, "%04d", year);
        return queryActivityFlags(userId,
                "SELECT CAST(substr(date, 6, 2) AS INTEGER) AS k, "
                        + "MAX(CASE WHEN type = 'income' THEN 1 ELSE 0 END), "
                        + "MAX(CASE WHEN type = 'expense' THEN 1 ELSE 0 END) "
                        + "FROM transactions WHERE user_id = ? AND substr(date, 1, 4) = ? GROUP BY k",
                new String[]{String.valueOf(userId), y});
    }

    /** Đánh dấu năm trong khoảng [startYear..endYear] có thu/chi. */
    public Map<Integer, Integer> getYearActivityFlags(int userId, int startYear, int endYear) {
        return queryActivityFlags(userId,
                "SELECT CAST(substr(date, 1, 4) AS INTEGER) AS k, "
                        + "MAX(CASE WHEN type = 'income' THEN 1 ELSE 0 END), "
                        + "MAX(CASE WHEN type = 'expense' THEN 1 ELSE 0 END) "
                        + "FROM transactions WHERE user_id = ? "
                        + "AND substr(date, 1, 4) BETWEEN ? AND ? GROUP BY k",
                new String[]{
                        String.valueOf(userId),
                        String.format(Locale.US, "%04d", startYear),
                        String.format(Locale.US, "%04d", endYear)
                });
    }

    private Map<Integer, Integer> queryActivityFlags(int userId, String sql, String[] args) {
        Map<Integer, Integer> map = new HashMap<>();
        SQLiteDatabase db = DatabaseHelper.open(context);
        try (Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) {
                int flag = 0;
                if (c.getInt(1) > 0) flag |= FLAG_INCOME;
                if (c.getInt(2) > 0) flag |= FLAG_EXPENSE;
                if (flag != 0) map.put(c.getInt(0), flag);
            }
        }
        return map;
    }

    private List<MonthTotal> fillGroupedTotals(int userId, List<String> keys,
                                               List<String> labels, int prefixLen) {
        Map<String, long[]> map = new HashMap<>();
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = "SELECT substr(date, 1, " + prefixLen + ") AS k, "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) "
                + "FROM transactions "
                + "WHERE user_id = ? AND substr(date, 1, " + prefixLen + ") BETWEEN ? AND ? "
                + "GROUP BY k ORDER BY k ASC";
        try (Cursor c = db.rawQuery(sql, new String[]{
                String.valueOf(userId), keys.get(0), keys.get(keys.size() - 1)})) {
            while (c.moveToNext()) {
                map.put(c.getString(0), new long[]{c.getLong(1), c.getLong(2)});
            }
        }

        List<MonthTotal> result = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            long[] pair = map.get(keys.get(i));
            long inc = pair != null ? pair[0] : 0L;
            long exp = pair != null ? pair[1] : 0L;
            result.add(new MonthTotal(keys.get(i), labels.get(i), inc, exp));
        }
        return result;
    }

    private long[] queryTotalsByPrefix(int userId, String prefix) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        int len = prefix.length();
        String sql = "SELECT "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) "
                + "FROM transactions WHERE user_id = ? AND substr(date, 1, " + len + ") = ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), prefix})) {
            if (c.moveToFirst()) {
                return new long[]{c.getLong(0), c.getLong(1)};
            }
        }
        return new long[]{0L, 0L};
    }

    private static String periodPrefix(int periodMode, int year, int month, int day) {
        if (periodMode == PERIOD_DAY) return formatIsoDate(year, month, day);
        if (periodMode == PERIOD_YEAR) return String.format(Locale.US, "%04d", year);
        return formatYearMonth(year, month);
    }

    private static String previousPeriodPrefix(int periodMode, int year, int month, int day) {
        Calendar cal = calendarOf(year, month, day);
        if (periodMode == PERIOD_DAY) {
            cal.add(Calendar.DAY_OF_MONTH, -1);
            return formatIsoDate(
                    cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
        }
        if (periodMode == PERIOD_YEAR) {
            return String.format(Locale.US, "%04d", year - 1);
        }
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.add(Calendar.MONTH, -1);
        return formatYearMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1);
    }

    private static int elapsedDaysInMonth(int year, int month) {
        Calendar now = Calendar.getInstance();
        int curY = now.get(Calendar.YEAR);
        int curM = now.get(Calendar.MONTH) + 1;
        if (year == curY && month == curM) {
            return Math.max(1, now.get(Calendar.DAY_OF_MONTH));
        }
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, month - 1);
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    private static int elapsedMonthsInYear(int year) {
        Calendar now = Calendar.getInstance();
        if (year == now.get(Calendar.YEAR)) {
            return Math.max(1, now.get(Calendar.MONTH) + 1);
        }
        return 12;
    }

    private static Calendar calendarOf(int year, int month, int day) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, month - 1);
        int maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        cal.set(Calendar.DAY_OF_MONTH, Math.min(day, maxDay));
        return cal;
    }

    public static String formatIsoDate(int year, int month1To12, int day) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month1To12, day);
    }

    public static String formatYearMonth(int year, int month1To12) {
        return String.format(Locale.US, "%04d-%02d", year, month1To12);
    }

    public static String formatMonthDisplay(int year, int month1To12) {
        return String.format(Locale.US, "Tháng %02d/%d", month1To12, year);
    }

    public static String formatDayDisplay(int year, int month1To12, int day) {
        return String.format(Locale.US, "%02d/%02d/%d", day, month1To12, year);
    }

    public static String formatYearDisplay(int year) {
        return String.format(Locale.US, "Năm %d", year);
    }

    public static String formatShortMonth(int year, int month1To12) {
        return String.format(Locale.US, "%02d/%02d", month1To12, year % 100);
    }

    public static String formatDayMonth(String isoDate) {
        if (isoDate == null || isoDate.length() < 10) return "";
        return isoDate.substring(8, 10) + "/" + isoDate.substring(5, 7);
    }

    public static String formatAxisMoney(float value) {
        float abs = Math.abs(value);
        String sign = value < 0 ? "-" : "";
        if (abs >= 1_000_000f) {
            float millions = abs / 1_000_000f;
            if (millions == Math.floor(millions)) {
                return sign + String.format(Locale.US, "%.0ftr", millions);
            }
            return sign + String.format(Locale.US, "%.1ftr", millions);
        }
        if (abs >= 1_000f) {
            return sign + String.format(Locale.US, "%.0fk", abs / 1_000f);
        }
        return sign + String.format(Locale.US, "%.0f", abs);
    }
}
