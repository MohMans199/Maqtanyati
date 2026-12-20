package com.mans.maqtanyati;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;

import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
public class MainActivityTest {

    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("maqtanyati.db");
    }

    private void seed() {
        ItemsRepository repository = new ItemsRepository(context);
        try {
            Item a = new Item();
            a.name = "شنيور";
            a.borrower = "أحمد";
            a.dateOut = System.currentTimeMillis();
            repository.insert(a);

            Item b = new Item();
            b.name = "قلم";
            b.borrower = "سارة";
            b.dateOut = System.currentTimeMillis();
            b.markReturned(System.currentTimeMillis());
            repository.insert(b);
        } finally {
            repository.close();
        }
    }

    @Test
    public void startsEmptyWithTheEmptyState() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        assertNotNull(activity);

        View empty = activity.findViewById(R.id.emptyState);
        assertEquals(View.VISIBLE, empty.getVisibility());

        TextView out = activity.findViewById(R.id.statOutValue);
        assertEquals("0", out.getText().toString());
    }

    @Test
    public void showsSavedItemsAndCounts() {
        seed();
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        MainActivity activity = controller.get();

        RecyclerView list = activity.findViewById(R.id.list);
        assertNotNull(list.getAdapter());
        assertEquals(2, list.getAdapter().getItemCount());
        assertEquals(View.GONE, activity.findViewById(R.id.emptyState).getVisibility());

        TextView out = activity.findViewById(R.id.statOutValue);
        TextView returned = activity.findViewById(R.id.statReturnedValue);
        assertEquals("1", out.getText().toString());
        assertEquals("1", returned.getText().toString());
    }

    @Test
    public void tappingAnItemOpensTheSheet() {
        seed();
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        MainActivity activity = controller.get();

        RecyclerView list = activity.findViewById(R.id.list);
        list.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, 1080, 2000);
        assertTrue(list.getChildCount() > 0);
        list.getChildAt(0).performClick();
        ShadowLooper.idleMainLooper();

        assertNotNull(org.robolectric.shadows.ShadowDialog.getLatestDialog());
        assertTrue(org.robolectric.shadows.ShadowDialog.getLatestDialog() instanceof com.google.android.material.bottomsheet.BottomSheetDialog);
    }

    @Test
    public void peopleTabGroupsTheHolders() {
        seed();
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        com.google.android.material.bottomnavigation.BottomNavigationView nav =
                activity.findViewById(R.id.bottomNav);
        nav.setSelectedItemId(R.id.nav_people);
        ShadowLooper.idleMainLooper();

        RecyclerView people = activity.findViewById(R.id.listPeople);
        assertNotNull(people.getAdapter());
        // بس اللي معاهم حاجة دلوقتي
        assertEquals(1, people.getAdapter().getItemCount());
    }

    @Test
    public void formSavesANewItem() {
        ActivityController<com.mans.maqtanyati.ui.ItemFormActivity> controller =
                Robolectric.buildActivity(com.mans.maqtanyati.ui.ItemFormActivity.class).setup();
        com.mans.maqtanyati.ui.ItemFormActivity activity = controller.get();

        com.google.android.material.textfield.TextInputEditText name =
                activity.findViewById(R.id.etName);
        com.google.android.material.textfield.TextInputEditText borrower =
                activity.findViewById(R.id.etBorrower);
        name.setText("هيلتي");
        borrower.setText("محمود");
        activity.findViewById(R.id.btnSave).performClick();

        ItemsRepository repository = new ItemsRepository(context);
        try {
            assertEquals(1, repository.count());
            Item saved = repository.query(null, null).get(0);
            assertEquals("هيلتي", saved.name);
            assertEquals("محمود", saved.borrower);
            assertTrue(saved.isOpen());
        } finally {
            repository.close();
        }
        assertTrue(activity.isFinishing());
    }

    @Test
    public void formRefusesAnItemWithoutName() {
        ActivityController<com.mans.maqtanyati.ui.ItemFormActivity> controller =
                Robolectric.buildActivity(com.mans.maqtanyati.ui.ItemFormActivity.class).setup();
        com.mans.maqtanyati.ui.ItemFormActivity activity = controller.get();

        activity.findViewById(R.id.btnSave).performClick();

        ItemsRepository repository = new ItemsRepository(context);
        try {
            assertEquals(0, repository.count());
        } finally {
            repository.close();
        }
    }
}
