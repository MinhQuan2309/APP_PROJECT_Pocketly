package com.example.pocketly;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/** Truy vấn bảng saving_goals (P5, Phúc phụ trách). */
public class SavingGoalRepository {

    private final Context context;

    public SavingGoalRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    public List<SavingGoal> getAll(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<SavingGoal> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id, user_id, name, target_amount, saved_amount, deadline "
                        + "FROM saving_goals WHERE user_id = ? ORDER BY id DESC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                list.add(new SavingGoal(
                        c.getInt(0),
                        c.getInt(1),
                        c.getString(2),
                        c.getLong(3),
                        c.getLong(4),
                        c.getString(5)
                ));
            }
        }
        return list;
    }

    public void insert(SavingGoal goal) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "INSERT INTO saving_goals (user_id, name, target_amount, saved_amount, deadline) "
                        + "VALUES (?, ?, ?, ?, ?)",
                new Object[]{
                        goal.userId,
                        goal.name.trim(),
                        goal.targetAmount,
                        Math.max(0L, goal.savedAmount),
                        goal.deadline
                }
        );
    }

    public void update(SavingGoal goal) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "UPDATE saving_goals SET name = ?, target_amount = ?, saved_amount = ?, deadline = ? "
                        + "WHERE id = ? AND user_id = ?",
                new Object[]{
                        goal.name.trim(),
                        goal.targetAmount,
                        Math.max(0L, goal.savedAmount),
                        goal.deadline,
                        goal.id,
                        goal.userId
                }
        );
    }

    /** Cộng thêm tiền vào mục tiêu tiết kiệm (saved_amount = saved_amount + amount). */
    public void addDeposit(int goalId, int userId, long amount) {
        if (amount <= 0) return;
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "UPDATE saving_goals SET saved_amount = saved_amount + ? WHERE id = ? AND user_id = ?",
                new Object[]{amount, goalId, userId}
        );
    }

    public void delete(int goalId, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "DELETE FROM saving_goals WHERE id = ? AND user_id = ?",
                new Object[]{goalId, userId}
        );
    }

    /**
     * Phân tích số tiền nguyên không âm; chấp nhận dấu chấm/phẩy phân cách nghìn.
     * Trả về -1 nếu không hợp lệ (rỗng, có chữ, số âm, tràn số).
     */
    public static long parseNonNegativeAmount(String raw) {
        if (raw == null) return -1L;
        String cleaned = raw.trim().replace(".", "").replace(",", "").replace(" ", "");
        if (cleaned.isEmpty()) return -1L;
        for (int i = 0; i < cleaned.length(); i++) {
            if (!Character.isDigit(cleaned.charAt(i))) {
                return -1L;
            }
        }
        try {
            return Long.parseLong(cleaned);
        } catch (NumberFormatException e) {
            return -1L;
        }
    }
}
