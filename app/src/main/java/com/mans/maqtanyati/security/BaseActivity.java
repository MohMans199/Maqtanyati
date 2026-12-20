package com.mans.maqtanyati.security;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.mans.maqtanyati.ui.LockActivity;
import com.mans.maqtanyati.util.LocaleHelper;

/** كل شاشات التطبيق بتورث من هنا عشان القفل يتفحص قبل ما تظهر. */
public abstract class BaseActivity extends AppCompatActivity {

    private static boolean lockShowing = false;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
    }

    @Override
    protected void onStart() {
        super.onStart();
        LockState.onActivityStarted();
        if (!(this instanceof LockActivity) && LockState.shouldLock(this) && !lockShowing) {
            lockShowing = true;
            startActivity(new Intent(this, LockActivity.class));
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        LockState.onActivityStopped();
    }

    public static void lockScreenClosed() {
        lockShowing = false;
    }
}
