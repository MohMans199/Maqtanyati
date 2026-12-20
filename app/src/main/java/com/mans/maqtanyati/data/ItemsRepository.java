package com.mans.maqtanyati.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads and writes the belongings log for one owner (a signed-in account, or "local"). */
public class ItemsRepository {

    public static class Stats {
        public int out = 0;
        public int returned = 0;
        public int damaged = 0;
        public int late = 0;

        public int total() {
            return out + returned + damaged;
        }
    }

    private final ItemsDb helper;
    private final String owner;

    public ItemsRepository(Context context) {
        this(context, Item.OWNER_LOCAL);
    }

    public ItemsRepository(Context context, String owner) {
        this.helper = new ItemsDb(context);
        this.owner = owner == null || owner.trim().isEmpty() ? Item.OWNER_LOCAL : owner.trim();
    }

    public String owner() {
        return owner;
    }

    private ContentValues valuesOf(Item item) {
        ContentValues v = new ContentValues();
        item.ensureUuid();
        v.put(ItemsDb.COL_UUID, item.uuid);
        v.put(ItemsDb.COL_OWNER, owner);
        v.put(ItemsDb.COL_NAME, item.cleanName());
        v.put(ItemsDb.COL_CATEGORY, item.category);
        v.put(ItemsDb.COL_BORROWER, item.cleanBorrower());
        v.put(ItemsDb.COL_PHONE, item.phone == null ? "" : item.phone.trim());
        v.put(ItemsDb.COL_PLACE, item.place);
        v.put(ItemsDb.COL_PLACE_OTHER, item.placeOther == null ? "" : item.placeOther.trim());
        v.put(ItemsDb.COL_DATE_OUT, item.dateOut);
        if (item.dateDue == null || item.dateDue <= 0L) {
            v.putNull(ItemsDb.COL_DATE_DUE);
        } else {
            v.put(ItemsDb.COL_DATE_DUE, item.dateDue);
        }
        v.put(ItemsDb.COL_STATUS, item.status);
        v.put(ItemsDb.COL_NOTE, item.note == null ? "" : item.note.trim());
        if (item.dateClosed == null) {
            v.putNull(ItemsDb.COL_DATE_CLOSED);
        } else {
            v.put(ItemsDb.COL_DATE_CLOSED, item.dateClosed);
        }
        v.put(ItemsDb.COL_UPDATED, item.updatedAt);
        v.put(ItemsDb.COL_DELETED, item.deleted ? 1 : 0);
        v.put(ItemsDb.COL_DIRTY, item.dirty ? 1 : 0);
        return v;
    }

