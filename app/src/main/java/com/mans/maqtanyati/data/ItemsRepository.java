package com.mans.maqtanyati.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads and writes the belongings log. */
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

    public ItemsRepository(Context context) {
        this.helper = new ItemsDb(context);
    }

    private static ContentValues valuesOf(Item item) {
        ContentValues v = new ContentValues();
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
        v.put(ItemsDb.COL_UPDATED, System.currentTimeMillis());
        return v;
    }

    private static Item read(Cursor c) {
        Item item = new Item();
        item.id = c.getLong(c.getColumnIndexOrThrow(ItemsDb.COL_ID));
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
        return item;
    }

    public long insert(Item item) {
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues v = valuesOf(item);
        long now = System.currentTimeMillis();
        v.put(ItemsDb.COL_CREATED, now);
        long id = db.insertOrThrow(ItemsDb.TABLE, null, v);
        item.id = id;
        return id;
    }

    public int update(Item item) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(ItemsDb.TABLE, valuesOf(item), ItemsDb.COL_ID + "=?",
                new String[]{String.valueOf(item.id)});
    }

    public int delete(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(ItemsDb.TABLE, ItemsDb.COL_ID + "=?", new String[]{String.valueOf(id)});
    }

    public Item find(long id) {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.query(ItemsDb.TABLE, null, ItemsDb.COL_ID + "=?",
                new String[]{String.valueOf(id)}, null, null, null);
        try {
            return c.moveToFirst() ? read(c) : null;
        } finally {
            c.close();
        }
    }

    /**
     * @param text   free text matched against the name, the borrower and the place
     * @param status one of Item.STATUS_* or null for everything
     */
    public List<Item> query(String text, String status) {
        SQLiteDatabase db = helper.getReadableDatabase();
        StringBuilder where = new StringBuilder();
        List<String> args = new ArrayList<>();
        if (status != null && !status.isEmpty()) {
            where.append(ItemsDb.COL_STATUS).append("=?");
            args.add(status);
        }
        String needle = text == null ? "" : text.trim();
        if (!needle.isEmpty()) {
            if (where.length() > 0) where.append(" AND ");
            where.append("(").append(ItemsDb.COL_NAME).append(" LIKE ? OR ")
                    .append(ItemsDb.COL_BORROWER).append(" LIKE ? OR ")
                    .append(ItemsDb.COL_PLACE_OTHER).append(" LIKE ? OR ")
                    .append(ItemsDb.COL_NOTE).append(" LIKE ?)");
            String like = "%" + needle + "%";
            for (int i = 0; i < 4; i++) args.add(like);
        }
        String order = "CASE WHEN " + ItemsDb.COL_STATUS + "='" + Item.STATUS_OUT + "' THEN 0 ELSE 1 END, "
                + "CASE WHEN " + ItemsDb.COL_STATUS + "='" + Item.STATUS_OUT + "' THEN "
                + ItemsDb.COL_DATE_OUT + " ELSE " + ItemsDb.COL_DATE_CLOSED + " END DESC, "
                + ItemsDb.COL_ID + " DESC";
        Cursor c = db.query(ItemsDb.TABLE, null,
                where.length() == 0 ? null : where.toString(),
                args.isEmpty() ? null : args.toArray(new String[0]),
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
        List<PersonGroup> list = new ArrayList<>(groups.values());
        list.sort((a, b) -> {
            int byOpen = Integer.compare(b.openItems.size(), a.openItems.size());
            if (byOpen != 0) return byOpen;
            return a.name.compareTo(b.name);
        });
        return list;
    }

    public int count() {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + ItemsDb.TABLE, null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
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
                ContentValues v = valuesOf(item);
                v.put(ItemsDb.COL_CREATED, System.currentTimeMillis());
                db.insertOrThrow(ItemsDb.TABLE, null, v);
                added++;
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return added;
    }

    public void close() {
        helper.close();
    }
}
