package com.mans.maqtanyati;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.data.PersonGroup;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class ItemsRepositoryTest {

    private ItemsRepository repository;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("maqtanyati.db");
        repository = new ItemsRepository(context);
    }

    @After
    public void tearDown() {
        repository.close();
    }

    private Item sample(String name, String borrower, String status) {
        Item item = new Item();
        item.name = name;
        item.borrower = borrower;
        item.status = status;
        item.dateOut = 1700000000000L;
        return item;
    }

    @Test
    public void savesAndReadsBack() {
        Item item = sample("شنيور", "أحمد", Item.STATUS_OUT);
        long id = repository.insert(item);
        assertTrue(id > 0);

        Item loaded = repository.find(id);
        assertNotNull(loaded);
        assertEquals("شنيور", loaded.name);
        assertEquals("أحمد", loaded.borrower);
        assertTrue(loaded.isOpen());
    }

    @Test
    public void changingStatusIsSaved() {
        Item item = sample("هيلتي", "محمود", Item.STATUS_OUT);
        repository.insert(item);
        item.markReturned(1700900000000L);
        assertEquals(1, repository.update(item));

        Item loaded = repository.find(item.id);
        assertTrue(loaded.isReturned());
        assertEquals(Long.valueOf(1700900000000L), loaded.dateClosed);
    }

    @Test
    public void statsCountEveryState() {
        repository.insert(sample("شنيور", "أحمد", Item.STATUS_OUT));
        repository.insert(sample("قلم", "سارة", Item.STATUS_RETURNED));
        repository.insert(sample("شاكوش", "أحمد", Item.STATUS_DAMAGED));

        ItemsRepository.Stats stats = repository.stats(System.currentTimeMillis());
        assertEquals(1, stats.out);
        assertEquals(1, stats.returned);
        assertEquals(1, stats.damaged);
        assertEquals(3, stats.total());
    }

    @Test
    public void lateOnlyWhenStillOutAndPastDue() {
        long now = 1700900000000L; // 2023-11-25
        Item late = sample("شنيور", "أحمد", Item.STATUS_OUT);
        late.dateDue = 1700000000000L;
        Item notYet = sample("هيلتي", "محمود", Item.STATUS_OUT);
        notYet.dateDue = 1800000000000L;
        Item returnedLate = sample("قلم", "سارة", Item.STATUS_RETURNED);
        returnedLate.dateDue = 1700000000000L;
        repository.insert(late);
        repository.insert(notYet);
        repository.insert(returnedLate);

        assertEquals(1, repository.stats(now).late);
        assertTrue(late.isLate(now));
        assertFalse(notYet.isLate(now));
        assertFalse(returnedLate.isLate(now));
    }

    @Test
    public void filtersByStatusAndText() {
        repository.insert(sample("شنيور", "أحمد", Item.STATUS_OUT));
        repository.insert(sample("قلم", "سارة", Item.STATUS_RETURNED));

        assertEquals(1, repository.query(null, Item.STATUS_OUT).size());
        assertEquals(1, repository.query(null, Item.STATUS_RETURNED).size());
        assertEquals(2, repository.query(null, null).size());
        assertEquals(1, repository.query("سارة", null).size());
        assertEquals(1, repository.query("شنيور", null).size());
        assertEquals(0, repository.query("مفيش", null).size());
    }

    @Test
    public void groupsHoldingsByPerson() {
        Item a = sample("شنيور", "أحمد", Item.STATUS_OUT);
        a.dateDue = 1700000000000L;
        repository.insert(a);
        repository.insert(sample("هيلتي", "أحمد", Item.STATUS_OUT));
        repository.insert(sample("قلم", "سارة", Item.STATUS_RETURNED));

        List<PersonGroup> people = repository.people(1700900000000L);
        // الشاشة بتعرض اللي معاهم حاجة دلوقتي بس
        assertEquals(1, people.size());
        PersonGroup first = people.get(0);
        assertEquals("أحمد", first.name);
        assertEquals(2, first.openItems.size());
        assertEquals(1, first.lateCount);
    }

    @Test
    public void deleteHidesTheRowAndKeepsATombstoneForSync() {
        Item item = sample("شاكوش", "أحمد", Item.STATUS_OUT);
        repository.insert(item);
        assertEquals(1, repository.delete(item.id));
        // مخفية من الشاشات والعدّ
        assertEquals(0, repository.count());
        assertEquals(0, repository.query(null, null).size());
        // بس الصف باقي كشاهد حذف عشان الحذف يتزامن
        Item tombstone = repository.find(item.id);
        assertNotNull(tombstone);
        assertTrue(tombstone.deleted);
    }

    @Test
    public void restoreAddsManyAtOnce() {
        List<Item> items = new java.util.ArrayList<>();
        items.add(sample("شنيور", "أحمد", Item.STATUS_OUT));
        items.add(sample("قلم", "سارة", Item.STATUS_RETURNED));
        items.add(sample("   ", "بدون اسم", Item.STATUS_OUT));

        assertEquals(2, repository.insertAll(items));
        assertEquals(2, repository.count());
    }
}
