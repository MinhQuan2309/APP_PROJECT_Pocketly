package com.example.pocketly;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Đọc/ghi bảng users (Q5, Quân phụ trách): đăng ký, đăng nhập.
 * Mật khẩu không lưu nguyên văn mà lưu dạng băm SHA-256.
 */
public class UserRepository {

    /** Thông tin tài khoản trả về sau khi đăng nhập / đăng ký thành công. */
    public static class User {
        public int id;
        public String username;
        public String email;

        public User(int id, String username, String email) {
            this.id = id;
            this.username = username;
            this.email = email;
        }
    }

    private final SQLiteDatabase db;
    private final Context context;

    public UserRepository(Context context) {
        this.context = context.getApplicationContext();
        this.db = DatabaseHelper.open(context);
    }

    /** Email đã có người dùng chưa (so sánh không phân biệt hoa thường). */
    public boolean isEmailTaken(String email) {
        Cursor c = db.rawQuery("SELECT id FROM users WHERE email = ? LIMIT 1",
                new String[]{normalizeEmail(email)});
        boolean taken = c.moveToFirst();
        c.close();
        return taken;
    }

    /**
     * Tạo tài khoản mới và tạo sẵn ví Tiền mặt + danh mục mẫu cho tài khoản đó.
     * Trả về null nếu email đã tồn tại.
     */
    public User register(String username, String email, String password) {
        String cleanEmail = normalizeEmail(email);
        if (isEmailTaken(cleanEmail)) {
            return null;
        }

        ContentValues values = new ContentValues();
        values.put("username", username.trim());
        values.put("email", cleanEmail);
        values.put("password", hashPassword(password));
        long id = db.insert("users", null, values);
        if (id == -1) {
            return null;
        }

        DatabaseHelper.seedDefaultData(context, (int) id);
        return new User((int) id, username.trim(), cleanEmail);
    }

    /** Trả về tài khoản nếu email và mật khẩu đúng, ngược lại trả về null. */
    public User login(String email, String password) {
        Cursor c = db.rawQuery(
                "SELECT id, username, email FROM users WHERE email = ? AND password = ? LIMIT 1",
                new String[]{normalizeEmail(email), hashPassword(password)});
        User user = null;
        if (c.moveToFirst()) {
            user = new User(c.getInt(0), c.getString(1), c.getString(2));
        }
        c.close();
        return user;
    }

    /**
     * Đổi mật khẩu (Q6). Trả về false nếu mật khẩu hiện tại không đúng.
     */
    public boolean changePassword(int userId, String currentPassword, String newPassword) {
        Cursor c = db.rawQuery("SELECT id FROM users WHERE id = ? AND password = ? LIMIT 1",
                new String[]{String.valueOf(userId), hashPassword(currentPassword)});
        boolean correct = c.moveToFirst();
        c.close();
        if (!correct) {
            return false;
        }

        ContentValues values = new ContentValues();
        values.put("password", hashPassword(newPassword));
        db.update("users", values, "id = ?", new String[]{String.valueOf(userId)});
        return true;
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    /** Băm mật khẩu bằng SHA-256, kết quả là chuỗi hex 64 ký tự. */
    public static String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            // Android luôn có SHA-256, nhánh này không xảy ra
            throw new IllegalStateException(e);
        }
    }
}
