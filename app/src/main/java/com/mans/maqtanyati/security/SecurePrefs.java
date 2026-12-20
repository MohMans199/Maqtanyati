package com.mans.maqtanyati.security;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

/**
 * تخزين مشفّر لأسرار التطبيق (زي مصروفي): المفتاح الرئيسي جوه Android Keystore،
 * والقيم نفسها مشفّرة، فملف الإعدادات لو اتقرأ من بره مش بيبان فيه أي سر.
 */
public final class SecurePrefs {

    private static final String FILE = "maq_secure";
    private static final String FALLBACK_FILE = "maq_secure_fallback";

    private static SharedPreferences cached;

    private SecurePrefs() {
    }

    public static synchronized SharedPreferences get(Context context) {
        if (cached != null) return cached;
        Context app = context.getApplicationContext();
        try {
            MasterKey key = new MasterKey.Builder(app)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            cached = EncryptedSharedPreferences.create(app, FILE, key,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
        } catch (Throwable t) {
            // لو التشفير مش متاح على الجهاز لأي سبب، مش بنقفل التطبيق في وش صاحبه:
            // بنرجع لتخزين عادي، والرمز نفسه لسه محفوظ كـhash مملّح مش نص صريح.
            cached = app.getSharedPreferences(FALLBACK_FILE, Context.MODE_PRIVATE);
        }
        return cached;
    }

    static void reset() {
        cached = null;
    }
}
