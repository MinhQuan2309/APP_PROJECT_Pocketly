package com.example.pocketly;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Truy vấn bảng transactions (T1-T5, Thiện phụ trách).
 * Chỉ mở database qua DatabaseHelper.open(context), không sửa DatabaseHelper của Hải.
 * Mọi câu truy vấn đều lọc theo user_id của người đang đăng nhập.
 */
public class TransactionRepository {

    // Các kiểu sắp xếp trong bộ lọc (T5)
    public static final int SORT_NEWEST = 0;
    public static final int SORT_OLDEST = 1;
    public static final int SORT_AMOUNT_DESC = 2;
    public static final int SORT_AMOUNT_ASC = 3;

    // Các kiểu chọn thời gian trong bộ lọc (T5)
    public static final int TIME_ALL = 0;
    public static final int TIME_DAY = 1;
    public static final int TIME_WEEK = 2;
    public static final int TIME_MONTH = 3;
    public static final int TIME_CUSTOM = 4;

    /** Các điều kiện tìm kiếm và lọc của màn Lịch sử. Giá trị null hoặc -1 nghĩa là không lọc. */
    public static class Filter {
        public String keyword = "";
        public int timeMode = TIME_ALL;
        public String fromDate;                 // yyyy-MM-dd
        public String toDate;                   // yyyy-MM-dd
        public String type;                     // "income", "expense" hoặc null
        public List<Integer> categoryIds = new ArrayList<>();
        public int walletId = -1;
        public long minAmount = -1;
        public long maxAmount = -1;
        public int sort = SORT_NEWEST;

        /** Tạo bản sao để bảng lọc sửa thoải mái, bấm Áp dụng mới ghi đè bản thật. */
        public Filter copy() {
            Filter f = new Filter();
            f.keyword = keyword;
            f.timeMode = timeMode;
            f.fromDate = fromDate;
            f.toDate = toDate;
            f.type = type;
            f.categoryIds = new ArrayList<>(categoryIds);
            f.walletId = walletId;
            f.minAmount = minAmount;
            f.maxAmount = maxAmount;
            f.sort = sort;
            return f;
        }

        /** Đếm số điều kiện trong bảng lọc đang bật (không tính ô tìm kiếm và chip ví). */
        public int countActive() {
            int count = 0;
            if (timeMode != TIME_ALL) count++;
            if (type != null) count++;
            if (!categoryIds.isEmpty()) count++;
            if (minAmount >= 0 || maxAmount >= 0) count++;
            if (sort != SORT_NEWEST) count++;
            return count;
        }
    }

    // Phần SELECT chung: lấy giao dịch kèm tên danh mục và tên ví
    private static final String SELECT_FULL = "SELECT t.id, t.user_id, t.wallet_id, t.category_id, "
            + "t.amount, t.type, t.date, t.note, t.image_path, "
            + "COALESCE(c.name, 'Khác'), c.icon, c.color, COALESCE(w.name, 'Ví') "
            + "FROM transactions t "
            + "LEFT JOIN categories c ON c.id = t.category_id AND c.user_id = t.user_id "
            + "LEFT JOIN wallets w ON w.id = t.wallet_id AND w.user_id = t.user_id ";

    private final Context context;

