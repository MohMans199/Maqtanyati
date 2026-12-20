package com.mans.maqtanyati.security;

import android.content.Context;

import com.mans.maqtanyati.util.Prefs;

/**
 * حالة القفل في الجلسة: هل التطبيق مفتوح دلوقتي، وإمتى كان في الخلفية.
 * القفل بيتفعّل على شاشة القفل (LockActivity)، وكل شاشة بتسأل beforeStart.
 */
public final class LockState {

    private static boolean unlocked = false;
    private static long backgroundAt = 0L;
    private static int visible = 0;

    private LockState() {
    }

    public static void onActivityStarted() {
        visible++;
    }

    public static void onActivityStopped() {
        visible = Math.max(0, visible - 1);
        if (visible == 0) backgroundAt = System.currentTimeMillis();
    }

    public static void markUnlocked() {
        unlocked = true;
        backgroundAt = 0L;
    }

    /** بيتنادى لما المستخدم يقفل التطبيق من الإعدادات أو يمسح الرمز. */
    public static void reset() {
        unlocked = false;
        backgroundAt = 0L;
    }

    public static boolean shouldLock(Context context) {
        if (!Prefs.lockEnabled(context)) return false;
        if (!PinLock.hasPin(context)) return false;
        if (!unlocked) return true;
        int timeout = Prefs.lockTimeoutSeconds(context);
        if (backgroundAt <= 0L) return false;
        if (timeout <= 0) return true;
        return System.currentTimeMillis() - backgroundAt >= timeout * 1000L;
    }
}
