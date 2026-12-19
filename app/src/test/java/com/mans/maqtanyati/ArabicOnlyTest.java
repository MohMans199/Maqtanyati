package com.mans.maqtanyati;

import static org.junit.Assert.assertEquals;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;

/** The phone is set to English here on purpose: the app must still be Arabic and right to left. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "en-rUS-w411dp-h891dp-xxhdpi")
public class ArabicOnlyTest {

    @Test
    public void staysArabicAndRtlOnAnEnglishPhone() throws Exception {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        MainActivity activity = controller.get();

        View container = activity.findViewById(R.id.container);
        assertEquals(View.LAYOUT_DIRECTION_RTL, container.getLayoutDirection());

        TextView title = activity.findViewById(R.id.tvTitle);
        assertEquals("مقتنياتي", title.getText().toString());

        android.util.DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        View root = activity.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, metrics.widthPixels, metrics.heightPixels);
        Bitmap bitmap = Bitmap.createBitmap(metrics.widthPixels, metrics.heightPixels, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bitmap));
        File target = new File("/tmp/shots/6-english-phone.png");
        target.getParentFile().mkdirs();
        FileOutputStream out = new FileOutputStream(target);
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }
}
