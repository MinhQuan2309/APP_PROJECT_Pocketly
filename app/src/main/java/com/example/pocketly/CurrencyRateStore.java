package com.example.pocketly;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Lưu tỷ giá ngoại tệ theo VND (tự lấy trực tuyến từ open.er-api.com và lưu cache offline dự phòng).
 */
public final class CurrencyRateStore {

    public static class CurrencyInfo {
        public final String code;
        public final String name;
        public final String symbol;
        public final double defaultVndPerUnit;

        CurrencyInfo(String code, String name, String symbol, double defaultVndPerUnit) {
            this.code = code;
            this.name = name;
            this.symbol = symbol;
            this.defaultVndPerUnit = defaultVndPerUnit;
        }
    }

    public interface FetchCallback {
        void onResult(boolean success, String updatedLabel);
    }

    public static final CurrencyInfo[] CURRENCIES = {
            new CurrencyInfo("VND", "Việt Nam Đồng", "₫", 1.0),
            new CurrencyInfo("USD", "Đô la Mỹ", "$", 25450.0),
            new CurrencyInfo("EUR", "Euro", "€", 27350.0),
            new CurrencyInfo("JPY", "Yên Nhật", "¥", 168.0),
            new CurrencyInfo("KRW", "Won Hàn Quốc", "₩", 18.2),
            new CurrencyInfo("THB", "Baht Thái", "฿", 745.0),
            new CurrencyInfo("GBP", "Bảng Anh", "£", 32200.0),
            new CurrencyInfo("CNY", "Nhân dân tệ", "¥", 3520.0),
            new CurrencyInfo("SGD", "Đô la Singapore", "S$", 19050.0)
    };

    private static final String PREF_NAME = "pocketly_currency_rates";
    private static final String KEY_UPDATED_AT = "updated_at";
    private static final String API_URL = "https://open.er-api.com/v6/latest/VND";

    private final SharedPreferences prefs;
    private final Map<String, Double> vndRates = new HashMap<>();

    public CurrencyRateStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        loadFromCache();
    }

    private void loadFromCache() {
        for (CurrencyInfo info : CURRENCIES) {
            String saved = prefs.getString("rate_" + info.code, null);
            double value = info.defaultVndPerUnit;
            if (saved != null) {
                try {
                    double parsed = Double.parseDouble(saved);
                    if (parsed > 0) value = parsed;
                } catch (NumberFormatException ignored) {
                }
            }
            vndRates.put(info.code, value);
        }
        vndRates.put("VND", 1.0);
    }

    public double getVndPerUnit(String code) {
        Double v = vndRates.get(code);
        return v != null && v > 0 ? v : 1.0;
    }

    public double convert(double amount, String fromCode, String toCode) {
        if (amount <= 0) return 0.0;
        if (fromCode.equals(toCode)) return amount;
        double vnd = amount * getVndPerUnit(fromCode);
        return vnd / getVndPerUnit(toCode);
    }

    public String getUpdatedLabel() {
        return prefs.getString(KEY_UPDATED_AT, null);
    }

    public static CurrencyInfo find(String code) {
        for (CurrencyInfo info : CURRENCIES) {
            if (info.code.equals(code)) return info;
        }
        return CURRENCIES[0];
    }

    /** Tải tỷ giá mới nhất trên luồng nền; thất bại vẫn giữ tỷ giá cache/mặc định. */
    public void fetchLatestAsync(FetchCallback callback) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            boolean ok = false;
            String label = getUpdatedLabel();
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(API_URL).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setRequestMethod("GET");

                if (conn.getResponseCode() == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) sb.append(line);
                    }
                    JSONObject root = new JSONObject(sb.toString());
                    JSONObject rates = root.optJSONObject("rates");
                    if (rates != null) {
                        SharedPreferences.Editor editor = prefs.edit();
                        for (CurrencyInfo info : CURRENCIES) {
                            if ("VND".equals(info.code)) continue;
                            double perVnd = rates.optDouble(info.code, 0.0);
                            if (perVnd > 0) {
                                double vndPerUnit = 1.0 / perVnd;
                                vndRates.put(info.code, vndPerUnit);
                                editor.putString("rate_" + info.code, String.valueOf(vndPerUnit));
                            }
                        }
                        label = new SimpleDateFormat("HH:mm · dd/MM/yyyy", Locale.US)
                                .format(Calendar.getInstance().getTime());
                        editor.putString(KEY_UPDATED_AT, label);
                        editor.apply();
                        ok = true;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }

            final boolean finalOk = ok;
            final String finalLabel = label;
            mainHandler.post(() -> {
                if (callback != null) callback.onResult(finalOk, finalLabel);
            });
        }).start();
    }
}
