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

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.List;

/** منطق الدمج بين التليفون والسحابة: الأحدث بيكسب، والحذف بيتزامن، والاستيراد ما يكررش. */
@RunWith(RobolectricTestRunner.class)
public class SyncMergeTest {

    private Context context;
    private ItemsRepository repo;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("maqtanyati.db");
        repo = new ItemsRepository(context, "uid-1");
    }

    @After
    public void tearDown() {
        repo.close();
    }

    private Item local(String name, String borrower) {
        Item item = new Item();
        item.name = name;
        item.borrower = borrower;
        item.dateOut = 1700000000000L;
        repo.insert(item);
        return item;
    }

    private Item remote(String uuid, String name, long updatedAt) {
        Item item = new Item();
        item.uuid = uuid;
        item.name = name;
        item.borrower = "أحمد";
        item.dateOut = 1700000000000L;
        item.status = Item.STATUS_OUT;
        item.updatedAt = updatedAt;
        return item;
    }

    @Test
    public void localWritesAreDirtyUntilMarkedClean() {
        Item item = local("شاكوش", "أحمد");
        assertTrue(item.dirty);
        assertEquals(1, repo.dirty().size());
        repo.markClean(item.uuid);
        assertEquals(0, repo.dirty().size());
    }

    @Test
    public void cloudRowWithNoLocalTwinIsInserted() {
        assertTrue(repo.upsertFromCloud(remote("uuid-remote-1", "هيلتي", 5000L)));
        assertEquals(1, repo.count());
        Item stored = repo.findByUuid("uuid-remote-1");
        assertNotNull(stored);
        assertEquals("هيلتي", stored.name);
        assertFalse("الصف الجاي من السحابة مش محتاج يترفع تاني", stored.dirty);
    }

    @Test
    public void newerCloudRowWins() {
        Item item = local("شاكوش", "أحمد");
        Item cloud = remote(item.uuid, "شاكوش كبير", item.updatedAt + 10000L);
        assertTrue(repo.upsertFromCloud(cloud));
        assertEquals("شاكوش كبير", repo.findByUuid(item.uuid).name);
    }

    @Test
    public void olderCloudRowIsIgnored() {
        Item item = local("شاكوش", "أحمد");
        Item cloud = remote(item.uuid, "اسم قديم", item.updatedAt - 10000L);
        assertFalse(repo.upsertFromCloud(cloud));
        assertEquals("شاكوش", repo.findByUuid(item.uuid).name);
    }

    @Test
    public void deleteTravelsAsATombstone() {
        Item item = local("قلم", "سارة");
        repo.delete(item.id);
        assertEquals(0, repo.query(null, null).size());

        Item tombstone = repo.find(item.uuid == null ? item.id : item.id);
        assertNotNull(tombstone);
        assertTrue(tombstone.deleted);

        // شاهد الحذف بيتزامن زي أي صف
        assertEquals(1, repo.dirty().size());
        repo.markClean(item.uuid);
        assertEquals(0, repo.dirty().size());
    }

    @Test
    public void cloudDeleteHidesTheRow() {
        Item item = local("قلم", "سارة");
        repo.markClean(item.uuid);
        Item cloud = remote(item.uuid, "قلم", item.updatedAt + 5000L);
        cloud.deleted = true;
        assertTrue(repo.upsertFromCloud(cloud));
        assertEquals(0, repo.query(null, null).size());
        assertEquals(0, repo.count());
    }

    @Test
    public void purgeRemovesOldCleanTombstonesOnly() {
        Item old = local("قديم", "أحمد");
        repo.delete(old.id);
        repo.markClean(old.uuid);

        Item fresh = local("جديد", "أحمد");
        repo.delete(fresh.id); // لسه dirty

        int removed = repo.purgeTombstones(System.currentTimeMillis() + 1000);
        assertEquals(1, removed);
        assertNull(repo.findByUuid(old.uuid));
        assertNotNull(repo.findByUuid(fresh.uuid));
    }

    @Test
    public void localRowsMoveToTheAccountOnFirstSignIn() {
        repo.close();
        ItemsRepository localRepo = new ItemsRepository(context, Item.OWNER_LOCAL);
        Item item = new Item();
        item.name = "شنيور";
        item.borrower = "محمود";
        localRepo.insert(item);
        localRepo.close();

        ItemsRepository accountRepo = new ItemsRepository(context, "uid-9");
        assertEquals(1, accountRepo.claimLocal("uid-9"));
        assertEquals(1, accountRepo.count());
        accountRepo.close();

        ItemsRepository backToLocal = new ItemsRepository(context, Item.OWNER_LOCAL);
        assertEquals(0, backToLocal.count());
        backToLocal.close();
        repo = new ItemsRepository(context, "uid-1");
    }

    @Test
    public void ownersNeverSeeEachOther() {
        local("شاكوش", "أحمد");
        ItemsRepository other = new ItemsRepository(context, "uid-2");
        try {
            assertEquals(0, other.count());
            assertEquals(0, other.query(null, null).size());
        } finally {
            other.close();
        }
        assertEquals(1, repo.count());
    }

    @Test
    public void importingTheSameFileTwiceDoesNotDuplicate() {
        List<Item> backup = new ArrayList<>();
        Item one = new Item();
        one.name = "شاكوش";
        one.borrower = "أحمد";
        one.dateOut = 1700000000000L;
        backup.add(one);

        assertEquals(1, repo.insertAll(backup));
        assertEquals(0, repo.insertAll(backup));
        assertEquals(1, repo.count());
    }

    @Test
    public void replaceAllWipesTheOwnerOnly() {
        local("قديمة", "أحمد");
        ItemsRepository other = new ItemsRepository(context, "uid-2");
        Item otherItem = new Item();
        otherItem.name = "بتاعة حد تاني";
        otherItem.borrower = "سارة";
        other.insert(otherItem);
        other.close();

        List<Item> replacement = new ArrayList<>();
        Item fresh = new Item();
        fresh.name = "الجديدة";
        fresh.borrower = "محمود";
        replacement.add(fresh);
        repo.replaceAll(replacement);

        assertEquals(1, repo.count());
        assertEquals("الجديدة", repo.query(null, null).get(0).name);

        ItemsRepository otherAgain = new ItemsRepository(context, "uid-2");
        try {
            assertEquals(1, otherAgain.count());
        } finally {
            otherAgain.close();
        }
    }

    @Test
    public void searchFindsByPlaceWord() {
        Item work = new Item();
        work.name = "هيلتي";
        work.borrower = "محمود";
        work.place = Item.PLACE_WORK;
        repo.insert(work);

        Item home = new Item();
        home.name = "شاكوش";
        home.borrower = "أحمد";
        home.place = Item.PLACE_HOME;
        repo.insert(home);

        assertEquals(1, repo.query("الشركة", null).size());
        assertEquals("هيلتي", repo.query("الشركة", null).get(0).name);
        assertEquals(1, repo.query("البيت", null).size());
    }
}
