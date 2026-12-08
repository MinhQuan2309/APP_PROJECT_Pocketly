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
 * Giao dịch định kỳ: tiền nhà, học phí... (T6, Thiện phụ trách). Dùng bảng recurring của Hải.
 *
 * Cột last_created lưu NGÀY ĐẾN HẠN (yyyy-MM-dd) của kỳ gần nhất đã xử lý.
 * Kỳ tiếp theo luôn nằm ở tháng sau tháng của last_created, nên mỗi tháng chỉ tạo một lần,
 * mở app bao nhiêu lần cũng không bị tạo trùng.
 */
public class RecurringRepository {

    /** Một dòng của bảng recurring, kèm tên danh mục/ví để hiển thị. */
    public static class Recurring {
        public int id = -1;
        public int userId;
        public int walletId;
        public int categoryId;
        public long amount;
        public String type = Transaction.TYPE_EXPENSE;
        public String note;
        public int dayOfMonth = 1;      // 1 - 31; tháng ít ngày hơn thì lấy ngày cuối tháng
        public String lastCreated;      // yyyy-MM-dd

        public String categoryName;
        public String categoryIcon;
        public String categoryColor;
        public String walletName;

        public boolean isIncome() {
            return Transaction.TYPE_INCOME.equals(type);
        }
    }

    private final Context context;

