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
 * Truy vấn bảng budgets và tính số tiền đã chi trong tháng từ transactions (H4).
 */
public class BudgetRepository {

    private static final String SELECT_WITH_SPENT =
            "SELECT b.id, b.user_id, b.category_id, b.month, b.limit_amount, b.alerted_80, b.alerted_100, "
                    + "c.name, c.icon, c.color, "
                    + "COALESCE((SELECT SUM(t.amount) FROM transactions t "
                    + "WHERE t.user_id = b.user_id AND t.category_id = b.category_id "
                    + "AND t.type = 'expense' AND substr(t.date, 1, 7) = b.month), 0) "
                    + "FROM budgets b "
                    + "INNER JOIN categories c ON c.id = b.category_id AND c.user_id = b.user_id ";

    private final Context context;

    public BudgetRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    public static String currentMonth() {
        return new SimpleDateFormat("yyyy-MM", Locale.US).format(Calendar.getInstance().getTime());
    }

    public static String shiftMonth(String month, int delta) {
        Calendar cal = Calendar.getInstance();
        try {
            cal.setTime(new SimpleDateFormat("yyyy-MM", Locale.US).parse(month));
        } catch (Exception ignored) {
        }
        cal.add(Calendar.MONTH, delta);
        return new SimpleDateFormat("yyyy-MM", Locale.US).format(cal.getTime());
    }

    /** Đổi "2026-12" thành "Tháng 12/2026". */
    public static String formatMonthLabel(String month) {
        if (month == null || month.length() < 7) return "";
        int m = Integer.parseInt(month.substring(5, 7));
        return "Tháng " + m + "/" + month.substring(0, 4);
    }

    public List<Budget> getByMonth(int userId, String month) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<Budget> list = new ArrayList<>();
        String sql = SELECT_WITH_SPENT + "WHERE b.user_id = ? AND b.month = ? ORDER BY b.id ASC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId), month})) {
            while (c.moveToNext()) {
                list.add(readRow(c));
            }
        }
        return list;
    }

    public Budget getById(int id, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = SELECT_WITH_SPENT + "WHERE b.id = ? AND b.user_id = ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(id), String.valueOf(userId)})) {
            if (c.moveToFirst()) {
                return readRow(c);
            }
        }
        return null;
    }

    public Budget getByCategoryAndMonth(int userId, int categoryId, String month) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = SELECT_WITH_SPENT + "WHERE b.user_id = ? AND b.category_id = ? AND b.month = ?";
        try (Cursor c = db.rawQuery(sql, new String[]{
                String.valueOf(userId), String.valueOf(categoryId), month})) {
            if (c.moveToFirst()) {
                return readRow(c);
            }
        }
        return null;
    }

    public boolean exists(int userId, int categoryId, String month, int excludeId) {
        Budget existing = getByCategoryAndMonth(userId, categoryId, month);
        return existing != null && existing.id != excludeId;
    }

    public void insert(int userId, int categoryId, String month, long limitAmount) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "INSERT INTO budgets (user_id, category_id, month, limit_amount, alerted_80, alerted_100) "
                        + "VALUES (?, ?, ?, ?, 0, 0)",
                new Object[]{userId, categoryId, month, limitAmount}
        );
    }

    /**
     * Cập nhật hạn mức và đồng bộ lại cờ cảnh báo nếu hạn mức mới cao hơn mức đã chi.
     */
    public void update(int id, int userId, int categoryId, String month, long limitAmount) {
        Budget current = getById(id, userId);
        long spent = getSpent(userId, categoryId, month);
        int a80 = (current != null && current.alerted80
                && limitAmount > 0 && ((double) spent / limitAmount) >= 0.8) ? 1 : 0;
        int a100 = (current != null && current.alerted100 && spent >= limitAmount) ? 1 : 0;

        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "UPDATE budgets SET category_id = ?, month = ?, limit_amount = ?, alerted_80 = ?, alerted_100 = ? "
                        + "WHERE id = ? AND user_id = ?",
                new Object[]{categoryId, month, limitAmount, a80, a100, id, userId}
        );
    }

    public void updateAlertFlags(int id, int userId, boolean alerted80, boolean alerted100) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "UPDATE budgets SET alerted_80 = ?, alerted_100 = ? WHERE id = ? AND user_id = ?",
                new Object[]{alerted80 ? 1 : 0, alerted100 ? 1 : 0, id, userId}
        );
    }

    public void delete(int id, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL("DELETE FROM budgets WHERE id = ? AND user_id = ?", new Object[]{id, userId});
    }

    private long getSpent(int userId, int categoryId, String month) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        try (Cursor c = db.rawQuery(
                "SELECT COALESCE(SUM(amount), 0) FROM transactions "
                        + "WHERE user_id = ? AND category_id = ? AND type = 'expense' AND substr(date, 1, 7) = ?",
                new String[]{String.valueOf(userId), String.valueOf(categoryId), month})) {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        }
    }

    private Budget readRow(Cursor c) {
        Budget b = new Budget();
        b.id = c.getInt(0);
        b.userId = c.getInt(1);
        b.categoryId = c.getInt(2);
        b.month = c.getString(3);
        b.limitAmount = c.getLong(4);
        b.alerted80 = c.getInt(5) == 1;
        b.alerted100 = c.getInt(6) == 1;
        b.categoryName = c.getString(7);
        b.categoryIcon = c.getString(8);
        b.categoryColor = c.getString(9);
        b.spentAmount = c.getLong(10);
        return b;
    }
}
