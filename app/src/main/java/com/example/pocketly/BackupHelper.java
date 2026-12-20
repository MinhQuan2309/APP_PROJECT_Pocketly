package com.example.pocketly;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sao lưu và khôi phục toàn bộ dữ liệu người dùng lên Firebase Firestore theo email (H6).
 */
public class BackupHelper {

    private static final String COLLECTION_BACKUPS = "backups";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static class BackupInfo {
        public long updatedAt;
        public int wallets;
        public int categories;
        public int transactions;
        public int budgets;
        public int recurring;
        public int savingGoals;
    }

    public interface Callback {
        void onSuccess();
        void onError(String message);
    }

    public interface StatusCallback {
        void onLoaded(BackupInfo info);
        void onError(String message);
    }

    private final Context context;

    public BackupHelper(Context context) {
        this.context = context.getApplicationContext();
    }

    public BackupInfo getLocalSummary(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        BackupInfo info = new BackupInfo();
        info.wallets = countForUser(db, "wallets", userId);
        info.categories = countForUser(db, "categories", userId);
        info.transactions = countForUser(db, "transactions", userId);
        info.budgets = countForUser(db, "budgets", userId);
        info.recurring = countForUser(db, "recurring", userId);
        info.savingGoals = countForUser(db, "saving_goals", userId);
        return info;
    }

