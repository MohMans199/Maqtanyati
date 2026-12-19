package com.mans.maqtanyati.util;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

/**
 * The app is Arabic only. Every screen gets a context forced to Arabic and RTL,
 * so the layout stays right to left even when the phone is set to English.
 */
public final class LocaleHelper {

    public static final Locale ARABIC = new Locale("ar", "EG");

    private LocaleHelper() {
    }

    public static Context wrap(Context base) {
        Locale.setDefault(ARABIC);
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(ARABIC);
        configuration.setLayoutDirection(ARABIC);
        return base.createConfigurationContext(configuration);
    }
}
