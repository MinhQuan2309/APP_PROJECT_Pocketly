package com.example.pocketly;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.IOException;
import java.util.Calendar;

/** Màn hình xuất báo cáo thu chi theo tháng ra PDF và CSV, mở & chia sẻ qua Intent (P6). */
public class ReportActivity extends AppCompatActivity {

    private static final String STATE_YEAR = "state_year";
    private static final String STATE_MONTH = "state_month";

    private TextView tvReportMonth;
    private TextView tvReportTxCount;
    private TextView tvReportIncome;
    private TextView tvReportExpense;
    private TextView tvReportNet;
    private TextView tvReportEmptyHint;
    private View cardExportResult;
    private TextView tvExportFileName;

    private int selectedYear;
    private int selectedMonth; // 1..12

    private ReportExporter.MonthlyReport currentReport;
    private File lastExportedFile;
    private String lastMimeType;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report);

        Calendar now = Calendar.getInstance();
        selectedYear = now.get(Calendar.YEAR);
        selectedMonth = now.get(Calendar.MONTH) + 1;
        if (savedInstanceState != null) {
            selectedYear = savedInstanceState.getInt(STATE_YEAR, selectedYear);
            selectedMonth = savedInstanceState.getInt(STATE_MONTH, selectedMonth);
        }

        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnPrevMonth = findViewById(R.id.btnPrevMonth);
        ImageButton btnNextMonth = findViewById(R.id.btnNextMonth);
        tvReportMonth = findViewById(R.id.tvReportMonth);
        tvReportTxCount = findViewById(R.id.tvReportTxCount);
        tvReportIncome = findViewById(R.id.tvReportIncome);
        tvReportExpense = findViewById(R.id.tvReportExpense);
        tvReportNet = findViewById(R.id.tvReportNet);
        tvReportEmptyHint = findViewById(R.id.tvReportEmptyHint);
        cardExportResult = findViewById(R.id.cardExportResult);
        tvExportFileName = findViewById(R.id.tvExportFileName);

        Button btnExportPdf = findViewById(R.id.btnExportPdf);
        Button btnExportCsv = findViewById(R.id.btnExportCsv);
        Button btnOpenFile = findViewById(R.id.btnOpenFile);
        Button btnShareFile = findViewById(R.id.btnShareFile);

        btnBack.setOnClickListener(v -> finish());
        btnPrevMonth.setOnClickListener(v -> shiftMonth(-1));
        btnNextMonth.setOnClickListener(v -> shiftMonth(1));

        btnExportPdf.setOnClickListener(v -> doExport(true));
        btnExportCsv.setOnClickListener(v -> doExport(false));
        btnOpenFile.setOnClickListener(v -> openLastFile());
        btnShareFile.setOnClickListener(v -> shareLastFile());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadPreview();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_YEAR, selectedYear);
        outState.putInt(STATE_MONTH, selectedMonth);
    }

    private void shiftMonth(int delta) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.YEAR, selectedYear);
        cal.set(Calendar.MONTH, selectedMonth - 1);
        cal.add(Calendar.MONTH, delta);
        selectedYear = cal.get(Calendar.YEAR);
        selectedMonth = cal.get(Calendar.MONTH) + 1;
        cardExportResult.setVisibility(View.GONE);
        lastExportedFile = null;
        loadPreview();
    }

    private void loadPreview() {
        int userId = CategoryRepository.resolveUserId(this);
        currentReport = ReportExporter.loadMonthlyReport(this, userId, selectedYear, selectedMonth);

        tvReportMonth.setText(currentReport.monthDisplay);
        tvReportTxCount.setText(getString(
                R.string.report_tx_count_format, currentReport.transactions.size()));
        tvReportIncome.setText(Money.formatSigned(currentReport.totalIncome));
        tvReportExpense.setText(currentReport.totalExpense > 0
                ? Money.formatSigned(-currentReport.totalExpense)
                : Money.format(0L));

        tvReportNet.setText(Money.formatSigned(currentReport.net));
        int netColor = currentReport.net >= 0 ? R.color.success_300 : R.color.error_300;
        tvReportNet.setTextColor(ContextCompat.getColor(this, netColor));

        tvReportEmptyHint.setVisibility(
                currentReport.transactions.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void doExport(boolean asPdf) {
        if (currentReport == null) {
            loadPreview();
        }
        try {
            File file = asPdf
                    ? ReportExporter.exportPdf(this, currentReport)
                    : ReportExporter.exportCsv(this, currentReport);
            lastExportedFile = file;
            lastMimeType = asPdf ? ReportExporter.MIME_PDF : ReportExporter.MIME_CSV;

            tvExportFileName.setText(file.getName());
            cardExportResult.setVisibility(View.VISIBLE);
            Toast.makeText(this,
                    getString(R.string.report_exported_ok, file.getName()),
                    Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(this,
                    getString(R.string.report_export_error, e.getMessage()),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openLastFile() {
        if (lastExportedFile == null || !lastExportedFile.exists()) return;
        try {
            Intent viewIntent = ReportExporter.buildViewIntent(this, lastExportedFile, lastMimeType);
            startActivity(viewIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.report_no_viewer, Toast.LENGTH_LONG).show();
        }
    }

    private void shareLastFile() {
        if (lastExportedFile == null || !lastExportedFile.exists()) return;
        String subject = getString(R.string.report_share_subject,
                currentReport != null ? currentReport.monthDisplay : "");
        Intent shareIntent = ReportExporter.buildShareIntent(
                this, lastExportedFile, lastMimeType, subject);
        startActivity(Intent.createChooser(shareIntent, getString(R.string.report_share_chooser)));
    }
}
