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
 * Truy vấn SQLite phục vụ màn hình Thống kê và 3 biểu đồ (P2, P3, P4 - Phúc phụ trách).
 * Chỉ sử dụng DatabaseHelper.open(context), không chỉnh sửa DatabaseHelper của Hải.
 */
public class StatisticsRepository {

    public static final String TYPE_INCOME = "income";
    public static final String TYPE_EXPENSE = "expense";

    public static class MonthTotal {
        public final String yearMonth;   // "2026-12"
        public final String shortLabel;  // "12/26"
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

        public CategorySlice(int categoryId, String name, String icon, String color,
                             long total, float percentage) {
            this.categoryId = categoryId;
            this.name = name;
            this.icon = icon;
            this.color = color;
            this.total = total;
            this.percentage = percentage;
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
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = "SELECT "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) "
                + "FROM transactions "
                + "WHERE user_id = ? AND substr(date, 1, 7) = ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), ym})) {
            if (c.moveToFirst()) {
                return new MonthTotal(ym, shortLabel, c.getLong(0), c.getLong(1));
            }
        }
        return new MonthTotal(ym, shortLabel, 0L, 0L);
    }

    /**
     * P2: Cơ cấu chi tiêu (hoặc thu nhập) theo từng danh mục trong tháng.
     * Màu lát cắt lấy từ cột categories.color.
     */
    public List<CategorySlice> getCategoryBreakdown(int userId, int year, int month1To12, String type) {
        String ym = formatYearMonth(year, month1To12);
        SQLiteDatabase db = DatabaseHelper.open(context);

        List<Object[]> rawRows = new ArrayList<>();
        long grandTotal = 0L;

        String sql = "SELECT t.category_id, "
                + "COALESCE(c.name, 'Khác'), c.icon, c.color, "
                + "SUM(t.amount) AS total "
                + "FROM transactions t "
                + "LEFT JOIN categories c ON c.id = t.category_id AND c.user_id = t.user_id "
                + "WHERE t.user_id = ? AND t.type = ? AND substr(t.date, 1, 7) = ? "
                + "GROUP BY t.category_id, c.name, c.icon, c.color "
                + "HAVING total > 0 "
                + "ORDER BY total DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), type, ym})) {
            while (c.moveToNext()) {
                long total = c.getLong(4);
                grandTotal += total;
                rawRows.add(new Object[]{
                        c.getInt(0),
                        c.getString(1),
                        c.getString(2),
                        c.getString(3),
                        total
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
                    pct
            ));
        }
        return result;
    }

    /**
     * P3: So sánh thu và chi giữa N tháng liên tiếp (mặc định 6 tháng gần nhất kết thúc tại tháng đang chọn).
     */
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

        Map<String, long[]> totalsByMonth = new HashMap<>();
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = "SELECT substr(date, 1, 7) AS ym, "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) "
                + "FROM transactions "
                + "WHERE user_id = ? AND substr(date, 1, 7) BETWEEN ? AND ? "
                + "GROUP BY ym "
                + "ORDER BY ym ASC";
        try (Cursor c = db.rawQuery(sql, new String[]{
                String.valueOf(userId),
                keys.get(0),
                keys.get(keys.size() - 1)
        })) {
            while (c.moveToNext()) {
                totalsByMonth.put(c.getString(0), new long[]{c.getLong(1), c.getLong(2)});
            }
        }

        List<MonthTotal> result = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            long[] pair = totalsByMonth.get(key);
            long inc = pair != null ? pair[0] : 0L;
            long exp = pair != null ? pair[1] : 0L;
            result.add(new MonthTotal(key, labels.get(i), inc, exp));
        }
        return result;
    }

    /**
     * P4: Xu hướng số dư cộng dồn theo thời gian trong tháng đang chọn.
     * Bắt đầu từ số dư đầu tháng (initial_balance + thu - chi của mọi giao dịch trước tháng đó),
     * sau đó cộng dồn biến động từng ngày: có thu đường đi lên, có chi đường đi xuống.
     */
    public BalanceTrend getBalanceTrendForMonth(int userId, int year, int month1To12) {
        String yearMonth = formatYearMonth(year, month1To12);
        String startDate = yearMonth + "-01";
        SQLiteDatabase db = DatabaseHelper.open(context);

        long initialWallets = 0L;
        try (Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(initial_balance), 0) FROM wallets WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) {
                initialWallets = c.getLong(0);
            }
        }

        long deltaBeforeMonth = 0L;
        String beforeSql = "SELECT "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0) "
                + "- COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) "
                + "FROM transactions "
                + "WHERE user_id = ? AND date < ?";
        try (Cursor c = db.rawQuery(beforeSql, new String[]{String.valueOf(userId), startDate})) {
            if (c.moveToFirst()) {
                deltaBeforeMonth = c.getLong(0);
            }
        }

        long openingBalance = initialWallets + deltaBeforeMonth;

        List<String> dates = new ArrayList<>();
        List<Long> deltas = new ArrayList<>();
        String dailySql = "SELECT date, "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0) "
                + "- COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) AS net_delta "
                + "FROM transactions "
                + "WHERE user_id = ? AND substr(date, 1, 7) = ? "
                + "GROUP BY date "
                + "ORDER BY date ASC";
        try (Cursor c = db.rawQuery(dailySql, new String[]{String.valueOf(userId), yearMonth})) {
            while (c.moveToNext()) {
                dates.add(c.getString(0));
                deltas.add(c.getLong(1));
            }
        }

        List<BalancePoint> points = new ArrayList<>();
        if (dates.isEmpty()) {
            return new BalanceTrend(openingBalance, openingBalance, false, points);
        }

        // Điểm mốc đầu tháng để thấy rõ biến động đi lên / đi xuống ngay từ ngày đầu tiên
        if (!startDate.equals(dates.get(0))) {
            points.add(new BalancePoint(startDate, formatDayMonth(startDate), openingBalance));
        } else {
            points.add(new BalancePoint(startDate, "Đầu", openingBalance));
        }

        long running = openingBalance;
        for (int i = 0; i < dates.size(); i++) {
            running += deltas.get(i);
            String d = dates.get(i);
            points.add(new BalancePoint(d, formatDayMonth(d), running));
        }

        return new BalanceTrend(openingBalance, running, true, points);
    }

    /**
     * Tạo dữ liệu mẫu trải dài 6 tháng gần nhất khi user chưa có giao dịch nào
     * (chỉ chạy khi người dùng chủ động bấm nút "Tạo dữ liệu mẫu").
     */
    public boolean seedMultiMonthDemoIfEmpty(int userId) {
        if (userId <= 0 || hasAnyTransaction(userId)) {
            return false;
        }
        SQLiteDatabase db = DatabaseHelper.open(context);
        DatabaseHelper.seedDefaultData(db, userId);

        db.beginTransaction();
        try {
            int cashId = ensureWallet(db, userId, "Tiền mặt", "cash", 2_000_000L);
            int bankId = ensureWallet(db, userId, "Ngân hàng", "bank", 8_000_000L);
            int ewalletId = ensureWallet(db, userId, "Ví điện tử", "ewallet", 1_500_000L);

            Map<String, Integer> cats = loadCategoryIdsByName(db, userId);
            int foodId = getOrFirst(cats, "Ăn uống");
            int transportId = getOrFirst(cats, "Di chuyển");
            int shoppingId = getOrFirst(cats, "Mua sắm");
            int billsId = getOrFirst(cats, "Hoá đơn");
            int entertainId = getOrFirst(cats, "Giải trí");
            int healthId = getOrFirst(cats, "Y tế");
            int salaryId = getOrFirst(cats, "Lương");
            int bonusId = getOrFirst(cats, "Thưởng");

            long[] salaries = {11_000_000L, 11_500_000L, 12_000_000L, 11_800_000L, 12_500_000L, 12_000_000L};
            long[] food = {2_600_000L, 2_900_000L, 2_400_000L, 3_100_000L, 2_750_000L, 1_950_000L};
            long[] bills = {1_500_000L, 1_650_000L, 1_450_000L, 1_800_000L, 1_600_000L, 1_550_000L};
            long[] shopping = {1_200_000L, 850_000L, 1_900_000L, 1_100_000L, 2_200_000L, 980_000L};
            long[] transport = {650_000L, 720_000L, 600_000L, 800_000L, 700_000L, 520_000L};
            long[] entertain = {500_000L, 900_000L, 450_000L, 750_000L, 1_100_000L, 480_000L};

            Calendar base = Calendar.getInstance();
            int currentDay = base.get(Calendar.DAY_OF_MONTH);

            for (int offset = 5; offset >= 0; offset--) {
                int idx = 5 - offset;
                Calendar mCal = Calendar.getInstance();
                mCal.set(Calendar.DAY_OF_MONTH, 1);
                mCal.add(Calendar.MONTH, -offset);
                int y = mCal.get(Calendar.YEAR);
                int m = mCal.get(Calendar.MONTH) + 1;
                int maxDay = (offset == 0) ? Math.max(1, currentDay) : mCal.getActualMaximum(Calendar.DAY_OF_MONTH);

                insertTx(db, userId, bankId, salaryId, salaries[idx], TYPE_INCOME,
                        safeDate(y, m, 1, maxDay), "Lương tháng " + m);
                insertTx(db, userId, cashId, foodId, food[idx], TYPE_EXPENSE,
                        safeDate(y, m, 3, maxDay), "Chi ăn uống");
                insertTx(db, userId, bankId, billsId, bills[idx], TYPE_EXPENSE,
                        safeDate(y, m, 5, maxDay), "Tiền nhà, điện nước");
                insertTx(db, userId, ewalletId, transportId, transport[idx], TYPE_EXPENSE,
                        safeDate(y, m, 6, maxDay), "Xăng xe & di chuyển");
                insertTx(db, userId, ewalletId, shoppingId, shopping[idx], TYPE_EXPENSE,
                        safeDate(y, m, 7, maxDay), "Mua sắm cá nhân");
                insertTx(db, userId, cashId, entertainId, entertain[idx], TYPE_EXPENSE,
                        safeDate(y, m, 8, maxDay), "Xem phim, cà phê");

                if (idx % 2 == 1) {
                    insertTx(db, userId, bankId, bonusId, 1_500_000L, TYPE_INCOME,
                            safeDate(y, m, 6, maxDay), "Thưởng thêm");
                }
                if (idx == 2 || idx == 5) {
                    insertTx(db, userId, cashId, healthId, 380_000L, TYPE_EXPENSE,
                            safeDate(y, m, 4, maxDay), "Khám sức khoẻ & thuốc");
                }
            }

            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public static String formatYearMonth(int year, int month1To12) {
        return String.format(Locale.US, "%04d-%02d", year, month1To12);
    }

    public static String formatMonthDisplay(int year, int month1To12) {
        return String.format(Locale.US, "Tháng %02d/%d", month1To12, year);
    }

    public static String formatShortMonth(int year, int month1To12) {
        return String.format(Locale.US, "%02d/%02d", month1To12, year % 100);
    }

    public static String formatDayMonth(String isoDate) {
        if (isoDate == null || isoDate.length() < 10) return "";
        return isoDate.substring(8, 10) + "/" + isoDate.substring(5, 7);
    }

    /** Rút gọn số tiền lớn cho trục Y biểu đồ (VD: 1.500.000 -> "1,5tr", 500.000 -> "500k"). */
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

    private String safeDate(int year, int month, int desiredDay, int maxAllowedDay) {
        int day = Math.min(desiredDay, maxAllowedDay);
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, Math.max(1, day));
    }

    private int ensureWallet(SQLiteDatabase db, int userId, String name, String type, long defaultInitial) {
        try (Cursor c = db.rawQuery(
                "SELECT id, initial_balance FROM wallets WHERE user_id = ? AND name = ? LIMIT 1",
                new String[]{String.valueOf(userId), name})) {
            if (c.moveToFirst()) {
                int id = c.getInt(0);
                if (c.getLong(1) == 0L && defaultInitial > 0L) {
                    db.execSQL("UPDATE wallets SET initial_balance = ? WHERE id = ?",
                            new Object[]{defaultInitial, id});
                }
                return id;
            }
        }
        db.execSQL(
                "INSERT INTO wallets (user_id, name, type, initial_balance) VALUES (?, ?, ?, ?)",
                new Object[]{userId, name, type, defaultInitial}
        );
        try (Cursor c = db.rawQuery("SELECT last_insert_rowid()", null)) {
            return c.moveToFirst() ? c.getInt(0) : 1;
        }
    }

    private Map<String, Integer> loadCategoryIdsByName(SQLiteDatabase db, int userId) {
        Map<String, Integer> map = new HashMap<>();
        try (Cursor c = db.rawQuery(
                "SELECT id, name FROM categories WHERE user_id = ? ORDER BY id ASC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                map.put(c.getString(1), c.getInt(0));
            }
        }
        return map;
    }

    private int getOrFirst(Map<String, Integer> map, String name) {
        Integer id = map.get(name);
        if (id != null) return id;
        for (Integer fallback : map.values()) {
            return fallback;
        }
        return 1;
    }

    private void insertTx(SQLiteDatabase db, int userId, int walletId, int categoryId,
                          long amount, String type, String date, String note) {
        db.execSQL(
                "INSERT INTO transactions (user_id, wallet_id, category_id, amount, type, date, note, image_path) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, NULL)",
                new Object[]{userId, walletId, categoryId, amount, type, date, note}
        );
    }
}
