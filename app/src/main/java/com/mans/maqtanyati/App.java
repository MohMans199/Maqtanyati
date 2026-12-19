package com.mans.maqtanyati;

import android.app.Application;
import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.mans.maqtanyati.util.LocaleHelper;

import java.util.Locale;

/**
 * The app is Arabic only, so it always runs in Arabic and right to left,
 * whatever the phone's language is.
 */
public class App extends Application {

    public static final Locale ARABIC = new Locale("ar", "EG");

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        // Per-app language: the whole app runs in Arabic, whatever the phone's language is.
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar-EG"));
    }
}
