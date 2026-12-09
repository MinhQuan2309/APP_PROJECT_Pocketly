package com.example.pocketly;

import java.util.Locale;

/**
 * Định dạng số tiền dùng chung cho cả app.
 * Money.format(1500000)      -> "1.500.000 ₫"
 * Money.formatSigned(-50000) -> "-50.000 ₫"
 */
public final class Money {

    private Money() {
    }

    public static String format(long amount) {
        String number = String.format(Locale.US, "%,d", Math.abs(amount)).replace(',', '.');
        return (amount < 0 ? "-" : "") + number + " ₫";
    }

    /** Luôn có dấu + hoặc - phía trước, dùng cho danh sách giao dịch. */
    public static String formatSigned(long amount) {
        return (amount >= 0 ? "+" : "") + format(amount);
    }
}
