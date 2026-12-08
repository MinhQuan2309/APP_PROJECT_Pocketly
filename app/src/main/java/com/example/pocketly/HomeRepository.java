package com.example.pocketly;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Truy vấn SQLite phục vụ màn hình Trang chủ (P1, Phúc phụ trách).
 * Chỉ đọc/ghi qua DatabaseHelper.open(context), không chỉnh sửa DatabaseHelper của Hải.
 */
public class HomeRepository {

    public static final String TYPE_INCOME = "income";
    public static final String TYPE_EXPENSE = "expense";

    public static final String WALLET_CASH = "cash";
    public static final String WALLET_BANK = "bank";
    public static final String WALLET_EWALLET = "ewallet";

    public static class WalletSummary {
        public final int id;
        public final String name;
        public final String type;
        public final long balance;

        public WalletSummary(int id, String name, String type, long balance) {
            this.id = id;
            this.name = name;
            this.type = type;
            this.balance = balance;
        }
    }

    public static class MonthlySummary {
        public final long income;
        public final long expense;

        public MonthlySummary(long income, long expense) {
            this.income = income;
            this.expense = expense;
        }
    }

    public static class RecentTransaction {
        public final int id;
        public final long amount;
        public final String type;
        public final String date;
        public final String note;
        public final String categoryName;
        public final String categoryIcon;
        public final String categoryColor;
        public final String walletName;

        public RecentTransaction(int id, long amount, String type, String date, String note,
                                 String categoryName, String categoryIcon, String categoryColor,
                                 String walletName) {
            this.id = id;
            this.amount = amount;
            this.type = type;
            this.date = date;
            this.note = note;
            this.categoryName = categoryName;
            this.categoryIcon = categoryIcon;
            this.categoryColor = categoryColor;
            this.walletName = walletName;
        }

        public boolean isIncome() {
            return TYPE_INCOME.equals(type);
        }
    }

    private final Context context;

    public HomeRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * Lấy danh sách ví cùng số dư hiện tại của từng ví.
     * Công thức thỏa thuận: initial_balance + tổng thu - tổng chi (kiểu INTEGER / long).
     */
    public List<WalletSummary> getWalletsWithBalance(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<WalletSummary> list = new ArrayList<>();
        String sql = "SELECT w.id, w.name, w.type, "
                + "w.initial_balance "
                + "+ COALESCE(SUM(CASE WHEN t.type = 'income' THEN t.amount ELSE 0 END), 0) "
                + "- COALESCE(SUM(CASE WHEN t.type = 'expense' THEN t.amount ELSE 0 END), 0) AS balance "
                + "FROM wallets w "
                + "LEFT JOIN transactions t ON t.wallet_id = w.id AND t.user_id = w.user_id "
                + "WHERE w.user_id = ? "
                + "GROUP BY w.id, w.name, w.type, w.initial_balance "
                + "ORDER BY w.id ASC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                list.add(new WalletSummary(
                        c.getInt(0),
                        c.getString(1),
                        c.getString(2),
                        c.getLong(3)
                ));
            }
        }
        return list;
    }

    /** Tính tổng số dư từ danh sách ví đã truy vấn. */
    public long sumWalletBalances(List<WalletSummary> wallets) {
        long total = 0L;
        for (WalletSummary w : wallets) {
            total += w.balance;
        }
        return total;
    }

    /**
     * Lấy tổng thu và tổng chi của user trong một tháng (định dạng yearMonth: "yyyy-MM").
     */
    public MonthlySummary getMonthlySummary(int userId, String yearMonth) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = "SELECT "
                + "COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) "
                + "FROM transactions "
                + "WHERE user_id = ? AND substr(date, 1, 7) = ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), yearMonth})) {
            if (c.moveToFirst()) {
                return new MonthlySummary(c.getLong(0), c.getLong(1));
            }
        }
        return new MonthlySummary(0L, 0L);
    }

    /**
     * Lấy N giao dịch gần nhất (mặc định Trang chủ lấy 5 giao dịch).
     */
    public List<RecentTransaction> getRecentTransactions(int userId, int limit) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<RecentTransaction> list = new ArrayList<>();
        String sql = "SELECT t.id, t.amount, t.type, t.date, t.note, "
                + "COALESCE(c.name, 'Khác'), c.icon, c.color, "
                + "COALESCE(w.name, 'Ví') "
                + "FROM transactions t "
                + "LEFT JOIN categories c ON c.id = t.category_id AND c.user_id = t.user_id "
                + "LEFT JOIN wallets w ON w.id = t.wallet_id AND w.user_id = t.user_id "
                + "WHERE t.user_id = ? "
                + "ORDER BY t.date DESC, t.id DESC "
                + "LIMIT ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), String.valueOf(limit)})) {
            while (c.moveToNext()) {
                list.add(new RecentTransaction(
                        c.getInt(0),
                        c.getLong(1),
                        c.getString(2),
                        c.getString(3),
                        c.getString(4),
                        c.getString(5),
                        c.getString(6),
                        c.getString(7),
                        c.getString(8)
                ));
            }
        }
        return list;
    }

    /** Trả về tháng hiện tại dạng "yyyy-MM". */
    public static String currentYearMonth() {
        return new SimpleDateFormat("yyyy-MM", Locale.US).format(Calendar.getInstance().getTime());
    }

    /** Trả về nhãn hiển thị dạng "Tháng MM/yyyy". */
    public static String currentMonthLabel() {
        Calendar cal = Calendar.getInstance();
        return String.format(Locale.US, "Tháng %02d/%d",
                cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR));
    }

    /**
     * Chuyển chuỗi ngày "yyyy-MM-dd" sang "Hôm nay", "Hôm qua" hoặc "dd/MM/yyyy".
     */
    public static String formatDateLabel(String isoDate) {
        if (isoDate == null || isoDate.length() < 10) return "";
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        String today = fmt.format(cal.getTime());
        if (today.equals(isoDate)) {
            return "Hôm nay";
        }
        cal.add(Calendar.DAY_OF_MONTH, -1);
        String yesterday = fmt.format(cal.getTime());
        if (yesterday.equals(isoDate)) {
            return "Hôm qua";
        }
        String[] parts = isoDate.substring(0, 10).split("-");
        if (parts.length == 3) {
            return parts[2] + "/" + parts[1] + "/" + parts[0];
        }
        return isoDate;
    }

    public static String walletTypeLabel(String type) {
        if (WALLET_BANK.equals(type)) return "Ngân hàng";
        if (WALLET_EWALLET.equals(type)) return "Ví điện tử";
        return "Tiền mặt";
    }
}
