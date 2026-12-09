package com.example.pocketly;

public class Budget {

    public int id;
    public int userId;
    public int categoryId;
    public String month;
    public long limitAmount;
    public boolean alerted80;
    public boolean alerted100;

    public String categoryName;
    public String categoryIcon;
    public String categoryColor;
    public long spentAmount;

    public Budget() {
    }

    public long getRemaining() {
        return limitAmount - spentAmount;
    }

    public int getPercent() {
        if (limitAmount <= 0) return 0;
        return (int) Math.min(999, Math.round((spentAmount * 100.0) / limitAmount));
    }

    public boolean isOverLimit() {
        return limitAmount > 0 && spentAmount >= limitAmount;
    }

    public boolean isWarning() {
        return limitAmount > 0 && !isOverLimit() && ((double) spentAmount / limitAmount) >= 0.8;
    }
}
