package com.example.pocketly;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;

import java.util.ArrayList;
import java.util.List;

/**
 * Truy vấn bảng categories (H2). Các màn Giao dịch (T1, T5) và Thống kê (P2) gọi trực tiếp lớp này.
 */
public class CategoryRepository {

    public static final String[] ICON_NAMES = {
            "ic_cat_food",
            "ic_cat_transport",
            "ic_cat_shopping",
            "ic_cat_bills",
            "ic_cat_entertainment",
            "ic_cat_health",
            "ic_cat_education",
            "ic_cat_home",
            "ic_cat_salary",
            "ic_cat_bonus",
            "ic_cat_invest",
            "ic_cat_other"
    };

    public static final String[] COLOR_HEXES = {
            "#EE6108",
            "#26DBF0",
            "#E64980",
            "#F0B726",
            "#7950F2",
            "#D52D60",
            "#008572",
            "#55A939"
    };

    private final Context context;

    public CategoryRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * Lấy userId đang đăng nhập; khi chưa có Q5 (userId = -1) dùng tạm user 1 và tạo sẵn dữ liệu mẫu để test.
     */
    public static int resolveUserId(Context context) {
        int userId = Session.getUserId(context);
        if (userId != -1) {
            return userId;
        }
        DatabaseHelper.seedDefaultData(context, 1);
        return 1;
    }

    public static int getIconResId(String iconName) {
        if (iconName == null) return R.drawable.ic_cat_other;
        switch (iconName) {
            case "ic_cat_food":
                return R.drawable.ic_cat_food;
            case "ic_cat_transport":
                return R.drawable.ic_cat_transport;
            case "ic_cat_shopping":
                return R.drawable.ic_cat_shopping;
            case "ic_cat_bills":
                return R.drawable.ic_cat_bills;
            case "ic_cat_entertainment":
                return R.drawable.ic_cat_entertainment;
            case "ic_cat_health":
                return R.drawable.ic_cat_health;
            case "ic_cat_education":
                return R.drawable.ic_cat_education;
            case "ic_cat_home":
                return R.drawable.ic_cat_home;
            case "ic_cat_salary":
                return R.drawable.ic_cat_salary;
            case "ic_cat_bonus":
                return R.drawable.ic_cat_bonus;
            case "ic_cat_invest":
                return R.drawable.ic_cat_invest;
            default:
                return R.drawable.ic_cat_other;
        }
    }

    public static int parseColor(String colorHex) {
        if (colorHex == null || colorHex.isEmpty()) {
            return Color.parseColor(COLOR_HEXES[6]);
        }
        try {
            return Color.parseColor(colorHex);
        } catch (IllegalArgumentException e) {
            return Color.parseColor(COLOR_HEXES[6]);
        }
    }

    public List<Category> getAll(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<Category> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id, user_id, name, type, icon, color FROM categories WHERE user_id = ? ORDER BY id ASC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                list.add(readRow(c));
            }
        }
        return list;
    }

    public List<Category> getByType(int userId, String type) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<Category> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id, user_id, name, type, icon, color FROM categories WHERE user_id = ? AND type = ? ORDER BY id ASC",
                new String[]{String.valueOf(userId), type})) {
            while (c.moveToNext()) {
                list.add(readRow(c));
            }
        }
        return list;
    }

    public Category getById(int id, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        try (Cursor c = db.rawQuery(
                "SELECT id, user_id, name, type, icon, color FROM categories WHERE id = ? AND user_id = ?",
                new String[]{String.valueOf(id), String.valueOf(userId)})) {
            if (c.moveToFirst()) {
                return readRow(c);
            }
        }
        return null;
    }

    public boolean existsByName(int userId, String type, String name, int excludeId) {
        String target = name.trim();
        for (Category item : getByType(userId, type)) {
            if (item.id != excludeId && item.name.trim().equalsIgnoreCase(target)) {
                return true;
            }
        }
        return false;
    }

    public void insert(Category c) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "INSERT INTO categories (user_id, name, type, icon, color) VALUES (?, ?, ?, ?, ?)",
                new Object[]{c.userId, c.name.trim(), c.type, c.icon, c.color}
        );
    }

    public void update(Category c) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "UPDATE categories SET name = ?, type = ?, icon = ?, color = ? WHERE id = ? AND user_id = ?",
                new Object[]{c.name.trim(), c.type, c.icon, c.color, c.id, c.userId}
        );
    }

    public boolean isUsed(int categoryId, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String[] args = {String.valueOf(categoryId), String.valueOf(userId)};
        try (Cursor c = db.rawQuery(
                "SELECT 1 FROM transactions WHERE category_id = ? AND user_id = ? LIMIT 1", args)) {
            if (c.moveToFirst()) return true;
        }
        try (Cursor c = db.rawQuery(
                "SELECT 1 FROM recurring WHERE category_id = ? AND user_id = ? LIMIT 1", args)) {
            return c.moveToFirst();
        }
    }

    /**
     * Không cho xoá nếu danh mục đã gắn với giao dịch để tránh mất dữ liệu lịch sử/biểu đồ.
     */
    public boolean delete(int categoryId, int userId) {
        if (isUsed(categoryId, userId)) {
            return false;
        }
        SQLiteDatabase db = DatabaseHelper.open(context);
        Object[] args = {categoryId, userId};
        db.beginTransaction();
        try {
            db.execSQL("DELETE FROM budgets WHERE category_id = ? AND user_id = ?", args);
            db.execSQL("DELETE FROM categories WHERE id = ? AND user_id = ?", args);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return true;
    }

    private Category readRow(Cursor c) {
        return new Category(
                c.getInt(0),
                c.getInt(1),
                c.getString(2),
                c.getString(3),
                c.getString(4),
                c.getString(5)
        );
    }
}
