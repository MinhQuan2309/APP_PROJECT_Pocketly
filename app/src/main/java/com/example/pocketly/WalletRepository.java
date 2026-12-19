package com.example.pocketly;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * Truy vấn bảng wallets, wallet_transfers và tính số dư động (H3).
 * Số dư ví = initial_balance + tổng thu - tổng chi + nhận chuyển khoản - chuyển đi.
 */
public class WalletRepository {

    private static final String BALANCE_EXPR =
            "w.initial_balance "
                    + "+ COALESCE((SELECT SUM(CASE WHEN t.type = 'income' THEN t.amount "
                    + "WHEN t.type = 'expense' THEN -t.amount ELSE 0 END) "
                    + "FROM transactions t WHERE t.wallet_id = w.id AND t.user_id = w.user_id), 0) "
                    + "+ COALESCE((SELECT SUM(wt.amount) FROM wallet_transfers wt "
                    + "WHERE wt.to_wallet_id = w.id AND wt.user_id = w.user_id), 0) "
                    + "- COALESCE((SELECT SUM(wt.amount) FROM wallet_transfers wt "
                    + "WHERE wt.from_wallet_id = w.id AND wt.user_id = w.user_id), 0)";

    private final Context context;

    public WalletRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    public static int resolveUserId(Context context) {
        return CategoryRepository.resolveUserId(context);
    }

    public static int getTypeIconResId(String type) {
        if (Wallet.TYPE_BANK.equals(type)) return R.drawable.ic_wallet_bank;
        if (Wallet.TYPE_EWALLET.equals(type)) return R.drawable.ic_wallet_ewallet;
        return R.drawable.ic_wallet_cash;
    }

    public static int getTypeColorResId(String type) {
        if (Wallet.TYPE_BANK.equals(type)) return R.color.chart_violet;
        if (Wallet.TYPE_EWALLET.equals(type)) return R.color.chart_orange;
        return R.color.primary_300;
    }

    public static int getTypeLabelResId(String type) {
        if (Wallet.TYPE_BANK.equals(type)) return R.string.wallet_type_bank;
        if (Wallet.TYPE_EWALLET.equals(type)) return R.string.wallet_type_ewallet;
        return R.string.wallet_type_cash;
    }

    /** Tính số dư hiện tại của một ví cho cả nhóm gọi. */
    public long getBalance(int walletId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = "SELECT " + BALANCE_EXPR + " FROM wallets w WHERE w.id = ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(walletId)})) {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        }
    }

    public long getBalance(int walletId, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = "SELECT " + BALANCE_EXPR + " FROM wallets w WHERE w.id = ? AND w.user_id = ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(walletId), String.valueOf(userId)})) {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        }
    }

    /** Tính tổng số dư tất cả ví của người dùng (chuyển tiền nội bộ triệt tiêu nhau). */
    public long getTotalBalance(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = "SELECT COALESCE((SELECT SUM(initial_balance) FROM wallets WHERE user_id = ?), 0) "
                + "+ COALESCE((SELECT SUM(CASE WHEN t.type = 'income' THEN t.amount WHEN t.type = 'expense' THEN -t.amount ELSE 0 END) "
                + "FROM transactions t INNER JOIN wallets w ON w.id = t.wallet_id AND w.user_id = t.user_id "
                + "WHERE t.user_id = ?), 0)";
        String uid = String.valueOf(userId);
        try (Cursor c = db.rawQuery(sql, new String[]{uid, uid})) {
            return c.moveToFirst() ? c.getLong(0) : 0L;
        }
    }

    public static long getBalance(Context context, int walletId) {
        return new WalletRepository(context).getBalance(walletId);
    }

    public static long getTotalBalance(Context context, int userId) {
        return new WalletRepository(context).getTotalBalance(userId);
    }

