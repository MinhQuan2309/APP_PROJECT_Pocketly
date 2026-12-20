package com.example.pocketly;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Quy đổi ngoại tệ nhanh 2 chiều, có tỷ giá trực tuyến + offline và chuyển sang Thêm giao dịch. */
public class CurrencyConverterActivity extends AppCompatActivity {

    private CurrencyRateStore rateStore;
    private String fromCode = "USD";
    private String toCode = "VND";

    private TextView tvFromCode;
    private TextView tvToCode;
    private TextInputEditText edtAmount;
    private TextView tvUnitRate;
    private TextView tvResult;
    private TextView tvRateStatus;
    private LinearLayout layoutRateTable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_currency_converter);

        rateStore = new CurrencyRateStore(this);
        tvFromCode = findViewById(R.id.tvFromCode);
        tvToCode = findViewById(R.id.tvToCode);
        edtAmount = findViewById(R.id.edtCurrencyAmount);
        tvUnitRate = findViewById(R.id.tvUnitRate);
        tvResult = findViewById(R.id.tvConvertedResult);
        tvRateStatus = findViewById(R.id.tvRateStatus);
        layoutRateTable = findViewById(R.id.layoutRateTable);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnRefreshRates).setOnClickListener(v -> refreshRatesOnline(true));
        findViewById(R.id.btnSwapCurrency).setOnClickListener(v -> {
            String tmp = fromCode;
            fromCode = toCode;
            toCode = tmp;
            renderAll();
        });

        tvFromCode.setOnClickListener(v -> pickCurrency(true));
        tvToCode.setOnClickListener(v -> pickCurrency(false));
        findViewById(R.id.btnUseForTransaction).setOnClickListener(v -> openTransactionWithVnd());

        edtAmount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateConversion();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        renderAll();
        refreshRatesOnline(false);
    }

    private void renderAll() {
        tvFromCode.setText(fromCode + " ▾");
        tvToCode.setText(toCode + " ▾");
        updateConversion();
        updateStatusLabel();
        renderRateTable();
    }

    private void updateConversion() {
        double unit = rateStore.convert(1.0, fromCode, toCode);
        tvUnitRate.setText("1 " + fromCode + " ≈ " + formatAmount(unit, toCode));

        double input = parseInputAmount();
        double converted = rateStore.convert(input, fromCode, toCode);
        tvResult.setText(formatAmount(converted, toCode));
    }

    private void updateStatusLabel() {
        String updated = rateStore.getUpdatedLabel();
        if (updated == null || updated.isEmpty()) {
            tvRateStatus.setText(R.string.currency_rate_offline);
        } else {
            tvRateStatus.setText(getString(R.string.currency_rate_updated_format, updated));
        }
    }

    private void refreshRatesOnline(boolean showToast) {
        if (showToast) {
            Toast.makeText(this, R.string.currency_refreshing, Toast.LENGTH_SHORT).show();
        }
        rateStore.fetchLatestAsync((success, updatedLabel) -> {
            if (isFinishing() || isDestroyed()) return;
            renderAll();
            if (showToast) {
                Toast.makeText(this,
                        success ? R.string.currency_refresh_ok : R.string.currency_refresh_fail,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void pickCurrency(boolean isFrom) {
        String[] labels = new String[CurrencyRateStore.CURRENCIES.length];
        for (int i = 0; i < CurrencyRateStore.CURRENCIES.length; i++) {
            CurrencyRateStore.CurrencyInfo c = CurrencyRateStore.CURRENCIES[i];
            labels[i] = c.code + " · " + c.name;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(isFrom ? R.string.currency_from_label : R.string.currency_to_label)
                .setItems(labels, (dialog, which) -> {
                    String chosen = CurrencyRateStore.CURRENCIES[which].code;
                    if (isFrom) {
                        if (chosen.equals(toCode)) toCode = fromCode;
                        fromCode = chosen;
                    } else {
                        if (chosen.equals(fromCode)) fromCode = toCode;
                        toCode = chosen;
                    }
                    renderAll();
                })
                .show();
    }

    private void renderRateTable() {
        layoutRateTable.removeAllViews();
        int grey900 = ContextCompat.getColor(this, R.color.grey_900);
        int grey500 = ContextCompat.getColor(this, R.color.grey_500);
        int primary300 = ContextCompat.getColor(this, R.color.primary_300);
        float density = getResources().getDisplayMetrics().density;

        boolean first = true;
        for (CurrencyRateStore.CurrencyInfo info : CurrencyRateStore.CURRENCIES) {
            if ("VND".equals(info.code)) continue;
            if (!first) {
                View divider = new View(this);
                divider.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, Math.round(density)));
                divider.setBackgroundResource(R.drawable.divider);
                layoutRateTable.addView(divider);
            }
            first = false;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int padV = Math.round(10 * density);
            row.setPadding(0, padV, 0, padV);

            TypedValue outVal = new TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outVal, true);
            row.setBackgroundResource(outVal.resourceId);

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvCode = new TextView(this);
            tvCode.setText(info.code);
            tvCode.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            tvCode.setTextColor(info.code.equals(fromCode) ? primary300 : grey900);
            tvCode.setTypeface(null, android.graphics.Typeface.BOLD);
            left.addView(tvCode);

            TextView tvName = new TextView(this);
            tvName.setText(info.name);
            tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            tvName.setTextColor(grey500);
            left.addView(tvName);
            row.addView(left);

            TextView tvRate = new TextView(this);
            tvRate.setText(formatAmount(rateStore.getVndPerUnit(info.code), "VND"));
            tvRate.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            tvRate.setTextColor(grey900);
            tvRate.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(tvRate);

            row.setOnClickListener(v -> {
                fromCode = info.code;
                toCode = "VND";
                renderAll();
            });
            layoutRateTable.addView(row);
        }
    }

    private void openTransactionWithVnd() {
        double input = parseInputAmount();
        if (input <= 0) {
            Toast.makeText(this, R.string.currency_error_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        long vndAmount = Math.round(rateStore.convert(input, fromCode, "VND"));
        if (vndAmount <= 0) {
            Toast.makeText(this, R.string.currency_error_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        String note = "VND".equals(fromCode)
                ? getString(R.string.currency_note_format, formatPlainNumber(rateStore.convert(input, fromCode, toCode)), toCode)
                : getString(R.string.currency_note_format, formatPlainNumber(input), fromCode);

        Intent intent = new Intent(this, TransactionEditActivity.class);
        intent.putExtra(TransactionEditActivity.EXTRA_TRANSACTION_ID, -1);
        intent.putExtra(TransactionEditActivity.EXTRA_PREFILL_AMOUNT, vndAmount);
        intent.putExtra(TransactionEditActivity.EXTRA_PREFILL_NOTE, note);
        startActivity(intent);
    }

    private double parseInputAmount() {
        String raw = edtAmount.getText() != null ? edtAmount.getText().toString().trim() : "";
        if (raw.isEmpty()) return 0.0;
        try {
            return Double.parseDouble(raw.replace(",", "."));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private static String formatAmount(double value, String code) {
        if ("VND".equals(code)) {
            return Money.format(Math.round(value));
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        String pattern = value >= 100 ? "#,##0.##" : "#,##0.####";
        DecimalFormat df = new DecimalFormat(pattern, symbols);
        return df.format(value) + " " + code;
    }

    private static String formatPlainNumber(double value) {
        if (value == Math.floor(value)) {
            return String.format(Locale.US, "%.0f", value);
        }
        return String.format(Locale.US, "%.2f", value);
    }
}
