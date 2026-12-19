package com.mans.maqtanyati;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.util.Backup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class BackupTest {

    @Test
    public void roundTripsEveryField() throws Exception {
        Item item = new Item();
        item.name = "هيلتي";
        item.category = Item.CAT_DEVICES;
        item.borrower = "أحمد";
        item.phone = "01000000000";
        item.place = Item.PLACE_WORK;
        item.placeOther = "";
        item.dateOut = 1700000000000L;
        item.dateDue = 1700500000000L;
        item.note = "بيرجع الجمعة";
        item.markReturned(1700600000000L);

        List<Item> items = new ArrayList<>();
        items.add(item);

        String json = Backup.toJson(items);
        List<Item> back = Backup.fromJson(json);

        assertEquals(1, back.size());
        Item copy = back.get(0);
        assertEquals("هيلتي", copy.name);
        assertEquals(Item.CAT_DEVICES, copy.category);
        assertEquals("أحمد", copy.borrower);
        assertEquals(Item.PLACE_WORK, copy.place);
        assertEquals(1700000000000L, copy.dateOut);
        assertEquals(Long.valueOf(1700500000000L), copy.dateDue);
        assertEquals(Item.STATUS_RETURNED, copy.status);
        assertEquals(Long.valueOf(1700600000000L), copy.dateClosed);
        assertEquals("بيرجع الجمعة", copy.note);
    }

    @Test
    public void keepsMissingDueDateEmpty() throws Exception {
        Item item = new Item();
        item.name = "شاكوش";
        item.borrower = "محمود";
        item.dateOut = 1700000000000L;

        List<Item> items = new ArrayList<>();
        items.add(item);

        List<Item> back = Backup.fromJson(Backup.toJson(items));
        assertEquals(1, back.size());
        assertNull(back.get(0).dateDue);
        assertTrue(back.get(0).isOpen());
    }

    @Test
    public void skipsRowsWithoutName() throws Exception {
        String json = "{\"app\":\"maqtanyati\",\"items\":[{\"name\":\"  \"},{\"name\":\"قلم\",\"borrower\":\"سارة\"}]}";
        List<Item> back = Backup.fromJson(json);
        assertEquals(1, back.size());
        assertEquals("قلم", back.get(0).name);
    }
}