    public List<Wallet> getAll(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<Wallet> list = new ArrayList<>();
        String sql = "SELECT w.id, w.user_id, w.name, w.type, w.initial_balance, " + BALANCE_EXPR + " "
                + "FROM wallets w WHERE w.user_id = ? ORDER BY w.id ASC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                list.add(readRow(c));
            }
        }
        return list;
    }

    public Wallet getById(int id, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String sql = "SELECT w.id, w.user_id, w.name, w.type, w.initial_balance, " + BALANCE_EXPR + " "
                + "FROM wallets w WHERE w.id = ? AND w.user_id = ?";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(id), String.valueOf(userId)})) {
            if (c.moveToFirst()) {
                return readRow(c);
            }
        }
        return null;
    }

    public int getCount(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        try (Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM wallets WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public boolean existsByName(int userId, String name, int excludeId) {
        String target = name.trim();
        for (Wallet item : getAll(userId)) {
            if (item.id != excludeId && item.name.trim().equalsIgnoreCase(target)) {
                return true;
            }
        }
        return false;
    }

    public void insert(Wallet wallet) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "INSERT INTO wallets (user_id, name, type, initial_balance) VALUES (?, ?, ?, ?)",
                new Object[]{wallet.userId, wallet.name.trim(), wallet.type, wallet.initialBalance}
        );
    }

    public void update(Wallet wallet) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "UPDATE wallets SET name = ?, type = ?, initial_balance = ? WHERE id = ? AND user_id = ?",
                new Object[]{wallet.name.trim(), wallet.type, wallet.initialBalance, wallet.id, wallet.userId}
        );
    }

    public boolean isUsed(int walletId, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String wid = String.valueOf(walletId);
        String uid = String.valueOf(userId);
        String[] args = {wid, uid};
        try (Cursor c = db.rawQuery(
                "SELECT 1 FROM transactions WHERE wallet_id = ? AND user_id = ? LIMIT 1", args)) {
            if (c.moveToFirst()) return true;
        }
        try (Cursor c = db.rawQuery(
                "SELECT 1 FROM recurring WHERE wallet_id = ? AND user_id = ? LIMIT 1", args)) {
            if (c.moveToFirst()) return true;
        }
        try (Cursor c = db.rawQuery(
                "SELECT 1 FROM wallet_transfers WHERE (from_wallet_id = ? OR to_wallet_id = ?) AND user_id = ? LIMIT 1",
                new String[]{wid, wid, uid})) {
            return c.moveToFirst();
        }
    }

    public boolean delete(int walletId, int userId) {
        if (isUsed(walletId, userId) || getCount(userId) <= 1) {
            return false;
        }
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "DELETE FROM wallets WHERE id = ? AND user_id = ?",
                new Object[]{walletId, userId}
        );
        return true;
    }

    // ---------- Chuyển tiền giữa các ví ----------

    public void insertTransfer(int userId, int fromWalletId, int toWalletId,
                               long amount, String date, String note) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        String cleanNote = (note == null || note.trim().isEmpty()) ? null : note.trim();
        db.execSQL(
                "INSERT INTO wallet_transfers (user_id, from_wallet_id, to_wallet_id, amount, date, note) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                new Object[]{userId, fromWalletId, toWalletId, amount, date, cleanNote}
        );
    }

    public List<WalletTransfer> getTransfers(int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        List<WalletTransfer> list = new ArrayList<>();
        String sql = "SELECT wt.id, wt.user_id, wt.from_wallet_id, wt.to_wallet_id, "
                + "fw.name, tw.name, wt.amount, wt.date, wt.note "
                + "FROM wallet_transfers wt "
                + "INNER JOIN wallets fw ON fw.id = wt.from_wallet_id AND fw.user_id = wt.user_id "
                + "INNER JOIN wallets tw ON tw.id = wt.to_wallet_id AND tw.user_id = wt.user_id "
                + "WHERE wt.user_id = ? "
                + "ORDER BY wt.date DESC, wt.id DESC";
        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) {
                WalletTransfer item = new WalletTransfer();
                item.id = c.getInt(0);
                item.userId = c.getInt(1);
                item.fromWalletId = c.getInt(2);
                item.toWalletId = c.getInt(3);
                item.fromWalletName = c.getString(4);
                item.toWalletName = c.getString(5);
                item.amount = c.getLong(6);
                item.date = c.getString(7);
                item.note = c.getString(8);
                list.add(item);
            }
        }
        return list;
    }

    public void deleteTransfer(int transferId, int userId) {
        SQLiteDatabase db = DatabaseHelper.open(context);
        db.execSQL(
                "DELETE FROM wallet_transfers WHERE id = ? AND user_id = ?",
                new Object[]{transferId, userId}
        );
    }

    private Wallet readRow(Cursor c) {
        return new Wallet(
                c.getInt(0),
                c.getInt(1),
                c.getString(2),
                c.getString(3),
                c.getLong(4),
                c.getLong(5)
        );
    }
}
