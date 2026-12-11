package com.example.documentrenewal;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.TimeUnit;

public final class ExpiryReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL_ID = "document_expiry";
    private static final String EXTRA_ID = "document_id";
    private static final String EXTRA_NAME = "document_name";
    private static final String EXTRA_EXPIRY = "document_expiry";

    static void schedule(Context context, long id, String name, long expiryMillis) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        long reminderAt = Math.max(System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(5),
                expiryMillis - TimeUnit.DAYS.toMillis(30));
        PendingIntent pending = reminderIntent(context, id, name, expiryMillis);
        alarms.cancel(pending);
        if (expiryMillis > System.currentTimeMillis()) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderAt, pending);
        }
    }

    static void cancel(Context context, long id) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pending = reminderIntent(context, id, "", 0);
        alarms.cancel(pending);
        pending.cancel();
    }

    private static PendingIntent reminderIntent(Context context, long id, String name, long expiryMillis) {
        Intent intent = new Intent(context, ExpiryReminderReceiver.class);
        intent.putExtra(EXTRA_ID, id);
        intent.putExtra(EXTRA_NAME, name);
        intent.putExtra(EXTRA_EXPIRY, expiryMillis);
        return PendingIntent.getBroadcast(
                context,
                Long.hashCode(id),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23
                        ? PendingIntent.FLAG_IMMUTABLE : 0));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        long expiryMillis = intent.getLongExtra(EXTRA_EXPIRY, 0);
        String name = intent.getStringExtra(EXTRA_NAME);
        if (name == null || expiryMillis == 0) {
            return;
        }
        long days = Math.max(0, TimeUnit.MILLISECONDS.toDays(
                expiryMillis - System.currentTimeMillis()));
        String date = DateFormat.getDateInstance(DateFormat.MEDIUM)
                .format(new Date(expiryMillis));
        String message = days == 0
                ? "ينتهي اليوم (" + date + ")"
                : "متبقي " + days + " يوم — " + date;

        Intent openApp = new Intent(context, MainActivity.class);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context,
                Long.hashCode(intent.getLongExtra(EXTRA_ID, 0)),
                openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23
                        ? PendingIntent.FLAG_IMMUTABLE : 0));

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("موعد تجديد مستندك")
                .setContentText(name + ": " + message)
                .setStyle(new Notification.BigTextStyle().bigText(name + ": " + message))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build();

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        manager.notify(Long.hashCode(intent.getLongExtra(EXTRA_ID, 0)), notification);
    }
}
