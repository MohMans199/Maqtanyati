package com.mans.maqtanyati;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.ui.ItemFormActivity;

import org.junit.Before;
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

/** Renders the real screens off-device so the layout can be looked at, not guessed. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33, qualifiers = "ar-rEG-w411dp-h891dp-xxhdpi")
public class ScreenshotTest {

    private static final File OUT = new File("/tmp/shots");

    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("maqtanyati.db");
        OUT.mkdirs();
    }

    private void seed() {
        ItemsRepository repository = new ItemsRepository(context);
        long now = System.currentTimeMillis();
        long week = 7L * 24 * 60 * 60 * 1000;
        try {
            Item drill = new Item();
            drill.name = "شنيور كهربا";
            drill.category = Item.CAT_TOOLS;
            drill.borrower = "أحمد فتحي";
            drill.place = Item.PLACE_HOME;
            drill.dateOut = now - 20 * 24 * 60 * 60 * 1000L;
            drill.dateDue = now - 6 * 24 * 60 * 60 * 1000L;
            repository.insert(drill);

            Item hammer = new Item();
            hammer.name = "هيلتي";
            hammer.category = Item.CAT_DEVICES;
            hammer.borrower = "محمود";
            hammer.place = Item.PLACE_WORK;
            hammer.dateOut = now - 3 * 24 * 60 * 60 * 1000L;
            hammer.dateDue = now + week;
            repository.insert(hammer);

            Item pen = new Item();
            pen.name = "قلم حبر";
            pen.category = Item.CAT_SUPPLIES;
            pen.borrower = "سارة";
            pen.place = Item.PLACE_HOME;
            pen.dateOut = now - 10 * 24 * 60 * 60 * 1000L;
            pen.markReturned(now - 2 * 24 * 60 * 60 * 1000L);
            repository.insert(pen);

            Item wrench = new Item();
            wrench.name = "مفتاح إنجليزي";
            wrench.category = Item.CAT_TOOLS;
            wrench.borrower = "كريم";
            wrench.place = Item.PLACE_OTHER;
            wrench.placeOther = "الورشة";
            wrench.dateOut = now - 40 * 24 * 60 * 60 * 1000L;
            wrench.markDamaged(now - 1 * 24 * 60 * 60 * 1000L);
            repository.insert(wrench);

            Item drill2 = new Item();
            drill2.name = "شاكوش";
            drill2.category = Item.CAT_TOOLS;
            drill2.borrower = "أحمد فتحي";
            drill2.place = Item.PLACE_HOME;
            drill2.dateOut = now - 2 * 24 * 60 * 60 * 1000L;
            repository.insert(drill2);
        } finally {
            repository.close();
        }
    }

    private void capture(ActivityController<? extends android.app.Activity> controller, String name) throws Exception {
        android.app.Activity activity = controller.get();
        android.util.DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        int width = metrics.widthPixels;
        int height = metrics.heightPixels;
        View root = activity.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        ShadowLooper.idleMainLooper();
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        root.draw(canvas);
        File target = new File(OUT, name + ".png");
        FileOutputStream out = new FileOutputStream(target);
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("screenshot: " + target.getAbsolutePath() + " " + target.length() + " bytes");
    }

    @Test
    public void itemsScreen() throws Exception {
        seed();
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        capture(controller, "1-items");
    }

    @Test
    public void peopleScreen() throws Exception {
        seed();
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        controller.get().findViewById(R.id.bottomNav);
        com.google.android.material.bottomnavigation.BottomNavigationView nav =
                controller.get().findViewById(R.id.bottomNav);
        nav.setSelectedItemId(R.id.nav_people);
        ShadowLooper.idleMainLooper();
        capture(controller, "2-people");
    }

    @Test
    public void settingsScreen() throws Exception {
        seed();
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        com.google.android.material.bottomnavigation.BottomNavigationView nav =
                controller.get().findViewById(R.id.bottomNav);
        nav.setSelectedItemId(R.id.nav_settings);
        ShadowLooper.idleMainLooper();
        capture(controller, "3-settings");
    }

    @Test
    public void sheetScreen() throws Exception {
        seed();
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        androidx.recyclerview.widget.RecyclerView list = controller.get().findViewById(R.id.list);
        list.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 1233, 2000);
        list.getChildAt(0).performClick();
        ShadowLooper.idleMainLooper();
        android.app.Dialog dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        View sheet = dialog.getWindow().getDecorView();
        sheet.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.AT_MOST));
        int h = Math.max(1, sheet.getMeasuredHeight());
        sheet.layout(0, 0, 1233, h);
        ShadowLooper.idleMainLooper();
        Bitmap bitmap = Bitmap.createBitmap(1233, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xFFEEF2F0);
        sheet.draw(canvas);
        File target = new File(OUT, "5-sheet.png");
        FileOutputStream out = new FileOutputStream(target);
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("screenshot: " + target.getAbsolutePath() + " " + target.length() + " bytes");
    }

    @Test
    public void formScreen() throws Exception {
        seed();
        ActivityController<ItemFormActivity> controller =
                Robolectric.buildActivity(ItemFormActivity.class).setup();
        ShadowLooper.idleMainLooper();
        capture(controller, "4-form");
    }

    /** شاشة القفل: الرمز والبصمة. */
    @Test
    public void lockScreen() throws Exception {
        com.mans.maqtanyati.security.PinLock.setPin(context, "123456");
        com.mans.maqtanyati.util.Prefs.get(context).edit()
                .putBoolean(com.mans.maqtanyati.util.Prefs.KEY_LOCK_ENABLED, true).apply();
        ActivityController<com.mans.maqtanyati.ui.LockActivity> controller =
                Robolectric.buildActivity(com.mans.maqtanyati.ui.LockActivity.class).setup();
        ShadowLooper.idleMainLooper();
        capture(controller, "7-lock");
    }

    /** نافذة تحديد الرمز: الرسالة والحد اللي الخانة بتقبله لازم يتفقوا. */
    @Test
    public void pinDialog() throws Exception {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        com.mans.maqtanyati.ui.PinDialog.show(controller.get(), null, null);
        ShadowLooper.idleMainLooper();
        android.app.Dialog dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        View box = dialog.getWindow().getDecorView();
        box.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.AT_MOST));
        int h = Math.max(1, box.getMeasuredHeight());
        box.layout(0, 0, 1233, h);
        ShadowLooper.idleMainLooper();
        Bitmap bitmap = Bitmap.createBitmap(1233, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xFFEEF2F0);
        box.draw(canvas);
        File target = new File(OUT, "8-pin-dialog.png");
        FileOutputStream out = new FileOutputStream(target);
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
        System.out.println("screenshot: " + target.getAbsolutePath() + " " + target.length() + " bytes");
    }

    /** نافذة الرمز لما يكون فيه خطأ فعلي: الرسالة الحمرا تحت بس. */
    @Test
    public void pinDialogWithError() throws Exception {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        com.mans.maqtanyati.ui.PinDialog.show(controller.get(), null, null);
        ShadowLooper.idleMainLooper();
        android.app.Dialog dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        View box = dialog.getWindow().getDecorView();
        android.widget.EditText first = firstField(box);
        if (first != null) {
            first.setText("12");
        }
        ShadowLooper.idleMainLooper();
        box.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.AT_MOST));
        int h = Math.max(1, box.getMeasuredHeight());
        box.layout(0, 0, 1233, h);
        ShadowLooper.idleMainLooper();
        Bitmap bitmap = Bitmap.createBitmap(1233, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xFFEEF2F0);
        box.draw(canvas);
        File target = new File(OUT, "9-pin-dialog-error.png");
        FileOutputStream out = new FileOutputStream(target);
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        out.close();
    }

    private android.widget.EditText firstField(View root) {
        if (root instanceof android.widget.EditText) return (android.widget.EditText) root;
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                android.widget.EditText found = firstField(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }
}
