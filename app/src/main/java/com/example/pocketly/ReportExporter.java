package com.example.pocketly;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Truy vấn dữ liệu tháng và xuất báo cáo thu chi ra PDF (Android PdfDocument) và CSV/Excel (UTF-8 BOM),
 * kèm tạo Intent mở file / chia sẻ qua FileProvider (P6, Phúc phụ trách).
 */
public final class ReportExporter {

    public static final String MIME_PDF = "application/pdf";
    public static final String MIME_CSV = "text/csv";

    private static final int PAGE_WIDTH = 595;   // A4 portrait (pt)
    private static final int PAGE_HEIGHT = 842;
    private static final int MARGIN = 36;
    private static final int CONTENT_RIGHT = PAGE_WIDTH - MARGIN;

    private ReportExporter() {
    }

    public static class CategoryRow {
        public final String name;
        public final long total;
        public final float percentage;

        public CategoryRow(String name, long total, float percentage) {
            this.name = name;
            this.total = total;
            this.percentage = percentage;
        }
    }

    public static class TxRow {
        public final String date;
        public final String type;
        public final String categoryName;
        public final String walletName;
        public final long amount;
        public final String note;

        public TxRow(String date, String type, String categoryName, String walletName,
                     long amount, String note) {
            this.date = date;
            this.type = type;
            this.categoryName = categoryName;
            this.walletName = walletName;
            this.amount = amount;
            this.note = note;
        }

        public boolean isIncome() {
            return "income".equals(type);
        }
    }

    public static class MonthlyReport {
        public final int year;
        public final int month;
        public final String yearMonth;
        public final String monthDisplay;
        public final String username;
        public final long totalIncome;
        public final long totalExpense;
        public final long net;
        public final List<CategoryRow> expenseByCategory;
        public final List<TxRow> transactions;

        public MonthlyReport(int year, int month, String username,
                             long totalIncome, long totalExpense,
                             List<CategoryRow> expenseByCategory, List<TxRow> transactions) {
            this.year = year;
            this.month = month;
            this.yearMonth = String.format(Locale.US, "%04d-%02d", year, month);
            this.monthDisplay = String.format(Locale.US, "Tháng %02d/%d", month, year);
            this.username = username;
            this.totalIncome = totalIncome;
            this.totalExpense = totalExpense;
            this.net = totalIncome - totalExpense;
            this.expenseByCategory = expenseByCategory;
            this.transactions = transactions;
        }
    }

    /** Nạp đầy đủ dữ liệu thu/chi, cơ cấu danh mục và danh sách giao dịch của một tháng. */
    public static MonthlyReport loadMonthlyReport(Context context, int userId, int year, int month1To12) {
        String ym = String.format(Locale.US, "%04d-%02d", year, month1To12);
        SQLiteDatabase db = DatabaseHelper.open(context);

        long totalIncome = 0L;
        long totalExpense = 0L;
        List<TxRow> transactions = new ArrayList<>();

        String txSql = "SELECT t.date, t.type, COALESCE(c.name, 'Khác'), COALESCE(w.name, 'Ví'), "
                + "t.amount, COALESCE(t.note, '') "
                + "FROM transactions t "
                + "LEFT JOIN categories c ON c.id = t.category_id AND c.user_id = t.user_id "
                + "LEFT JOIN wallets w ON w.id = t.wallet_id AND w.user_id = t.user_id "
                + "WHERE t.user_id = ? AND substr(t.date, 1, 7) = ? "
                + "ORDER BY t.date ASC, t.id ASC";
        try (Cursor c = db.rawQuery(txSql, new String[]{String.valueOf(userId), ym})) {
            while (c.moveToNext()) {
                String type = c.getString(1);
                long amount = c.getLong(4);
                if ("income".equals(type)) {
                    totalIncome += amount;
                } else {
                    totalExpense += amount;
                }
                transactions.add(new TxRow(
                        c.getString(0),
                        type,
                        c.getString(2),
                        c.getString(3),
                        amount,
                        c.getString(5)
                ));
            }
        }

        List<CategoryRow> categories = new ArrayList<>();
        String catSql = "SELECT COALESCE(c.name, 'Khác'), SUM(t.amount) AS total "
                + "FROM transactions t "
                + "LEFT JOIN categories c ON c.id = t.category_id AND c.user_id = t.user_id "
                + "WHERE t.user_id = ? AND t.type = 'expense' AND substr(t.date, 1, 7) = ? "
                + "GROUP BY t.category_id, c.name "
                + "HAVING total > 0 "
                + "ORDER BY total DESC";
        try (Cursor c = db.rawQuery(catSql, new String[]{String.valueOf(userId), ym})) {
            while (c.moveToNext()) {
                long catTotal = c.getLong(1);
                float pct = totalExpense > 0 ? (catTotal * 100f / totalExpense) : 0f;
                categories.add(new CategoryRow(c.getString(0), catTotal, pct));
            }
        }

        String username = Session.getUsername(context);
        if (username == null || username.trim().isEmpty()) {
            username = "Người dùng Pocketly";
        }
        return new MonthlyReport(year, month1To12, username.trim(),
                totalIncome, totalExpense, categories, transactions);
    }

