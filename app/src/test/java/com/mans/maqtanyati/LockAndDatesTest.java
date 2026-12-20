package com.mans.maqtanyati;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.security.PinLock;
import com.mans.maqtanyati.util.Prefs;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** رمز الدخول وحساب المتأخر. */
@RunWith(RobolectricTestRunner.class)
public class LockAndDatesTest {

    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        Prefs.get(context).edit().clear().apply();
    }

    @Test
    public void pinIsStoredHashedAndChecked() {
        PinLock.setPin(context, "1234");
        assertTrue(PinLock.hasPin(context));
        assertTrue(PinLock.check(context, "1234"));
        assertFalse(PinLock.check(context, "4321"));
        assertFalse(PinLock.check(context, ""));
        assertFalse(PinLock.check(context, "123456789"));

        String stored = Prefs.pinHash(context);
        assertFalse("الرمز ما يتخزنش نص صريح", stored.contains("1234"));
    }

    @Test
    public void pinFormatIsFourToEightDigits() {
        assertTrue(PinLock.isValidFormat("1234"));
        assertTrue(PinLock.isValidFormat("123456"));
        assertTrue("٨ أرقام مسموحة زي ما الرسالة بتقول", PinLock.isValidFormat("12345678"));
        assertFalse(PinLock.isValidFormat("123"));
        assertFalse("٩ أرقام مرفوضة", PinLock.isValidFormat("123456789"));
        assertFalse(PinLock.isValidFormat("12a4"));
    }

    @Test
    public void wrongAttemptsLockTheScreenForAWhile() {
        PinLock.setPin(context, "1234");
        for (int i = 0; i < 4; i++) {
            assertEquals(PinLock.Result.WRONG, PinLock.verify(context, "9999"));
        }
        assertEquals("المحاولة الخامسة بتعمل تأخير", PinLock.Result.LOCKED, PinLock.verify(context, "9999"));
        assertEquals("حتى الرمز الصح مرفوض وقت التأخير",
                PinLock.Result.LOCKED, PinLock.verify(context, "1234"));
        assertTrue(PinLock.lockedSecondsLeft(context) > 0);
    }

    @Test
    public void thePinNeverLandsInThePlainSettingsFile() {
        PinLock.setPin(context, "87654321");
        assertTrue(PinLock.check(context, "87654321"));
        assertEquals("مفيش أثر للرمز في الإعدادات العادية", "", Prefs.pinHash(context));
    }

    @Test
    public void clearingThePinTurnsTheLockOff() {
        PinLock.setPin(context, "5555");
        Prefs.get(context).edit().putBoolean(Prefs.KEY_LOCK_ENABLED, true).apply();
        PinLock.clear(context);
        assertFalse(PinLock.hasPin(context));
        assertFalse(Prefs.lockEnabled(context));
    }

    @Test
    public void lateDaysCountByCalendar() {
        Item item = new Item();
        item.status = Item.STATUS_OUT;
        long now = 1766000000000L; // ديسمبر 2026
        item.dateDue = now - 3L * 24 * 60 * 60 * 1000;
        assertTrue(item.isLate(now));
        assertEquals(3, item.daysLate(now));

        item.dateDue = now + 24L * 60 * 60 * 1000;
        assertFalse(item.isLate(now));
        assertEquals(0, item.daysLate(now));

        item.dateDue = now;
        assertFalse("يوم الرجوع نفسه مش متأخر", item.isLate(now));
    }

    @Test
    public void returnedItemsAreNeverLate() {
        Item item = new Item();
        item.status = Item.STATUS_RETURNED;
        item.dateDue = 1000L;
        assertFalse(item.isLate(System.currentTimeMillis()));
    }
}
