package com.example.pocketly;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * Quản lý khởi tạo SQLite database (7 bảng) và dữ liệu mặc định cho user mới (H1).
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "pocketly.db";
    public static final int DB_VERSION = 2;

    private static DatabaseHelper instance;

    public DatabaseHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context);
        }
        return instance;
    }

    public static SQLiteDatabase open(Context context) {
        return getInstance(context).getWritableDatabase();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createTables(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        createTables(db);
    }

    private void createTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS users ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "username TEXT NOT NULL, "
                + "email TEXT NOT NULL UNIQUE, "
                + "password TEXT NOT NULL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS wallets ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "name TEXT NOT NULL, "
                + "type TEXT NOT NULL, "
                + "initial_balance INTEGER DEFAULT 0)");

        db.execSQL("CREATE TABLE IF NOT EXISTS categories ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "name TEXT NOT NULL, "
                + "type TEXT NOT NULL, "
                + "icon TEXT, "
                + "color TEXT)");

        db.execSQL("CREATE TABLE IF NOT EXISTS transactions ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "wallet_id INTEGER NOT NULL, "
                + "category_id INTEGER NOT NULL, "
                + "amount INTEGER NOT NULL, "
                + "type TEXT NOT NULL, "
                + "date TEXT NOT NULL, "
                + "note TEXT, "
                + "image_path TEXT)");

        db.execSQL("CREATE TABLE IF NOT EXISTS budgets ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "category_id INTEGER NOT NULL, "
                + "month TEXT NOT NULL, "
                + "limit_amount INTEGER NOT NULL, "
                + "alerted_80 INTEGER DEFAULT 0, "
                + "alerted_100 INTEGER DEFAULT 0, "
                + "UNIQUE(user_id, category_id, month))");

        db.execSQL("CREATE TABLE IF NOT EXISTS recurring ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "wallet_id INTEGER NOT NULL, "
                + "category_id INTEGER NOT NULL, "
                + "amount INTEGER NOT NULL, "
                + "type TEXT NOT NULL, "
                + "note TEXT, "
                + "day_of_month INTEGER NOT NULL, "
                + "last_created TEXT)");

        db.execSQL("CREATE TABLE IF NOT EXISTS saving_goals ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "name TEXT NOT NULL, "
                + "target_amount INTEGER NOT NULL, "
                + "saved_amount INTEGER DEFAULT 0, "
                + "deadline TEXT)");

        db.execSQL("CREATE TABLE IF NOT EXISTS wallet_transfers ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "user_id INTEGER NOT NULL, "
                + "from_wallet_id INTEGER NOT NULL, "
                + "to_wallet_id INTEGER NOT NULL, "
                + "amount INTEGER NOT NULL, "
                + "date TEXT NOT NULL, "
                + "note TEXT)");
    }

    /**
     * Gọi ngay sau khi đăng ký tài khoản mới để tạo ví Tiền mặt và danh mục mẫu cho userId.
     */
    public static void seedDefaultData(Context context, int userId) {
        seedDefaultData(open(context), userId);
    }

    public static void seedDefaultData(SQLiteDatabase db, int userId) {
        if (userId <= 0) return;

        db.beginTransaction();
        try {
            if (!hasRowsForUser(db, "wallets", userId)) {
                db.execSQL(
                        "INSERT INTO wallets (user_id, name, type, initial_balance) VALUES (?, ?, ?, ?)",
                        new Object[]{userId, "Tiền mặt", "cash", 0L}
                );
            }

            if (!hasRowsForUser(db, "categories", userId)) {
                String[][] defaults = {
                        {"Ăn uống", "expense", "ic_cat_food", "#EE6108"},
                        {"Di chuyển", "expense", "ic_cat_transport", "#26DBF0"},
                        {"Mua sắm", "expense", "ic_cat_shopping", "#E64980"},
                        {"Hoá đơn", "expense", "ic_cat_bills", "#F0B726"},
                        {"Giải trí", "expense", "ic_cat_entertainment", "#7950F2"},
                        {"Y tế", "expense", "ic_cat_health", "#D52D60"},
                        {"Lương", "income", "ic_cat_salary", "#008572"},
                        {"Thưởng", "income", "ic_cat_bonus", "#55A939"}
                };
                for (String[] item : defaults) {
                    db.execSQL(
                            "INSERT INTO categories (user_id, name, type, icon, color) VALUES (?, ?, ?, ?, ?)",
                            new Object[]{userId, item[0], item[1], item[2], item[3]}
                    );
                }
            }

            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static boolean hasRowsForUser(SQLiteDatabase db, String table, int userId) {
        try (Cursor cursor = db.rawQuery(
                "SELECT 1 FROM " + table + " WHERE user_id = ? LIMIT 1",
                new String[]{String.valueOf(userId)})) {
            return cursor.moveToFirst();
        }
    }
}