    /** Xuất báo cáo tháng ra file PDF (hỗ trợ nhiều trang, hiển thị đầy đủ tiếng Việt). */
    public static File exportPdf(Context context, MonthlyReport report) throws IOException {
        File dir = ensureReportsDir(context);
        String fileName = String.format(Locale.US, "Pocketly_BaoCao_%04d_%02d.pdf",
                report.year, report.month);
        File outFile = new File(dir, fileName);

        PdfDocument document = new PdfDocument();

        Paint bannerPaint = new Paint();
        bannerPaint.setColor(Color.parseColor("#008572"));

        Paint boxBgPaint = new Paint();
        boxBgPaint.setColor(Color.parseColor("#F5FAF9"));

        Paint headerBgPaint = new Paint();
        headerBgPaint.setColor(Color.parseColor("#EBF5F4"));

        Paint linePaint = new Paint();
        linePaint.setColor(Color.parseColor("#EDF0F7"));
        linePaint.setStrokeWidth(1f);

        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(Color.WHITE);
        titlePaint.setTextSize(16f);
        titlePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        Paint subWhitePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        subWhitePaint.setColor(Color.parseColor("#EBF5F4"));
        subWhitePaint.setTextSize(10f);

        Paint sectionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sectionPaint.setColor(Color.parseColor("#1C202B"));
        sectionPaint.setTextSize(12.5f);
        sectionPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        Paint boldPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        boldPaint.setColor(Color.parseColor("#1C202B"));
        boldPaint.setTextSize(10f);
        boldPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(Color.parseColor("#1C202B"));
        bodyPaint.setTextSize(9.5f);

        Paint mutedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mutedPaint.setColor(Color.parseColor("#596279"));
        mutedPaint.setTextSize(9f);

        Paint incomePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        incomePaint.setColor(Color.parseColor("#30AF32"));
        incomePaint.setTextSize(9.5f);
        incomePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        incomePaint.setTextAlign(Paint.Align.RIGHT);

        Paint expensePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        expensePaint.setColor(Color.parseColor("#CC4F4F"));
        expensePaint.setTextSize(9.5f);
        expensePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        expensePaint.setTextAlign(Paint.Align.RIGHT);

        Paint rightBoldPaint = new Paint(boldPaint);
        rightBoldPaint.setTextAlign(Paint.Align.RIGHT);

        Paint rightBodyPaint = new Paint(bodyPaint);
        rightBodyPaint.setTextAlign(Paint.Align.RIGHT);

        int pageNumber = 1;
        PdfDocument.Page page = startPage(document, pageNumber);
        Canvas canvas = page.getCanvas();

        // Header banner
        canvas.drawRect(0, 0, PAGE_WIDTH, 76, bannerPaint);
        canvas.drawText("POCKETLY - BÁO CÁO THU CHI " + report.monthDisplay.toUpperCase(Locale.ROOT),
                MARGIN, 34, titlePaint);
        String exportTime = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date());
        canvas.drawText("Tài khoản: " + report.username + "   ·   Ngày xuất: " + exportTime,
                MARGIN, 56, subWhitePaint);

        int y = 98;

        // Tóm tắt tháng
        canvas.drawRect(MARGIN, y, CONTENT_RIGHT, y + 66, boxBgPaint);
        int colW = (CONTENT_RIGHT - MARGIN) / 3;
        canvas.drawText("TỔNG THU NHẬP", MARGIN + 12, y + 22, mutedPaint);
        Paint sumInc = new Paint(incomePaint);
        sumInc.setTextAlign(Paint.Align.LEFT);
        sumInc.setTextSize(12f);
        canvas.drawText(Money.formatSigned(report.totalIncome), MARGIN + 12, y + 44, sumInc);

        canvas.drawText("TỔNG CHI TIÊU", MARGIN + colW + 12, y + 22, mutedPaint);
        Paint sumExp = new Paint(expensePaint);
        sumExp.setTextAlign(Paint.Align.LEFT);
        sumExp.setTextSize(12f);
        String expStr = report.totalExpense > 0
                ? Money.formatSigned(-report.totalExpense) : Money.format(0L);
        canvas.drawText(expStr, MARGIN + colW + 12, y + 44, sumExp);

