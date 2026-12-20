package com.mans.maqtanyati.work;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** بيستقبل تنبيه AlarmManager اليومي ويشغّل الفحص. */
public class OverdueReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) return;
        final Context app = context.getApplicationContext();
        OverdueCheck.run(app);
        OverdueCheck.schedule(app);
    }
}
