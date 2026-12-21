package com.example.pocketly;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

/**
 * Cảnh báo vượt ngân sách mốc 80% và 100%, mỗi mốc chỉ báo một lần mỗi tháng (H5).
 * Được TransactionRepository.checkBudget gọi tự động sau khi lưu giao dịch chi.
 */
public final class BudgetAlert {

    private static final String CHANNEL_ID = "budget_alert";
    private static final int NOTIFICATION_BASE_ID = 3000;

    private BudgetAlert() {
    }

    public static void checkBudget(Context context, int userId, int categoryId, String dateOrPeriod) {
        if (context == null || userId <= 0 || categoryId <= 0
                || dateOrPeriod == null || dateOrPeriod.length() < 4) {
            return;
        }
        BudgetRepository repository = new BudgetRepository(context);
        if (dateOrPeriod.length() >= 10) {
            checkSinglePeriod(context, repository, userId, categoryId, dateOrPeriod.substring(0, 10));
        }
        if (dateOrPeriod.length() >= 7) {
            checkSinglePeriod(context, repository, userId, categoryId, dateOrPeriod.substring(0, 7));
        }
        checkSinglePeriod(context, repository, userId, categoryId, dateOrPeriod.substring(0, 4));
    }

    private static void checkSinglePeriod(Context context, BudgetRepository repository,
                                          int userId, int categoryId, String periodKey) {
        Budget budget = repository.getByCategoryAndMonth(userId, categoryId, periodKey);
        if (budget == null || budget.limitAmount <= 0) {
            return;
        }

        if (budget.isOverLimit()) {
            if (!budget.alerted100) {
                repository.updateAlertFlags(budget.id, userId, true, true);
                String title = context.getString(R.string.budget_alert_100_title);
                String message = context.getString(
                        R.string.budget_alert_100_text,
                        budget.categoryName,
                        Money.format(budget.spentAmount),
                        Money.format(budget.limitAmount),
                        BudgetRepository.formatPeriodLabel(periodKey)
                );
                notifyUser(context, budget.id, periodKey, title, message, R.color.error_300);
            }
        } else if (budget.isWarning()) {
            if (!budget.alerted80) {
                repository.updateAlertFlags(budget.id, userId, true, false);
                String title = context.getString(R.string.budget_alert_80_title);
                String message = context.getString(
                        R.string.budget_alert_80_text,
                        budget.categoryName,
                        budget.getPercent(),
                        Money.format(budget.spentAmount),
                        Money.format(budget.limitAmount),
                        BudgetRepository.formatPeriodLabel(periodKey)
                );
                notifyUser(context, budget.id, periodKey, title, message, R.color.warning_300);
            }
        }
    }

    private static void notifyUser(Context context, int budgetId, String month,
                                   String title, String message, int colorRes) {
        Context appContext = context.getApplicationContext();

        if (!ReminderReceiver.canNotify(appContext)) {
            new Handler(Looper.getMainLooper()).post(() ->
                    Toast.makeText(appContext, title + ": " + message, Toast.LENGTH_LONG).show());
            return;
        }

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                appContext.getString(R.string.budget_alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH
        );
        NotificationManager manager = appContext.getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(channel);
        }

        Intent intent = new Intent(appContext, BudgetActivity.class);
        intent.putExtra(BudgetActivity.EXTRA_MONTH, month);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_BASE_ID + budgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(appContext, colorRes))
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(contentIntent)
                .setAutoCancel(true);

        try {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_BASE_ID + budgetId, builder.build());
        } catch (SecurityException e) {
            new Handler(Looper.getMainLooper()).post(() ->
                    Toast.makeText(appContext, title + ": " + message, Toast.LENGTH_LONG).show());
        }
    }
}