        canvas.drawText("CHÊNH LỆCH", MARGIN + colW * 2 + 12, y + 22, mutedPaint);
        Paint sumNet = new Paint(report.net >= 0 ? sumInc : sumExp);
        canvas.drawText(Money.formatSigned(report.net), MARGIN + colW * 2 + 12, y + 44, sumNet);

        y += 90;

        // Mục 1: Chi tiêu theo danh mục
        canvas.drawText("1. Tổng hợp chi tiêu theo danh mục", MARGIN, y, sectionPaint);
        y += 14;
        if (report.expenseByCategory.isEmpty()) {
            y += 16;
            canvas.drawText("Không có khoản chi nào trong tháng này.", MARGIN, y, mutedPaint);
            y += 22;
        } else {
            canvas.drawRect(MARGIN, y, CONTENT_RIGHT, y + 22, headerBgPaint);
            canvas.drawText("Danh mục", MARGIN + 8, y + 15, boldPaint);
            canvas.drawText("Tỷ lệ", CONTENT_RIGHT - 135, y + 15, rightBoldPaint);
            canvas.drawText("Số tiền", CONTENT_RIGHT - 8, y + 15, rightBoldPaint);
            y += 22;

            for (CategoryRow row : report.expenseByCategory) {
                if (y > PAGE_HEIGHT - 64) {
                    drawPageFooter(canvas, pageNumber, mutedPaint);
                    document.finishPage(page);
                    pageNumber++;
                    page = startPage(document, pageNumber);
                    canvas = page.getCanvas();
                    y = MARGIN + 16;
                }
                y += 20;
                canvas.drawText(truncate(row.name, 34), MARGIN + 8, y - 5, bodyPaint);
                canvas.drawText(String.format(Locale.US, "%.1f%%", row.percentage),
                        CONTENT_RIGHT - 135, y - 5, rightBodyPaint);
                canvas.drawText(Money.format(row.total), CONTENT_RIGHT - 8, y - 5, rightBodyPaint);
                canvas.drawLine(MARGIN, y, CONTENT_RIGHT, y, linePaint);
            }
            y += 24;
        }

        // Mục 2: Danh sách giao dịch trong tháng
        if (y > PAGE_HEIGHT - 110) {
            drawPageFooter(canvas, pageNumber, mutedPaint);
            document.finishPage(page);
            pageNumber++;
            page = startPage(document, pageNumber);
            canvas = page.getCanvas();
            y = MARGIN + 16;
        }

        canvas.drawText("2. Chi tiết giao dịch (" + report.transactions.size() + " giao dịch)",
                MARGIN, y, sectionPaint);
        y += 14;

        if (report.transactions.isEmpty()) {
            y += 16;
            canvas.drawText("Không có giao dịch nào trong tháng này.", MARGIN, y, mutedPaint);
        } else {
            y = drawTxTableHeader(canvas, y, headerBgPaint, boldPaint, rightBoldPaint);
            for (TxRow tx : report.transactions) {
                if (y > PAGE_HEIGHT - 56) {
                    drawPageFooter(canvas, pageNumber, mutedPaint);
                    document.finishPage(page);
                    pageNumber++;
                    page = startPage(document, pageNumber);
                    canvas = page.getCanvas();
                    y = drawTxTableHeader(canvas, MARGIN, headerBgPaint, boldPaint, rightBoldPaint);
                }
                y += 20;
                canvas.drawText(formatDateDdMm(tx.date), MARGIN + 6, y - 5, bodyPaint);
                canvas.drawText(truncate(tx.categoryName, 16), MARGIN + 72, y - 5, bodyPaint);
                canvas.drawText(truncate(tx.walletName, 13), MARGIN + 180, y - 5, mutedPaint);
                canvas.drawText(truncate(tx.note, 22), MARGIN + 266, y - 5, mutedPaint);

                long signed = tx.isIncome() ? tx.amount : -tx.amount;
                canvas.drawText(Money.formatSigned(signed), CONTENT_RIGHT - 6, y - 5,
                        tx.isIncome() ? incomePaint : expensePaint);
                canvas.drawLine(MARGIN, y, CONTENT_RIGHT, y, linePaint);
            }
        }

