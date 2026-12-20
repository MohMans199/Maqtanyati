package com.mans.maqtanyati.work;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.mans.maqtanyati.App;
import com.mans.maqtanyati.MainActivity;
import com.mans.maqtanyati.R;
import com.mans.maqtanyati.cloud.Cloud;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.util.Prefs;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** فحص المتأخر + التنبيه اليومي، من غير أي مكتبات إضافية (AlarmManager). */
public final class OverdueCheck {

    public static final int NOTIFICATION_ID = 4101;
    private static final int REQUEST_CODE = 4102;

    private OverdueCheck() {
    }

    /** يظبط تنبيه يومي حوالين وقت معيّن. */
    public static void schedule(Context context) {
        try {
            AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (manager == null) return;
            PendingIntent pending = PendingIntent.getBroadcast(context, REQUEST_CODE,
                    new Intent(context, OverdueReceiver.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Calendar next = Calendar.getInstance();
            next.set(Calendar.HOUR_OF_DAY, 10);
            next.set(Calendar.MINUTE, 0);
            next.set(Calendar.SECOND, 0);
            if (next.getTimeInMillis() <= System.currentTimeMillis()) {
                next.add(Calendar.DAY_OF_MONTH, 1);
            }
            manager.setInexactRepeating(AlarmManager.RTC, next.getTimeInMillis(),
                    AlarmManager.INTERVAL_DAY, pending);
        } catch (Throwable ignored) {
        }
    }

    /** الفحص نفسه: لو فيه متأخر، تنبيه واحد. */
    public static void run(Context context) {
        try {
            if (!Prefs.notifyOverdue(context)) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
            List<Item> late = new ArrayList<>();
            long now = System.currentTimeMillis();
            ItemsRepository repo = new ItemsRepository(context, Cloud.owner(context));
            try {
                for (Item item : repo.query(null, Item.STATUS_OUT)) {
                    if (item.isLate(now)) late.add(item);
                }
            } finally {
                repo.close();
            }
            if (late.isEmpty()) {
                NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID);
                return;
            }
            notify(context, late);
        } catch (Throwable ignored) {
            // التنبيه مش حرج: ما يوقفش أي حاجة
        }
    }

    private static void notify(Context context, List<Item> late) {
        StringBuilder body = new StringBuilder();
        int shown = 0;
        for (Item item : late) {
            if (shown >= 3) break;
            if (body.length() > 0) body.append("، ");
            body.append(item.name).append(" مع ").append(item.cleanBorrower());
            shown++;
        }
        if (late.size() > shown) body.append("، وكمان ").append(late.size() - shown);

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pending = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new NotificationCompat.Builder(context, App.CHANNEL_OVERDUE)
                .setSmallIcon(R.drawable.ic_warning)
                .setContentTitle(context.getString(R.string.notify_late_title, late.size()))
                .setContentText(body.toString())
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body.toString()))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build();
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification);
        } catch (SecurityException ignored) {
        }
    }

    /** للاستخدام في الاختبارات أو للتنظيف. */
    public static void cancel(Context context) {
        try {
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) manager.cancel(NOTIFICATION_ID);
        } catch (Throwable ignored) {
        }
    }
}