    public TransactionRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Thêm giao dịch mới (T1). */
    public void insert(Transaction t) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL("INSERT INTO transactions "
                        + "(user_id, wallet_id, category_id, amount, type, date, note, image_path) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                new Object[]{t.userId, t.walletId, t.categoryId, t.amount, t.type,
                        t.date, t.note, t.imagePath});
    }

    /** Sửa giao dịch đã có (T1). Điều kiện user_id để không sửa nhầm dữ liệu người khác. */
    public void update(Transaction t) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL("UPDATE transactions SET wallet_id = ?, category_id = ?, amount = ?, type = ?, "
                        + "date = ?, note = ?, image_path = ? WHERE id = ? AND user_id = ?",
                new Object[]{t.walletId, t.categoryId, t.amount, t.type, t.date,
                        t.note, t.imagePath, t.id, t.userId});
    }

    /** Xoá giao dịch và xoá luôn file ảnh hoá đơn đi kèm (T3). */
    public void delete(int id, int userId) {
        Transaction old = getById(id, userId);
        if (old == null) return;
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL("DELETE FROM transactions WHERE id = ? AND user_id = ?",
                new Object[]{id, userId});
        deleteImageFile(old.imagePath);
    }

    /** Lấy một giao dịch theo id, trả về null nếu không có hoặc không thuộc user này. */
    public Transaction getById(int id, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        try (Cursor c = db.rawQuery(SELECT_FULL + "WHERE t.id = ? AND t.user_id = ?",
                new String[]{String.valueOf(id), String.valueOf(userId)})) {
            if (c.moveToFirst()) {
                return readRow(c);
            }
        }
        return null;
    }

    /**
     * Tìm kiếm và lọc giao dịch (T4, T5). Ghép từng điều kiện vào câu WHERE,
     * giá trị luôn truyền qua dấu ? để tránh SQL injection.
     */
    public List<Transaction> search(int userId, Filter f) {
        StringBuilder where = new StringBuilder("WHERE t.user_id = ?");
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(userId));

        // Tìm theo ghi chú hoặc tên danh mục
        if (f.keyword != null && !f.keyword.trim().isEmpty()) {
            where.append(" AND (t.note LIKE ? ESCAPE '\\' OR c.name LIKE ? ESCAPE '\\')");
            String like = "%" + escapeLike(f.keyword.trim()) + "%";
            args.add(like);
            args.add(like);
        }
        // Khoảng ngày: ngày lưu dạng yyyy-MM-dd nên so sánh chuỗi là đúng thứ tự
        if (f.fromDate != null) {
            where.append(" AND t.date >= ?");
            args.add(f.fromDate);
        }
        if (f.toDate != null) {
            where.append(" AND t.date <= ?");
            args.add(f.toDate);
        }
        // Thu hoặc chi
        if (f.type != null) {
            where.append(" AND t.type = ?");
            args.add(f.type);
        }
        // Ví (chip lọc nhanh)
        if (f.walletId != -1) {
            where.append(" AND t.wallet_id = ?");
            args.add(String.valueOf(f.walletId));
        }
        // Nhiều danh mục: tạo đủ số dấu ? trong IN (...)
        if (!f.categoryIds.isEmpty()) {
            where.append(" AND t.category_id IN (");
            for (int i = 0; i < f.categoryIds.size(); i++) {
                where.append(i == 0 ? "?" : ", ?");
                args.add(String.valueOf(f.categoryIds.get(i)));
            }
            where.append(")");
        }
        // Khoảng số tiền
        if (f.minAmount >= 0) {
            where.append(" AND t.amount >= ?");
            args.add(String.valueOf(f.minAmount));
        }
        if (f.maxAmount >= 0) {
            where.append(" AND t.amount <= ?");
            args.add(String.valueOf(f.maxAmount));
        }

        String sql = SELECT_FULL + where + " ORDER BY " + orderBy(f.sort);
        List<Transaction> list = new ArrayList<>();
        SQLiteDatabase db = DatabaseHelper.open(context);
        try (Cursor c = db.rawQuery(sql, args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                list.add(readRow(c));
            }
        }
        return list;
    }

    /** Chuyển kiểu sắp xếp thành câu ORDER BY cố định (không ghép chữ người dùng nhập). */
    private static String orderBy(int sort) {
        if (sort == SORT_OLDEST) return "t.date ASC, t.id ASC";
        if (sort == SORT_AMOUNT_DESC) return "t.amount DESC, t.date DESC, t.id DESC";
        if (sort == SORT_AMOUNT_ASC) return "t.amount ASC, t.date DESC, t.id DESC";
        return "t.date DESC, t.id DESC";
    }

    /** Thêm dấu \ trước %, _ để người dùng gõ các ký tự này vẫn tìm đúng. */
    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** Đọc một dòng Cursor (theo thứ tự cột của SELECT_FULL) thành Transaction. */
    private Transaction readRow(Cursor c) {
        Transaction t = new Transaction();
        t.id = c.getInt(0);
        t.userId = c.getInt(1);
        t.walletId = c.getInt(2);
        t.categoryId = c.getInt(3);
        t.amount = c.getLong(4);
        t.type = c.getString(5);
        t.date = c.getString(6);
        t.note = c.getString(7);
        t.imagePath = c.getString(8);
        t.categoryName = c.getString(9);
        t.categoryIcon = c.getString(10);
        t.categoryColor = c.getString(11);
        t.walletName = c.getString(12);
        return t;
    }

    /**
     * Đọc số tiền người dùng nhập. Chấp nhận "1500000" hoặc "1.500.000".
     * Trả về -1 nếu bỏ trống, có chữ, số âm hoặc quá lớn.
     */
    public static long parseAmount(String raw) {
        if (raw == null) return -1;
        String s = raw.trim();
        if (!s.matches("^\\d+$") && !s.matches("^\\d{1,3}(\\.\\d{3})+$")) {
            return -1;
        }
        String digits = s.replace(".", "");
        if (digits.length() > 15) return -1; // giới hạn để không tràn kiểu long
        return Long.parseLong(digits);
    }

    /** Xoá file ảnh hoá đơn nếu có. */
    public static void deleteImageFile(String path) {
        if (path == null || path.isEmpty()) return;
        File file = new File(path);
        if (file.exists()) {
            file.delete();
        }
    }

    /**
     * Gọi hàm kiểm tra ngân sách của Hải (H5) sau khi lưu một khoản chi.
     * Quy ước hàm: BudgetAlert.checkBudget(Context context, int userId, int categoryId, String month),
     * month dạng yyyy-MM. Gọi gián tiếp bằng tên lớp để khi Hải chưa gộp BudgetAlert vào dev
     * thì app vẫn biên dịch và chạy bình thường (giống cách Trang chủ mở màn hình của người khác).
     */
    public static void checkBudget(Context context, Transaction t) {
        if (t.isIncome() || t.date == null || t.date.length() < 7) return;
        try {
            Class<?> alert = Class.forName(TransactionRepository.class.getPackage().getName() + ".BudgetAlert");
            Method method = alert.getMethod("checkBudget",
                    Context.class, int.class, int.class, String.class);
            method.invoke(null, context, t.userId, t.categoryId, t.date.substring(0, 7));
        } catch (Exception e) {
            // Chưa có BudgetAlert hoặc khác chữ ký hàm: bỏ qua, không làm văng app
        }
    }
}
