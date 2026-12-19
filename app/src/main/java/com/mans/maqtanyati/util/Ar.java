package com.mans.maqtanyati.util;

import java.util.Calendar;
import java.util.Locale;

/** Arabic text helpers: dates, and plurals that read naturally in Egyptian Arabic. */
public final class Ar {

    private static final String[] MONTHS = {
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    };

    private Ar() {
    }

    /** "12 ديسمبر 2026" with western digits, the way numbers are written in Egypt. */
    public static String date(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return String.format(Locale.US, "%d %s %d",
                c.get(Calendar.DAY_OF_MONTH), MONTHS[c.get(Calendar.MONTH)], c.get(Calendar.YEAR));
    }

    /** "12 ديسمبر" without the year. */
    public static String shortDate(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return String.format(Locale.US, "%d %s",
                c.get(Calendar.DAY_OF_MONTH), MONTHS[c.get(Calendar.MONTH)]);
    }

    /** "12 ديسمبر 2026، 4:35 م" */
    public static String dateTime(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        int hour = c.get(Calendar.HOUR_OF_DAY);
        int minute = c.get(Calendar.MINUTE);
        String suffix = hour < 12 ? "ص" : "م";
        int hour12 = hour % 12;
        if (hour12 == 0) hour12 = 12;
        return String.format(Locale.US, "%d %s %d، %d:%02d %s",
                c.get(Calendar.DAY_OF_MONTH), MONTHS[c.get(Calendar.MONTH)], c.get(Calendar.YEAR),
                hour12, minute, suffix);
    }

    /** "معاه 3 مقتنيات" / "معاه مقتنية واحدة" */
    public static String heldCount(int count) {
        if (count == 1) return "معاه مقتنية واحدة";
        if (count == 2) return "معاه مقتنيتين";
        if (count >= 3 && count <= 10) return "معاه " + count + " مقتنيات";
        return "معاه " + count + " مقتنية";
    }

    /** "متأخرة يوم" / "متأخرة يومين" / "متأخرة 5 أيام" */
    public static String daysLate(int days) {
        if (days <= 1) return "متأخرة يوم";
        if (days == 2) return "متأخرة يومين";
        if (days <= 10) return "متأخرة " + days + " أيام";
        return "متأخرة " + days + " يوم";
    }

    public static String lateCount(int count) {
        if (count == 1) return "فيه واحدة متأخرة";
        return "فيه " + count + " متأخرة";
    }

    public static String firstLetter(String name) {
        String trimmed = name == null ? "" : name.trim();
        return trimmed.isEmpty() ? "؟" : trimmed.substring(0, 1);
    }
}