        drawPageFooter(canvas, pageNumber, mutedPaint);
        document.finishPage(page);

        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            document.writeTo(fos);
        } finally {
            document.close();
        }
        return outFile;
    }

    /** Xuất báo cáo tháng ra file CSV (UTF-8 kèm BOM để mở tiếng Việt chuẩn trên Excel). */
    public static File exportCsv(Context context, MonthlyReport report) throws IOException {
        File dir = ensureReportsDir(context);
        String fileName = String.format(Locale.US, "Pocketly_BaoCao_%04d_%02d.csv",
                report.year, report.month);
        File outFile = new File(dir, fileName);

        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(outFile), StandardCharsets.UTF_8))) {
            // UTF-8 BOM giúp Excel nhận đúng tiếng Việt có dấu
            writer.write('\uFEFF');

            writer.write("BÁO CÁO THU CHI POCKETLY," + csvCell(report.monthDisplay) + "\r\n");
            writer.write("Tài khoản," + csvCell(report.username) + "\r\n");
            writer.write("Tổng thu nhập (VND)," + report.totalIncome + "\r\n");
            writer.write("Tổng chi tiêu (VND)," + report.totalExpense + "\r\n");
            writer.write("Chênh lệch (VND)," + report.net + "\r\n");
            writer.write("\r\n");

            writer.write("CHI TIÊU THEO DANH MỤC\r\n");
            writer.write("Danh mục,Số tiền (VND),Tỷ lệ (%)\r\n");
            for (CategoryRow row : report.expenseByCategory) {
                writer.write(csvCell(row.name) + "," + row.total + ","
                        + String.format(Locale.US, "%.1f", row.percentage) + "\r\n");
            }
            writer.write("\r\n");

            writer.write("CHI TIẾT GIAO DỊCH\r\n");
            writer.write("Ngày,Loại,Danh mục,Ví,Số tiền (VND),Ghi chú\r\n");
            for (TxRow tx : report.transactions) {
                String typeLabel = tx.isIncome() ? "Thu nhập" : "Chi tiêu";
                long signed = tx.isIncome() ? tx.amount : -tx.amount;
                writer.write(csvCell(tx.date) + ","
                        + csvCell(typeLabel) + ","
                        + csvCell(tx.categoryName) + ","
                        + csvCell(tx.walletName) + ","
                        + signed + ","
                        + csvCell(tx.note) + "\r\n");
            }
        }
        return outFile;
    }

    public static Uri uriForFile(Context context, File file) {
        return FileProvider.getUriForFile(
                context, context.getPackageName() + ".fileprovider", file);
    }

    public static Intent buildViewIntent(Context context, File file, String mimeType) {
        Uri uri = uriForFile(context, file);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, mimeType);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return intent;
    }

    public static Intent buildShareIntent(Context context, File file, String mimeType, String subject) {
        Uri uri = uriForFile(context, file);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(mimeType);
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.putExtra(Intent.EXTRA_SUBJECT, subject);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return intent;
    }

    private static File ensureReportsDir(Context context) throws IOException {
        File dir = new File(context.getFilesDir(), "reports");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Không tạo được thư mục reports");
        }
        return dir;
    }

    private static PdfDocument.Page startPage(PdfDocument document, int pageNumber) {
        PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(
                PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create();
        return document.startPage(info);
    }

    private static int drawTxTableHeader(Canvas canvas, int y, Paint bgPaint,
                                         Paint boldPaint, Paint rightBoldPaint) {
        canvas.drawRect(MARGIN, y, CONTENT_RIGHT, y + 22, bgPaint);
        canvas.drawText("Ngày", MARGIN + 6, y + 15, boldPaint);
        canvas.drawText("Danh mục", MARGIN + 72, y + 15, boldPaint);
        canvas.drawText("Ví", MARGIN + 180, y + 15, boldPaint);
        canvas.drawText("Ghi chú", MARGIN + 266, y + 15, boldPaint);
        canvas.drawText("Số tiền", CONTENT_RIGHT - 6, y + 15, rightBoldPaint);
        return y + 22;
    }

    private static void drawPageFooter(Canvas canvas, int pageNumber, Paint mutedPaint) {
        Paint footerPaint = new Paint(mutedPaint);
        footerPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("Pocketly · Trang " + pageNumber, PAGE_WIDTH / 2f, PAGE_HEIGHT - 20, footerPaint);
    }

    private static String formatDateDdMm(String isoDate) {
        if (isoDate == null || isoDate.length() < 10) return "";
        return isoDate.substring(8, 10) + "/" + isoDate.substring(5, 7) + "/" + isoDate.substring(0, 4);
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) return "";
        String t = s.trim();
        if (t.length() <= maxLen) return t;
        return t.substring(0, Math.max(1, maxLen - 1)) + "…";
    }

    private static String csvCell(String raw) {
        if (raw == null) return "";
        String escaped = raw.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"")
                || escaped.contains("\n") || escaped.contains("\r")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
