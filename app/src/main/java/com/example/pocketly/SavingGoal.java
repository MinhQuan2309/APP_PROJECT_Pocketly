package com.example.pocketly;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/** Model mục tiêu tiết kiệm (bảng saving_goals - P5, Phúc phụ trách). */
public class SavingGoal {

    public int id;
    public int userId;
    public String name;
    public long targetAmount;
    public long savedAmount;
    public String deadline; // yyyy-MM-dd

    public SavingGoal(int id, int userId, String name, long targetAmount, long savedAmount, String deadline) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.targetAmount = targetAmount;
        this.savedAmount = savedAmount;
        this.deadline = deadline;
    }

    public boolean isCompleted() {
        return targetAmount > 0 && savedAmount >= targetAmount;
    }

    public long getRemainingAmount() {
        return Math.max(0L, targetAmount - savedAmount);
    }

    public int getProgressPercent() {
        if (targetAmount <= 0) return 0;
        long pct = Math.round(savedAmount * 100.0 / targetAmount);
        return (int) Math.max(0L, Math.min(100L, pct));
    }

    public boolean isOverdue() {
        if (isCompleted() || deadline == null || deadline.trim().isEmpty()) return false;
        try {
            return LocalDate.parse(deadline.trim()).isBefore(LocalDate.now());
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    /** Số tháng còn lại đến hạn chót (làm tròn lên, tối thiểu 1 nếu chưa quá hạn; 0 nếu quá hạn). */
    public int getMonthsRemaining() {
        if (deadline == null || deadline.trim().isEmpty()) return 1;
        try {
            long days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(deadline.trim()));
            if (days < 0) return 0;
            return (int) Math.max(1L, (days + 29L) / 30L);
        } catch (DateTimeParseException e) {
            return 1;
        }
    }

    /** Số tiền cần để dành mỗi tháng để đạt mục tiêu đúng hạn. */
    public long getMonthlyNeeded() {
        if (isCompleted()) return 0L;
        long remaining = getRemainingAmount();
        int months = Math.max(1, getMonthsRemaining());
        return (remaining + months - 1) / months;
    }

    public String getDeadlineDisplay() {
        if (deadline == null || deadline.length() < 10) return "";
        String[] parts = deadline.substring(0, 10).split("-");
        if (parts.length == 3) {
            return parts[2] + "/" + parts[1] + "/" + parts[0];
        }
        return deadline;
    }
}
