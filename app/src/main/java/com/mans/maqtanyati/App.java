package com.mans.maqtanyati;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import com.mans.maqtanyati.util.LocaleHelper;
import com.mans.maqtanyati.work.OverdueCheck;

import java.util.Locale;

/**
 * The app is Arabic only, so it always runs in Arabic and right to left,
 * whatever the phone's language is.
 */
public class App extends Application {

    public static final Locale ARABIC = new Locale("ar", "EG");
    public static final String CHANNEL_OVERDUE = "overdue";

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        // Per-app language: the whole app runs in Arabic, whatever the phone's language is.
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar-EG"));
        createChannel();
        OverdueCheck.schedule(this);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_OVERDUE,
                getString(R.string.notify_channel), NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(getString(R.string.notify_channel_body));
        manager.createNotificationChannel(channel);
    }

}
