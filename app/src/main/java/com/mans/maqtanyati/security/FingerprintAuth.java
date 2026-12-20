package com.mans.maqtanyati.security;

import android.content.Context;
import android.hardware.fingerprint.FingerprintManager;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;

/**
 * فتح ببصمة الإصبع بس، مش الوش.
 * بنستخدم FingerprintManager (زي مصروفي) مش BiometricPrompt،
 * لأن BiometricPrompt بيسمح للنظام يعرض بصمة الوجه على الأجهزة اللي بتعتبرها "قوية".
 */
@SuppressWarnings("deprecation")
public final class FingerprintAuth {

    public interface Callback {
        void onSuccess();

        void onError(String message);
    }

    private FingerprintAuth() {
    }

    private static FingerprintManager manager(Context context) {
        Object service = context.getSystemService(Context.FINGERPRINT_SERVICE);
        return service instanceof FingerprintManager ? (FingerprintManager) service : null;
    }

    /** متاح؟ لازم يكون فيه مستشعر إصبع وجوّه بصمة مسجّلة في إعدادات التليفون. */
    public static boolean available(Context context) {
        try {
            FingerprintManager m = manager(context);
            return m != null && m.isHardwareDetected() && m.hasEnrolledFingerprints();
        } catch (Throwable t) {
            return false;
        }
    }

    public static CancellationSignal prompt(Context context, Callback cb) {
        FingerprintManager m = manager(context);
        if (m == null || !available(context)) {
            cb.onError("البصمة مش متاحة على التليفون ده");
            return null;
        }
        CancellationSignal signal = new CancellationSignal();
        final boolean[] done = {false};
        FingerprintManager.AuthenticationCallback callback = new FingerprintManager.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult result) {
                if (!done[0]) {
                    done[0] = true;
                    cb.onSuccess();
                }
            }

            @Override
            public void onAuthenticationError(int errorCode, CharSequence errString) {
                if (!done[0]) {
                    done[0] = true;
                    cb.onError("البصمة مشتغلتش. استخدم الرمز.");
                }
            }

            @Override
            public void onAuthenticationFailed() {
                // محاولة غلط: نسيب المستخدم يحاول تاني من غير ما نقفل الشاشة
            }
        };
        try {
            m.authenticate(null, signal, 0, callback, new Handler(Looper.getMainLooper()));
        } catch (Throwable t) {
            cb.onError("البصمة مشتغلتش. استخدم الرمز.");
            return null;
        }
        return signal;
    }
}
