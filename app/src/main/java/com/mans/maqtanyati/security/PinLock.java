package com.mans.maqtanyati.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import com.mans.maqtanyati.util.Prefs;

import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * رمز الدخول (PIN) محفوظ كـhash مملّح جوه تخزين مشفّر، مش نص صريح.
 * نفس أدوات الحماية بتاعة مصروفي: ٤ لـ٨ أرقام، محاولات خاطئة متكررة بتعمل تأخير متصاعد.
 */
public final class PinLock {

    /** أقل وأكبر عدد أرقام للرمز. الرسالة اللي بتظهر للمستخدم لازم تطابق الرقمين دول. */
    public static final int MIN_DIGITS = 4;
    public static final int MAX_DIGITS = 8;

    private static final int ITERATIONS = 120000;
    private static final int KEY_BITS = 256;

    private static final String KEY_HASH = "pin_hash";
    private static final String KEY_SALT = "pin_salt";
    private static final String KEY_FAILS = "pin_fails";
    private static final String KEY_UNTIL = "pin_until";

    /** نتيجة محاولة فتح بالرمز. */
    public enum Result {
        /** الرمز صح. */
        OK,
        /** الرمز غلط، ولسه مسموح يجرّب. */
        WRONG,
        /** محاولات كتير غلط: لازم يستنى. */
        LOCKED
    }

    private PinLock() {
    }

    private static SharedPreferences store(Context context) {
        return SecurePrefs.get(context);
    }

    /** هل فيه رمز متحدد؟ (مع ترقية أي رمز قديم كان متخزن من غير تشفير). */
    public static boolean hasPin(Context context) {
        migrateLegacy(context);
        String hash = store(context).getString(KEY_HASH, "");
        String salt = store(context).getString(KEY_SALT, "");
        return hash != null && !hash.isEmpty() && salt != null && !salt.isEmpty();
    }

    /** الشكل المسموح: أرقام بس، من ٤ لـ٨. */
    public static boolean isValidFormat(String pin) {
        if (pin == null) return false;
        if (pin.length() < MIN_DIGITS || pin.length() > MAX_DIGITS) return false;
        for (int i = 0; i < pin.length(); i++) {
            char c = pin.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    public static void setPin(Context context, String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] hash = hash(pin, salt);
        store(context).edit()
                .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .putInt(KEY_FAILS, 0)
                .putLong(KEY_UNTIL, 0L)
                .apply();
    }

    /** فحص سريع من غير ما يزوّد عدّاد المحاولات (بيتستخدم في «تغيير الرمز»). */
    public static boolean check(Context context, String pin) {
        if (!isValidFormat(pin)) return false;
        return matches(context, pin);
    }

    private static boolean matches(Context context, String pin) {
        migrateLegacy(context);
        String saltB64 = store(context).getString(KEY_SALT, "");
        String hashB64 = store(context).getString(KEY_HASH, "");
        if (saltB64 == null || hashB64 == null || hashB64.isEmpty()) return false;
        try {
            byte[] salt = Base64.decode(saltB64, Base64.NO_WRAP);
            byte[] expected = Base64.decode(hashB64, Base64.NO_WRAP);
            byte[] actual = hash(pin, salt);
            return Arrays.equals(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    /** فتح بالرمز مع عدّ المحاولات: ٥ محاولات غلط = تأخير متصاعد لحد نص ساعة. */
    public static Result verify(Context context, String pin) {
        long until = lockedUntil(context);
        if (System.currentTimeMillis() < until) return Result.LOCKED;
        if (isValidFormat(pin) && matches(context, pin)) {
            store(context).edit().putInt(KEY_FAILS, 0).putLong(KEY_UNTIL, 0L).apply();
            return Result.OK;
        }
        int fails = store(context).getInt(KEY_FAILS, 0) + 1;
        long delay = 0L;
        if (fails >= 5) {
            int step = Math.min(fails - 5, 6);
            delay = Math.min(30_000L << step, 30L * 60_000L);
        }
        SharedPreferences.Editor editor = store(context).edit().putInt(KEY_FAILS, fails);
        if (delay > 0) editor.putLong(KEY_UNTIL, System.currentTimeMillis() + delay);
        editor.apply();
        return delay > 0 ? Result.LOCKED : Result.WRONG;
    }

    /** إمتى ينتهي التأخير (0 لو مفيش تأخير). */
    public static long lockedUntil(Context context) {
        return store(context).getLong(KEY_UNTIL, 0L);
    }

    /** كام ثانية فاضلة قبل ما يقدر يجرّب تاني. */
    public static int lockedSecondsLeft(Context context) {
        long left = lockedUntil(context) - System.currentTimeMillis();
        return left <= 0 ? 0 : (int) Math.ceil(left / 1000.0);
    }

    public static void clear(Context context) {
        store(context).edit()
                .remove(KEY_HASH)
                .remove(KEY_SALT)
                .putInt(KEY_FAILS, 0)
                .putLong(KEY_UNTIL, 0L)
                .apply();
        Prefs.get(context).edit()
                .remove(Prefs.KEY_PIN_HASH)
                .remove(Prefs.KEY_PIN_SALT)
                .putBoolean(Prefs.KEY_LOCK_ENABLED, false)
                .putBoolean(Prefs.KEY_LOCK_FINGER, false)
                .apply();
    }

    /** ترقية: أي رمز اتحفظ في النسخ القديمة (من غير تشفير) بيتنقل للتخزين المشفّر ويتشال من القديم. */
    private static void migrateLegacy(Context context) {
        SharedPreferences legacy = Prefs.get(context);
        String oldHash = legacy.getString(Prefs.KEY_PIN_HASH, "");
        String oldSalt = legacy.getString(Prefs.KEY_PIN_SALT, "");
        if (oldHash == null || oldHash.isEmpty() || oldSalt == null || oldSalt.isEmpty()) return;
        SharedPreferences target = store(context);
        if (target.getString(KEY_HASH, "").isEmpty()) {
            target.edit()
                    .putString(KEY_HASH, oldHash)
                    .putString(KEY_SALT, oldSalt)
                    .apply();
        }
        legacy.edit().remove(Prefs.KEY_PIN_HASH).remove(Prefs.KEY_PIN_SALT).apply();
    }

    private static byte[] hash(String pin, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] out = factory.generateSecret(spec).getEncoded();
            spec.clearPassword();
            return out;
        } catch (Exception e) {
            throw new IllegalStateException("pin hash failed", e);
        }
    }
}
