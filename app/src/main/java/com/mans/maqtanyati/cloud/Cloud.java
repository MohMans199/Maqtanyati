package com.mans.maqtanyati.cloud;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.mans.maqtanyati.BuildConfig;
import com.mans.maqtanyati.data.Item;

/**
 * بوابة Firebase. التطبيق لازم يشتغل عادي من غير إنترنت ومن غير حساب،
 * فكل حاجة هنا بترجع «مش متاح» بهدوء لو الإعدادات مش موجودة.
 */
public final class Cloud {

    private Cloud() {
    }

    public static boolean available(Context context) {
        if (!BuildConfig.FIREBASE_CONFIGURED) return false;
        try {
            return !FirebaseApp.getApps(context).isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    public static FirebaseUser user(Context context) {
        if (!available(context)) return null;
        try {
            return FirebaseAuth.getInstance().getCurrentUser();
        } catch (Throwable t) {
            return null;
        }
    }

    /** uid الحساب الحالي، أو "local" لو مفيش حساب. */
    public static String owner(Context context) {
        FirebaseUser u = user(context);
        if (u == null) return Item.OWNER_LOCAL;
        String uid = u.getUid();
        return uid == null || uid.isEmpty() ? Item.OWNER_LOCAL : uid;
    }

    public static String email(Context context) {
        FirebaseUser u = user(context);
        return u == null || u.getEmail() == null ? "" : u.getEmail();
    }
}