    public void fetchCloudStatus(String email, StatusCallback callback) {
        String docId = docIdOf(email);
        if (docId == null) {
            MAIN.post(() -> callback.onLoaded(null));
            return;
        }
        FirebaseFirestore.getInstance()
                .collection(COLLECTION_BACKUPS)
                .document(docId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        callback.onLoaded(null);
                        return;
                    }
                    callback.onLoaded(parseBackupInfo(doc));
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void backup(int userId, String email, String username, Callback callback) {
        String docId = docIdOf(email);
        if (userId <= 0 || docId == null) {
            MAIN.post(() -> callback.onError(context.getString(R.string.backup_error_no_account)));
            return;
        }

        IO.execute(() -> {
            try {
                SQLiteDatabase db = DatabaseHelper.open(context);
                Map<String, Object> data = new HashMap<>();
                data.put("email", UserRepository.normalizeEmail(email));
                data.put("username", username != null ? username : "");
                data.put("updated_at", System.currentTimeMillis());
                data.put("wallets", exportWallets(db, userId));
                data.put("categories", exportCategories(db, userId));
                data.put("transactions", exportTransactions(db, userId));
                data.put("budgets", exportBudgets(db, userId));
                data.put("recurring", exportRecurring(db, userId));
                data.put("saving_goals", exportSavingGoals(db, userId));
                data.put("wallet_transfers", exportWalletTransfers(db, userId));

                FirebaseFirestore.getInstance()
                        .collection(COLLECTION_BACKUPS)
                        .document(docId)
                        .set(data)
                        .addOnSuccessListener(unused -> MAIN.post(callback::onSuccess))
                        .addOnFailureListener(e -> MAIN.post(() -> callback.onError(e.getMessage())));
            } catch (Exception e) {
                MAIN.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    public void restore(int userId, String email, Callback callback) {
        String docId = docIdOf(email);
        if (userId <= 0 || docId == null) {
            MAIN.post(() -> callback.onError(context.getString(R.string.backup_error_no_account)));
            return;
        }

        FirebaseFirestore.getInstance()
                .collection(COLLECTION_BACKUPS)
                .document(docId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        callback.onError(context.getString(R.string.backup_error_not_found));
                        return;
                    }
                    IO.execute(() -> {
                        try {
                            applyRestore(userId, doc);
                            MAIN.post(callback::onSuccess);
                        } catch (Exception e) {
                            MAIN.post(() -> callback.onError(e.getMessage()));
                        }
                    });
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    /**
     * Khôi phục toàn bộ bảng trong 1 transaction và ánh xạ lại wallet_id, category_id mới.
     */
    private void applyRestore(int userId, DocumentSnapshot doc) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<Map<String, Object>> wallets = asMapList(doc.get("wallets"));
        List<Map<String, Object>> categories = asMapList(doc.get("categories"));
        List<Map<String, Object>> transactions = asMapList(doc.get("transactions"));
        List<Map<String, Object>> budgets = asMapList(doc.get("budgets"));
        List<Map<String, Object>> recurring = asMapList(doc.get("recurring"));
        List<Map<String, Object>> goals = asMapList(doc.get("saving_goals"));
        List<Map<String, Object>> transfers = asMapList(doc.get("wallet_transfers"));

        Object[] uidArg = {userId};
        Map<Integer, Integer> walletIdMap = new HashMap<>();
        Map<Integer, Integer> categoryIdMap = new HashMap<>();

        db.beginTransaction();
        try {
            db.execSQL("DELETE FROM transactions WHERE user_id = ?", uidArg);
            db.execSQL("DELETE FROM budgets WHERE user_id = ?", uidArg);
            db.execSQL("DELETE FROM recurring WHERE user_id = ?", uidArg);
            db.execSQL("DELETE FROM saving_goals WHERE user_id = ?", uidArg);
            db.execSQL("DELETE FROM wallet_transfers WHERE user_id = ?", uidArg);
            db.execSQL("DELETE FROM wallets WHERE user_id = ?", uidArg);
            db.execSQL("DELETE FROM categories WHERE user_id = ?", uidArg);

            for (Map<String, Object> row : wallets) {
                ContentValues cv = new ContentValues();
                cv.put("user_id", userId);
                cv.put("name", asString(row.get("name"), ""));
                cv.put("type", asString(row.get("type"), Wallet.TYPE_CASH));
                cv.put("initial_balance", asLong(row.get("initial_balance")));
                long newId = db.insert("wallets", null, cv);
                if (newId > 0) {
                    walletIdMap.put(asInt(row.get("id")), (int) newId);
                }
            }

            for (Map<String, Object> row : categories) {
                ContentValues cv = new ContentValues();
                cv.put("user_id", userId);
                cv.put("name", asString(row.get("name"), ""));
                cv.put("type", asString(row.get("type"), Category.TYPE_EXPENSE));
                cv.put("icon", asString(row.get("icon"), "ic_cat_other"));
                cv.put("color", asString(row.get("color"), "#008572"));
                long newId = db.insert("categories", null, cv);
                if (newId > 0) {
                    categoryIdMap.put(asInt(row.get("id")), (int) newId);
                }
            }

            for (Map<String, Object> row : transactions) {
                Integer newWalletId = walletIdMap.get(asInt(row.get("wallet_id")));
                Integer newCatId = categoryIdMap.get(asInt(row.get("category_id")));
                if (newWalletId == null || newCatId == null) continue;

                ContentValues cv = new ContentValues();
                cv.put("user_id", userId);
                cv.put("wallet_id", newWalletId);
                cv.put("category_id", newCatId);
                cv.put("amount", asLong(row.get("amount")));
                cv.put("type", asString(row.get("type"), Category.TYPE_EXPENSE));
                cv.put("date", asString(row.get("date"), ""));
                cv.put("note", asNullableString(row.get("note")));
                cv.put("image_path", asNullableString(row.get("image_path")));
                db.insert("transactions", null, cv);
            }

            for (Map<String, Object> row : budgets) {
                Integer newCatId = categoryIdMap.get(asInt(row.get("category_id")));
                if (newCatId == null) continue;

                ContentValues cv = new ContentValues();
                cv.put("user_id", userId);
                cv.put("category_id", newCatId);
                cv.put("month", asString(row.get("month"), ""));
                cv.put("limit_amount", asLong(row.get("limit_amount")));
                cv.put("alerted_80", asInt(row.get("alerted_80")));
                cv.put("alerted_100", asInt(row.get("alerted_100")));
                db.insert("budgets", null, cv);
            }

            for (Map<String, Object> row : recurring) {
                Integer newWalletId = walletIdMap.get(asInt(row.get("wallet_id")));
                Integer newCatId = categoryIdMap.get(asInt(row.get("category_id")));
                if (newWalletId == null || newCatId == null) continue;

                ContentValues cv = new ContentValues();
                cv.put("user_id", userId);
                cv.put("wallet_id", newWalletId);
                cv.put("category_id", newCatId);
                cv.put("amount", asLong(row.get("amount")));
                cv.put("type", asString(row.get("type"), Category.TYPE_EXPENSE));
                cv.put("note", asNullableString(row.get("note")));
                cv.put("day_of_month", asInt(row.get("day_of_month")));
                cv.put("last_created", asNullableString(row.get("last_created")));
                db.insert("recurring", null, cv);
            }

            for (Map<String, Object> row : goals) {
                ContentValues cv = new ContentValues();
                cv.put("user_id", userId);
                cv.put("name", asString(row.get("name"), ""));
                cv.put("target_amount", asLong(row.get("target_amount")));
                cv.put("saved_amount", asLong(row.get("saved_amount")));
                cv.put("deadline", asNullableString(row.get("deadline")));
                db.insert("saving_goals", null, cv);
            }

            for (Map<String, Object> row : transfers) {
                Integer newFromId = walletIdMap.get(asInt(row.get("from_wallet_id")));
                Integer newToId = walletIdMap.get(asInt(row.get("to_wallet_id")));
                if (newFromId == null || newToId == null) continue;

                ContentValues cv = new ContentValues();
                cv.put("user_id", userId);
                cv.put("from_wallet_id", newFromId);
                cv.put("to_wallet_id", newToId);
                cv.put("amount", asLong(row.get("amount")));
                cv.put("date", asString(row.get("date"), ""));
                cv.put("note", asNullableString(row.get("note")));
                db.insert("wallet_transfers", null, cv);
            }

            if (walletIdMap.isEmpty() || categoryIdMap.isEmpty()) {
                DatabaseHelper.seedDefaultData(db, userId);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private List<Map<String, Object>> exportWallets(SQLiteDatabase db, int userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id, name, type, initial_balance FROM wallets WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                Map<String, Object> m = new HashMap<>();
                m.put("id", c.getInt(0));
                m.put("name", c.getString(1));
                m.put("type", c.getString(2));
                m.put("initial_balance", c.getLong(3));
                list.add(m);
            }
        }
        return list;
    }

    private List<Map<String, Object>> exportCategories(SQLiteDatabase db, int userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT id, name, type, icon, color FROM categories WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                Map<String, Object> m = new HashMap<>();
                m.put("id", c.getInt(0));
                m.put("name", c.getString(1));
                m.put("type", c.getString(2));
                m.put("icon", c.getString(3));
                m.put("color", c.getString(4));
                list.add(m);
            }
        }
        return list;
    }

    private List<Map<String, Object>> exportTransactions(SQLiteDatabase db, int userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT wallet_id, category_id, amount, type, date, note, image_path FROM transactions WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                Map<String, Object> m = new HashMap<>();
                m.put("wallet_id", c.getInt(0));
                m.put("category_id", c.getInt(1));
                m.put("amount", c.getLong(2));
                m.put("type", c.getString(3));
                m.put("date", c.getString(4));
                m.put("note", c.getString(5));
                m.put("image_path", c.getString(6));
                list.add(m);
            }
        }
        return list;
    }

    private List<Map<String, Object>> exportBudgets(SQLiteDatabase db, int userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT category_id, month, limit_amount, alerted_80, alerted_100 FROM budgets WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                Map<String, Object> m = new HashMap<>();
                m.put("category_id", c.getInt(0));
                m.put("month", c.getString(1));
                m.put("limit_amount", c.getLong(2));
                m.put("alerted_80", c.getInt(3));
                m.put("alerted_100", c.getInt(4));
                list.add(m);
            }
        }
        return list;
    }