    public RecurringRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Lấy tất cả lịch định kỳ của người dùng, sắp theo ngày trong tháng. */
    public List<Recurring> getAll(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<Recurring> list = new ArrayList<>();
        String sql = "SELECT r.id, r.user_id, r.wallet_id, r.category_id, r.amount, r.type, r.note, "
                + "r.day_of_month, r.last_created, "
                + "COALESCE(c.name, 'Khác'), c.icon, c.color, COALESCE(w.name, 'Ví') "
                + "FROM recurring r "
                + "LEFT JOIN categories c ON c.id = r.category_id AND c.user_id = r.user_id "
                + "LEFT JOIN wallets w ON w.id = r.wallet_id AND w.user_id = r.user_id "
                + "WHERE r.user_id = ? ORDER BY r.day_of_month ASC, r.id ASC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                Recurring r = new Recurring();
                r.id = c.getInt(0);
                r.userId = c.getInt(1);
                r.walletId = c.getInt(2);
                r.categoryId = c.getInt(3);
                r.amount = c.getLong(4);
                r.type = c.getString(5);
                r.note = c.getString(6);
                r.dayOfMonth = c.getInt(7);
                r.lastCreated = c.getString(8);
                r.categoryName = c.getString(9);
                r.categoryIcon = c.getString(10);
                r.categoryColor = c.getString(11);
                r.walletName = c.getString(12);
                list.add(r);
            }
        }
        return list;
    }

    /**
     * Thêm lịch mới. Không tạo bù các kỳ trước ngày thêm:
     * - Ngày đến hạn tháng này chưa qua (hoặc là hôm nay) thì kỳ đầu tiên là tháng này.
     * - Đã qua thì kỳ đầu tiên là tháng sau.
     */
    public void insert(Recurring r) {
        Calendar thisMonth = Calendar.getInstance();
        String dueThisMonth = dueDate(thisMonth, r.dayOfMonth);
        if (dueThisMonth.compareTo(today()) >= 0) {
            // Đánh dấu kỳ tháng trước là "đã xử lý" để kỳ tháng này vẫn được tạo
            Calendar lastMonth = Calendar.getInstance();
            lastMonth.add(Calendar.MONTH, -1);
            r.lastCreated = dueDate(lastMonth, r.dayOfMonth);
        } else {
            r.lastCreated = dueThisMonth;
        }

        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL("INSERT INTO recurring (user_id, wallet_id, category_id, amount, type, note, "
                        + "day_of_month, last_created) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{r.userId, r.walletId, r.categoryId, r.amount, r.type, r.note,
                        r.dayOfMonth, r.lastCreated});
    }

    /** Sửa lịch đã có (giữ nguyên last_created để không tạo trùng kỳ đã tạo). */
    public void update(Recurring r) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL("UPDATE recurring SET wallet_id = ?, category_id = ?, amount = ?, type = ?, "
                        + "note = ?, day_of_month = ? WHERE id = ? AND user_id = ?",
                new Object[]{r.walletId, r.categoryId, r.amount, r.type, r.note,
                        r.dayOfMonth, r.id, r.userId});
    }

    /** Xoá lịch. Các giao dịch đã tạo trước đó vẫn giữ nguyên. */
    public void delete(int id, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL("DELETE FROM recurring WHERE id = ? AND user_id = ?", new Object[]{id, userId});
    }

    /**
     * Tạo các giao dịch đã đến hạn mà chưa tạo (gọi khi mở Trang chủ / Lịch sử / Định kỳ).
     * Mở app trễ nhiều tháng thì tạo bù đủ từng tháng, đúng ngày đến hạn của tháng đó.
     * Trả về số giao dịch vừa tạo.
     */
    public int generateDue(int userId) {
        if (userId <= 0) return 0;
        String today = today();
        int created = 0;
        List<Transaction> expenses = new ArrayList<>();
        SQLiteDatabase db = DatabaseHelper.open(context);

        // Gói trong một transaction SQLite: tạo giao dịch và cập nhật last_created cùng lúc
        db.beginTransaction();
        try {
            for (Recurring r : getAll(userId)) {
                // Tháng của kỳ tiếp theo = tháng sau tháng của last_created
                Calendar month = monthOf(r.lastCreated);
                month.add(Calendar.MONTH, 1);
                String last = r.lastCreated;

                // Giới hạn 120 kỳ (10 năm) để chắc chắn vòng lặp luôn dừng
                for (int i = 0; i < 120; i++) {
                    String due = dueDate(month, r.dayOfMonth);
                    if (due.compareTo(today) > 0) break; // chưa đến hạn

                    db.execSQL("INSERT INTO transactions (user_id, wallet_id, category_id, amount, "
                                    + "type, date, note, image_path) VALUES (?, ?, ?, ?, ?, ?, ?, NULL)",
                            new Object[]{userId, r.walletId, r.categoryId, r.amount, r.type, due, r.note});
                    created++;
                    last = due;

                    // Ghi nhớ khoản chi để kiểm tra ngân sách sau khi lưu xong
                    if (!r.isIncome()) {
                        Transaction t = new Transaction();
                        t.userId = userId;
                        t.categoryId = r.categoryId;
                        t.type = r.type;
                        t.date = due;
                        expenses.add(t);
                    }
                    month.add(Calendar.MONTH, 1);
                }

                if (last != null && !last.equals(r.lastCreated)) {
                    db.execSQL("UPDATE recurring SET last_created = ? WHERE id = ?",
                            new Object[]{last, r.id});
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }

        // Kiểm tra ngân sách của Hải (H5) cho các khoản chi vừa tạo
        for (Transaction t : expenses) {
            TransactionRepository.checkBudget(context, t);
        }
        return created;
    }

    /** Ngày đến hạn kỳ tiếp theo của một lịch (để hiển thị). */
    public static String nextDueDate(Recurring r) {
        Calendar month = monthOf(r.lastCreated);
        month.add(Calendar.MONTH, 1);
        return dueDate(month, r.dayOfMonth);
    }

    /** Ngày hôm nay dạng yyyy-MM-dd. */
    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().getTime());
    }

    /** Lấy ngày đến hạn trong tháng của cal; tháng thiếu ngày (VD ngày 31 tháng 2) thì lấy ngày cuối tháng. */
    private static String dueDate(Calendar cal, int dayOfMonth) {
        Calendar c = (Calendar) cal.clone();
        c.set(Calendar.DAY_OF_MONTH, 1);
        int day = Math.min(dayOfMonth, c.getActualMaximum(Calendar.DAY_OF_MONTH));
        c.set(Calendar.DAY_OF_MONTH, day);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    /** Đổi chuỗi yyyy-MM-dd thành Calendar ở ngày 1 của tháng đó (lỗi thì lấy tháng trước). */
    private static Calendar monthOf(String isoDate) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        try {
            cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate));
            cal.set(Calendar.DAY_OF_MONTH, 1);
        } catch (Exception e) {
            cal.add(Calendar.MONTH, -1);
        }
        return cal;
    }
}
