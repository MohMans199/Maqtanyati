package com.mans.maqtanyati.util;

import android.content.Context;
import android.content.SharedPreferences;

/** إعدادات محلية صغيرة: آخر مزامنة، القفل، التنبيه. */
public final class Prefs {

    private static final String FILE = "maq_settings";

    public static final String KEY_LAST_SYNC = "last_sync_ms";
    public static final String KEY_LAST_SYNC_ERROR = "last_sync_error";
    public static final String KEY_LOCK_ENABLED = "lock_enabled";
    public static final String KEY_LOCK_FINGER = "lock_finger";
    public static final String KEY_PIN_HASH = "pin_hash";
    public static final String KEY_PIN_SALT = "pin_salt";
    public static final String KEY_LOCK_TIMEOUT = "lock_timeout_sec";
    public static final String KEY_NOTIFY_OVERDUE = "notify_overdue";
    public static final String KEY_SECURITY_OFFERED = "security_offered";

    private Prefs() {
    }

    public static SharedPreferences get(Context context) {
        return context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static long lastSync(Context context) {
        return get(context).getLong(KEY_LAST_SYNC, 0L);
    }

    public static String lastSyncError(Context context) {
        return get(context).getString(KEY_LAST_SYNC_ERROR, "");
    }

    public static void setLastSync(Context context, long when, String error) {
        get(context).edit()
                .putLong(KEY_LAST_SYNC, when)
                .putString(KEY_LAST_SYNC_ERROR, error == null ? "" : error)
                .apply();
    }

    public static boolean lockEnabled(Context context) {
        return get(context).getBoolean(KEY_LOCK_ENABLED, false);
    }

    public static boolean fingerEnabled(Context context) {
        return get(context).getBoolean(KEY_LOCK_FINGER, false);
    }

    public static int lockTimeoutSeconds(Context context) {
        return get(context).getInt(KEY_LOCK_TIMEOUT, 0);
    }

    /** هل عرضنا عليه تأمين التطبيق بعد أول تسجيل دخول؟ (مرة واحدة بس) */
    public static boolean securityOffered(Context context) {
        return get(context).getBoolean(KEY_SECURITY_OFFERED, false);
    }

    public static void markSecurityOffered(Context context) {
        get(context).edit().putBoolean(KEY_SECURITY_OFFERED, true).apply();
    }

    public static boolean notifyOverdue(Context context) {
        return get(context).getBoolean(KEY_NOTIFY_OVERDUE, true);
    }

    public static String pinHash(Context context) {
        return get(context).getString(KEY_PIN_HASH, "");
    }

    public static String pinSalt(Context context) {
        return get(context).getString(KEY_PIN_SALT, "");
    }
}
