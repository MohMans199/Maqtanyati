package com.mans.maqtanyati.security;

import android.content.Context;
import android.util.Base64;

import com.mans.maqtanyati.util.Prefs;

import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** رمز الدخول (PIN) محفوظ كـ hash مملّح، مش نص صريح. */
public final class PinLock {

    private static final int ITERATIONS = 120000;
    private static final int KEY_BITS = 256;

    private PinLock() {
    }

    public static boolean hasPin(Context context) {
        String hash = Prefs.pinHash(context);
        String salt = Prefs.pinSalt(context);
        return hash != null && !hash.isEmpty() && salt != null && !salt.isEmpty();
    }

    public static boolean isValidFormat(String pin) {
        return pin != null && pin.matches("[0-9]{4,6}");
    }

    public static void setPin(Context context, String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] hash = hash(pin, salt);
        Prefs.get(context).edit()
                .putString(Prefs.KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(Prefs.KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .apply();
    }

    public static boolean check(Context context, String pin) {
        if (!isValidFormat(pin)) return false;
        String saltB64 = Prefs.pinSalt(context);
        String hashB64 = Prefs.pinHash(context);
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

    public static void clear(Context context) {
        Prefs.get(context).edit()
                .remove(Prefs.KEY_PIN_HASH)
                .remove(Prefs.KEY_PIN_SALT)
                .putBoolean(Prefs.KEY_LOCK_ENABLED, false)
                .putBoolean(Prefs.KEY_LOCK_FINGER, false)
                .apply();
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
