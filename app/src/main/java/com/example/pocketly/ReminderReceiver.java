package com.example.pocketly;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import java.util.Calendar;

/**
 * Nhắc nhập chi tiêu hằng ngày (Q8).
 *
 * Cách hoạt động:
 *  1. Bật nhắc nhở trong Cài đặt -> gọi ReminderReceiver.schedule(context)
 *  2. AlarmManager hẹn giờ, đến giờ hệ thống gửi broadcast tới ReminderReceiver
 *  3. onReceive hiện thông báo (bấm vào thông báo mở app), rồi hẹn tiếp ngày mai
 *  4. Khi điện thoại khởi động lại, các hẹn giờ bị xoá, nên nhận thêm broadcast
 *     BOOT_COMPLETED để hẹn giờ lại.
 */
public class ReminderReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "daily_reminder";
    private static final int NOTIFICATION_ID = 1001;
    private static final int REQUEST_ALARM = 2001;
    private static final int REQUEST_OPEN_APP = 2002;
    private static final long WINDOW_MILLIS = 10 * 60 * 1000; // cho phép trễ tối đa 10 phút

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Session.isReminderEnabled(context)) return;

        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            // Đến giờ nhắc: hiện thông báo
            showNotification(context);
        }
        // Hẹn lần nhắc tiếp theo (ngày mai). Cũng chạy khi máy vừa khởi động lại.
        schedule(context);
    }

    // ---------- Hẹn giờ ----------

    /**
     * Hẹn MỘT lần nhắc vào giờ đã lưu trong Session (dạng "HH:mm"), lần gần nhất sắp tới.
     * Mỗi lần nhắc xong, onReceive lại gọi hàm này để hẹn tiếp ngày hôm sau.
     *
     * Không dùng setRepeating vì Android coi đó là hẹn "không chính xác", có thể trễ cả chục tiếng.
     * setWindow cho phép trễ tối đa 10 phút mà không cần xin quyền hẹn giờ chính xác.
     */
    public static void schedule(Context context) {
        String[] parts = Session.getReminderTime(context).split(":");
        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        // Nếu giờ hôm nay đã qua thì bắt đầu từ ngày mai
        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_MONTH, 1);
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        alarmManager.setWindow(AlarmManager.RTC_WAKEUP,
                calendar.getTimeInMillis(),
                WINDOW_MILLIS,
                alarmIntent(context));
    }

    /** Huỷ hẹn giờ khi tắt nhắc nhở. */
    public static void cancel(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        alarmManager.cancel(alarmIntent(context));
    }

    private static PendingIntent alarmIntent(Context context) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        return PendingIntent.getBroadcast(context, REQUEST_ALARM, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // ---------- Thông báo ----------

    /** Từ Android 13 (API 33) phải được người dùng cho phép mới gửi được thông báo. */
    public static boolean canNotify(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true;
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static void showNotification(Context context) {
        if (!canNotify(context)) return;

        // Kênh thông báo (bắt buộc từ Android 8). Tạo nhiều lần cũng không sao.
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(channel);

        // Bấm vào thông báo thì mở màn Thêm giao dịch.
        // Đi qua Trang chủ để vẫn kiểm tra đăng nhập và mã PIN, bấm Back thì về Trang chủ.
        Intent openApp = new Intent(context, MainActivity.class);
        openApp.putExtra(MainActivity.EXTRA_OPEN_ADD_TRANSACTION, true);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(context, REQUEST_OPEN_APP, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.primary_300))
                .setContentTitle(context.getString(R.string.reminder_title))
                .setContentText(context.getString(R.string.reminder_text))
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText(context.getString(R.string.reminder_text)))
                .setContentIntent(contentIntent)
                .setAutoCancel(true);

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
        } catch (SecurityException e) {
            // Người dùng vừa thu hồi quyền thông báo: bỏ qua
        }
    }
}
