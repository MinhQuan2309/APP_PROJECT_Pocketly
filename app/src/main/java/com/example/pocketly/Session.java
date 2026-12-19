package com.example.pocketly;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Lưu và gọi lại thông tin người dùng bằng SharedPreferences.
 * Cách dùng ở mọi màn hình: int userId = Session.getUserId(this);
 */
public final class Session {

    private Session() {
    }

    private static final String PREF_NAME = "PocketlyPrefs";

    // Thông tin đăng nhập
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_EMAIL = "email";

    // Cài đặt (khoá app, nhắc nhở)
    private static final String KEY_PIN_ENABLED = "pin_enabled";
    private static final String KEY_PIN_CODE = "pin_code";
    private static final String KEY_REMINDER_ENABLED = "reminder_enabled";
    private static final String KEY_REMINDER_TIME = "reminder_time";
    private static final String KEY_DARK_MODE = "dark_mode";

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    // ---------- Đăng nhập ----------

    public static void saveLogin(Context context, int userId, String username, String email) {
        SharedPreferences.Editor editor = prefs(context).edit();
        editor.putInt(KEY_USER_ID, userId);
        editor.putString(KEY_USERNAME, username);
        editor.putString(KEY_EMAIL, email);
        editor.apply();
    }

    /** Trả về -1 nếu chưa đăng nhập. */
    public static int getUserId(Context context) {
        return prefs(context).getInt(KEY_USER_ID, -1);
    }

    public static String getUsername(Context context) {
        return prefs(context).getString(KEY_USERNAME, "");
    }

    public static String getEmail(Context context) {
        return prefs(context).getString(KEY_EMAIL, "");
    }

    public static boolean isLoggedIn(Context context) {
        return getUserId(context) != -1;
    }

    /** Đăng xuất: chỉ xoá thông tin đăng nhập, giữ lại cài đặt. */
    public static void logout(Context context) {
        SharedPreferences.Editor editor = prefs(context).edit();
        editor.remove(KEY_USER_ID);
        editor.remove(KEY_USERNAME);
        editor.remove(KEY_EMAIL);
        editor.apply();
    }

    /** Xoá toàn bộ, kể cả cài đặt. */
    public static void clear(Context context) {
        SharedPreferences.Editor editor = prefs(context).edit();
        editor.clear();
        editor.apply();
    }

    // ---------- Khoá ứng dụng ----------

    public static void savePin(Context context, boolean enabled, String pinCode) {
        SharedPreferences.Editor editor = prefs(context).edit();
        editor.putBoolean(KEY_PIN_ENABLED, enabled);
        editor.putString(KEY_PIN_CODE, pinCode);
        editor.apply();
    }

    public static boolean isPinEnabled(Context context) {
        return prefs(context).getBoolean(KEY_PIN_ENABLED, false);
    }

    public static String getPinCode(Context context) {
        return prefs(context).getString(KEY_PIN_CODE, "");
    }

    // ---------- Nhắc nhập chi tiêu ----------

    /** time dạng "HH:mm", ví dụ "21:00". */
    public static void saveReminder(Context context, boolean enabled, String time) {
        SharedPreferences.Editor editor = prefs(context).edit();
        editor.putBoolean(KEY_REMINDER_ENABLED, enabled);
        editor.putString(KEY_REMINDER_TIME, time);
        editor.apply();
    }

    public static boolean isReminderEnabled(Context context) {
        return prefs(context).getBoolean(KEY_REMINDER_ENABLED, false);
    }

    public static String getReminderTime(Context context) {
        return prefs(context).getString(KEY_REMINDER_TIME, "21:00");
    }

    // ---------- Chế độ tối (Dark Mode) ----------

    public static void saveDarkMode(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_DARK_MODE, enabled).apply();
    }

    public static boolean isDarkMode(Context context) {
        return prefs(context).getBoolean(KEY_DARK_MODE, false);
    }

    public static void applyDarkMode(Context context) {
        AppCompatDelegate.setDefaultNightMode(isDarkMode(context)
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }
}