    private List<Map<String, Object>> exportRecurring(SQLiteDatabase db, int userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT wallet_id, category_id, amount, type, note, day_of_month, last_created FROM recurring WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                Map<String, Object> m = new HashMap<>();
                m.put("wallet_id", c.getInt(0));
                m.put("category_id", c.getInt(1));
                m.put("amount", c.getLong(2));
                m.put("type", c.getString(3));
                m.put("note", c.getString(4));
                m.put("day_of_month", c.getInt(5));
                m.put("last_created", c.getString(6));
                list.add(m);
            }
        }
        return list;
    }

    private List<Map<String, Object>> exportSavingGoals(SQLiteDatabase db, int userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT name, target_amount, saved_amount, deadline FROM saving_goals WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                Map<String, Object> m = new HashMap<>();
                m.put("name", c.getString(0));
                m.put("target_amount", c.getLong(1));
                m.put("saved_amount", c.getLong(2));
                m.put("deadline", c.getString(3));
                list.add(m);
            }
        }
        return list;
    }

    private List<Map<String, Object>> exportWalletTransfers(SQLiteDatabase db, int userId) {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(
                "SELECT from_wallet_id, to_wallet_id, amount, date, note FROM wallet_transfers WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                Map<String, Object> m = new HashMap<>();
                m.put("from_wallet_id", c.getInt(0));
                m.put("to_wallet_id", c.getInt(1));
                m.put("amount", c.getLong(2));
                m.put("date", c.getString(3));
                m.put("note", c.getString(4));
                list.add(m);
            }
        }
        return list;
    }

    private static BackupInfo parseBackupInfo(DocumentSnapshot doc) {
        BackupInfo info = new BackupInfo();
        info.updatedAt = asLong(doc.get("updated_at"));
        info.wallets = asMapList(doc.get("wallets")).size();
        info.categories = asMapList(doc.get("categories")).size();
        info.transactions = asMapList(doc.get("transactions")).size();
        info.budgets = asMapList(doc.get("budgets")).size();
        info.recurring = asMapList(doc.get("recurring")).size();
        info.savingGoals = asMapList(doc.get("saving_goals")).size();
        return info;
    }

    private static int countForUser(SQLiteDatabase db, String table, int userId) {
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM " + table + " WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private static String docIdOf(String email) {
        String normalized = UserRepository.normalizeEmail(email);
        if (normalized.isEmpty()) return null;
        return UserRepository.hashPassword(normalized);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> asMapList(Object value) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (!(value instanceof List<?>)) return result;
        for (Object item : (List<?>) value) {
            if (item instanceof Map<?, ?>) {
                result.add((Map<String, Object>) item);
            }
        }
        return result;
    }

    private static int asInt(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private static long asLong(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    private static String asString(Object value, String fallback) {
        return value != null ? value.toString() : fallback;
    }

    private static String asNullableString(Object value) {
        return value != null ? value.toString() : null;
    }
}