    private static Item read(Cursor c) {
        Item item = new Item();
        item.id = c.getLong(c.getColumnIndexOrThrow(ItemsDb.COL_ID));
        item.uuid = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_UUID));
        item.owner = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_OWNER));
        item.name = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_NAME));
        item.category = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_CATEGORY));
        item.borrower = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_BORROWER));
        item.phone = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_PHONE));
        item.place = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_PLACE));
        item.placeOther = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_PLACE_OTHER));
        item.dateOut = c.getLong(c.getColumnIndexOrThrow(ItemsDb.COL_DATE_OUT));
        int dueIdx = c.getColumnIndexOrThrow(ItemsDb.COL_DATE_DUE);
        item.dateDue = c.isNull(dueIdx) ? null : c.getLong(dueIdx);
        item.status = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_STATUS));
        item.note = c.getString(c.getColumnIndexOrThrow(ItemsDb.COL_NOTE));
        int closedIdx = c.getColumnIndexOrThrow(ItemsDb.COL_DATE_CLOSED);
        item.dateClosed = c.isNull(closedIdx) ? null : c.getLong(closedIdx);
        item.updatedAt = c.getLong(c.getColumnIndexOrThrow(ItemsDb.COL_UPDATED));
        item.deleted = c.getInt(c.getColumnIndexOrThrow(ItemsDb.COL_DELETED)) != 0;
        item.dirty = c.getInt(c.getColumnIndexOrThrow(ItemsDb.COL_DIRTY)) != 0;
        return item;
    }

    public long insert(Item item) {
        SQLiteDatabase db = helper.getWritableDatabase();
        item.ensureUuid();
        item.owner = owner;
        item.deleted = false;
        item.dirty = true;
        item.updatedAt = System.currentTimeMillis();
        ContentValues v = valuesOf(item);
        v.put(ItemsDb.COL_CREATED, System.currentTimeMillis());
        long id = db.insertOrThrow(ItemsDb.TABLE, null, v);
        item.id = id;
        return id;
    }

    public int update(Item item) {
        SQLiteDatabase db = helper.getWritableDatabase();
        item.ensureUuid();
        item.dirty = true;
        item.updatedAt = System.currentTimeMillis();
        return db.update(ItemsDb.TABLE, valuesOf(item),
                ItemsDb.COL_ID + "=? AND " + ItemsDb.COL_OWNER + "=?",
                new String[]{String.valueOf(item.id), owner});
    }

    /** حذف ناعم: الصف بيفضل كشاهد حذف عشان الحذف يتزامن مع الأجهزة التانية. */
    public int delete(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(ItemsDb.COL_DELETED, 1);
        v.put(ItemsDb.COL_DIRTY, 1);
        v.put(ItemsDb.COL_UPDATED, System.currentTimeMillis());
        return db.update(ItemsDb.TABLE, v,
                ItemsDb.COL_ID + "=? AND " + ItemsDb.COL_OWNER + "=?",
                new String[]{String.valueOf(id), owner});
    }

    public Item find(long id) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(ItemsDb.TABLE, null,
                ItemsDb.COL_ID + "=? AND " + ItemsDb.COL_OWNER + "=?",
                new String[]{String.valueOf(id), owner}, null, null, null);
        try {
            return c.moveToFirst() ? read(c) : null;
        } catch (Exception e) {
            return null;
        } finally {
            c.close();
        }
    }

    public Item findByUuid(String uuid) {
        if (uuid == null || uuid.isEmpty()) return null;
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(ItemsDb.TABLE, null,
                ItemsDb.COL_UUID + "=? AND " + ItemsDb.COL_OWNER + "=?",
                new String[]{uuid, owner}, null, null, null);
        try {
            return c.moveToFirst() ? read(c) : null;
        } finally {
            c.close();
        }
    }

    /**
     * @param text   free text matched against the name, the borrower, the place and the note
     * @param status one of Item.STATUS_* or null for everything
     */
    public List<Item> query(String text, String status) {
        SQLiteDatabase db = helper.getReadableDatabase();
        StringBuilder where = new StringBuilder(ItemsDb.COL_OWNER + "=? AND " + ItemsDb.COL_DELETED + "=0");
        List<String> args = new ArrayList<>();
        args.add(owner);
        if (status != null && !status.isEmpty()) {
            where.append(" AND ").append(ItemsDb.COL_STATUS).append("=?");
            args.add(status);
        }
        String needle = text == null ? "" : text.trim();
        if (!needle.isEmpty()) {
            List<String> ors = new ArrayList<>();
            String like = "%" + needle + "%";
            ors.add(ItemsDb.COL_NAME + " LIKE ?");
            ors.add(ItemsDb.COL_BORROWER + " LIKE ?");
            ors.add(ItemsDb.COL_PLACE_OTHER + " LIKE ?");
            ors.add(ItemsDb.COL_NOTE + " LIKE ?");
            for (int i = 0; i < 4; i++) args.add(like);
            // البحث بكلمة المكان نفسها: «البيت» / «الشركة» / «مكان تاني»
            if ("البيت".contains(needle)) {
                ors.add(ItemsDb.COL_PLACE + "=?");
                args.add(Item.PLACE_HOME);
            }
            if ("الشركة".contains(needle) || "العمل".contains(needle)) {
                ors.add(ItemsDb.COL_PLACE + "=?");
                args.add(Item.PLACE_WORK);
            }
            if ("مكان تاني".contains(needle)) {
                ors.add(ItemsDb.COL_PLACE + "=?");
                args.add(Item.PLACE_OTHER);
            }
            where.append(" AND (").append(String.join(" OR ", ors)).append(")");
        }
        String order = "CASE WHEN " + ItemsDb.COL_STATUS + "='" + Item.STATUS_OUT + "' THEN 0 ELSE 1 END, "
                + "CASE WHEN " + ItemsDb.COL_STATUS + "='" + Item.STATUS_OUT + "' THEN "
                + ItemsDb.COL_DATE_OUT + " ELSE " + ItemsDb.COL_DATE_CLOSED + " END DESC, "
                + ItemsDb.COL_ID + " DESC";
        Cursor c = db.query(ItemsDb.TABLE, null, where.toString(), args.toArray(new String[0]),
                null, null, order);
        List<Item> out = new ArrayList<>();
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public Stats stats(long now) {
        Stats stats = new Stats();
        for (Item item : query(null, null)) {
            if (item.isOpen()) {
                stats.out++;
                if (item.isLate(now)) stats.late++;
            } else if (item.isReturned()) {
                stats.returned++;
            } else if (item.isDamaged()) {
                stats.damaged++;
            }
        }
        return stats;
    }

    /** People who hold something now, most holdings first. */
    public List<PersonGroup> people(long now) {
        Map<String, PersonGroup> groups = new LinkedHashMap<>();
        for (Item item : query(null, null)) {
            String name = item.cleanBorrower();
            if (name.isEmpty()) name = "—";
            PersonGroup group = groups.get(name);
            if (group == null) {
                group = new PersonGroup(name);
                groups.put(name, group);
            }
            if (item.isOpen()) {
                group.openItems.add(item);
                if (item.isLate(now)) group.lateCount++;
            } else if (item.isReturned()) {
                group.returnedCount++;
            } else if (item.isDamaged()) {
                group.damagedCount++;
            }
        }
        List<PersonGroup> list = new ArrayList<>();
        for (PersonGroup g : groups.values()) {
            if (!g.openItems.isEmpty()) list.add(g);
        }
        list.sort((a, b) -> {
            int byLate = Integer.compare(b.lateCount, a.lateCount);
            if (byLate != 0) return byLate;
            int byOpen = Integer.compare(b.openItems.size(), a.openItems.size());
            if (byOpen != 0) return byOpen;
            return a.name.compareTo(b.name);
        });
        return list;
    }

    /** كل صفوف صاحب البيانات، بما فيها المحذوف (للمزامنة). */
    public List<Item> all(boolean includeDeleted) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String where = ItemsDb.COL_OWNER + "=?" + (includeDeleted ? "" : " AND " + ItemsDb.COL_DELETED + "=0");
        Cursor c = db.query(ItemsDb.TABLE, null, where, new String[]{owner}, null, null,
                ItemsDb.COL_UPDATED + " ASC");
        List<Item> out = new ArrayList<>();
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    /** الصفوف اللي فيها تعديل محلي لسه ما اترفعش. */
    public List<Item> dirty() {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(ItemsDb.TABLE, null,
                ItemsDb.COL_OWNER + "=? AND " + ItemsDb.COL_DIRTY + "=1",
                new String[]{owner}, null, null, ItemsDb.COL_UPDATED + " ASC");
        List<Item> out = new ArrayList<>();
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public void markClean(String uuid) {
        if (uuid == null || uuid.isEmpty()) return;
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(ItemsDb.COL_DIRTY, 0);
        db.update(ItemsDb.TABLE, v,
                ItemsDb.COL_UUID + "=? AND " + ItemsDb.COL_OWNER + "=? AND " + ItemsDb.COL_UPDATED + "<=?",
                new String[]{uuid, owner, String.valueOf(System.currentTimeMillis())});
    }

    /**
     * دمج صف جاي من السحابة. القاعدة: الأحدث في updatedAt بيكسب.
     * @return true لو الداتا المحلية اتغيرت
     */
    public boolean upsertFromCloud(Item remote) {
        if (remote == null) return false;
        remote.ensureUuid();
        Item local = findByUuid(remote.uuid);
        SQLiteDatabase db = helper.getWritableDatabase();
        if (local == null) {
            Item copy = remote.copy();
            copy.owner = owner;
            copy.dirty = false;
            ContentValues v = valuesOf(copy);
            v.put(ItemsDb.COL_CREATED, copy.updatedAt > 0 ? copy.updatedAt : System.currentTimeMillis());
            db.insertWithOnConflict(ItemsDb.TABLE, null, v, SQLiteDatabase.CONFLICT_IGNORE);
            return true;
        }
        if (remote.updatedAt <= local.updatedAt) return false;
        Item merged = remote.copy();
        merged.owner = owner;
        merged.id = local.id;
        merged.dirty = false;
        db.update(ItemsDb.TABLE, valuesOf(merged), ItemsDb.COL_ID + "=?", new String[]{String.valueOf(local.id)});
        return true;
    }

    /** أول تسجيل دخول: صفوف «local» تتنقل لحساب المستخدم. */
    public int claimLocal(String uid) {
        if (uid == null || uid.trim().isEmpty()) return 0;
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put(ItemsDb.COL_OWNER, uid.trim());
        v.put(ItemsDb.COL_DIRTY, 1);
        return db.update(ItemsDb.TABLE, v,
                ItemsDb.COL_OWNER + "=? AND " + ItemsDb.COL_DELETED + "=0",
                new String[]{Item.OWNER_LOCAL});
    }

    /** مسح شواهد الحذف القديمة اللي اترفعت خلاص. */
    public int purgeTombstones(long olderThan) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(ItemsDb.TABLE,
                ItemsDb.COL_OWNER + "=? AND " + ItemsDb.COL_DELETED + "=1 AND " + ItemsDb.COL_DIRTY + "=0 AND "
                        + ItemsDb.COL_UPDATED + "<?",
                new String[]{owner, String.valueOf(olderThan)});
    }

    public int count() {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + ItemsDb.TABLE + " WHERE "
                + ItemsDb.COL_OWNER + "=? AND " + ItemsDb.COL_DELETED + "=0", new String[]{owner});
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public int countLocal() {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + ItemsDb.TABLE + " WHERE "
                + ItemsDb.COL_OWNER + "=? AND " + ItemsDb.COL_DELETED + "=0", new String[]{Item.OWNER_LOCAL});
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    /** موجودة قبل كده بنفس الاسم والشخص والتاريخ؟ (عشان الاستيراد ما يكررش) */
    private boolean looksLikeExisting(Item item) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(ItemsDb.TABLE, new String[]{ItemsDb.COL_ID},
                ItemsDb.COL_OWNER + "=? AND " + ItemsDb.COL_DELETED + "=0 AND "
                        + ItemsDb.COL_NAME + "=? AND " + ItemsDb.COL_BORROWER + "=? AND "
                        + ItemsDb.COL_DATE_OUT + "=?",
                new String[]{owner, item.cleanName(), item.cleanBorrower(), String.valueOf(item.dateOut)},
                null, null, null, "1");
        try {
            return c.moveToFirst();
        } finally {
            c.close();
        }
    }

    /** Adds many items at once (restoring a backup). */
    public int insertAll(List<Item> items) {
        int added = 0;
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            for (Item item : items) {
                if (item.cleanName().isEmpty()) continue;
                if (looksLikeExisting(item)) continue;
                item.ensureUuid();
                item.owner = owner;
                item.dirty = true;
                if (item.updatedAt <= 0) item.updatedAt = System.currentTimeMillis();
                ContentValues v = valuesOf(item);
                v.put(ItemsDb.COL_CREATED, System.currentTimeMillis());
                db.insertWithOnConflict(ItemsDb.TABLE, null, v, SQLiteDatabase.CONFLICT_IGNORE);
                added++;
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return added;
    }

    /** استبدال كامل لبيانات صاحب الحساب (استيراد «استبدال الكل»). */
    public void replaceAll(List<Item> items) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(ItemsDb.TABLE, ItemsDb.COL_OWNER + "=?", new String[]{owner});
            for (Item item : items) {
                if (item.cleanName().isEmpty()) continue;
                item.ensureUuid();
                item.owner = owner;
                item.dirty = true;
                if (item.updatedAt <= 0) item.updatedAt = System.currentTimeMillis();
                ContentValues v = valuesOf(item);
                v.put(ItemsDb.COL_CREATED, System.currentTimeMillis());
                db.insertWithOnConflict(ItemsDb.TABLE, null, v, SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void close() {
        helper.close();
    }
}
