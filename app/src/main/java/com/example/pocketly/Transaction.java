package com.example.pocketly;

/**
 * Một dòng trong bảng transactions (T1-T5, Thiện phụ trách).
 * Ngoài các cột của bảng còn kèm tên/biểu tượng/màu danh mục và tên ví để hiển thị.
 */
public class Transaction {

    public static final String TYPE_EXPENSE = "expense";
    public static final String TYPE_INCOME = "income";

    // Các cột của bảng transactions
    public int id = -1;
    public int userId;
    public int walletId;
    public int categoryId;
    public long amount;          // Tiền lưu kiểu INTEGER, đơn vị đồng
    public String type = TYPE_EXPENSE;
    public String date;          // Dạng yyyy-MM-dd
    public String note;
    public String imagePath;     // Đường dẫn ảnh hoá đơn, null nếu không có

    // Thông tin lấy kèm bằng JOIN, chỉ để hiển thị
    public String categoryName;
    public String categoryIcon;
    public String categoryColor;
    public String walletName;

    /** Giao dịch này có phải khoản thu không. */
    public boolean isIncome() {
        return TYPE_INCOME.equals(type);
    }

    /** Số tiền có dấu: thu là số dương, chi là số âm. */
    public long signedAmount() {
        return isIncome() ? amount : -amount;
    }
}
