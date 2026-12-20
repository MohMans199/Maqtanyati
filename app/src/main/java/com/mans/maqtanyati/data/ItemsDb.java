package com.mans.maqtanyati.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.UUID;

public class ItemsDb extends SQLiteOpenHelper {

    public static final String DB_NAME = "maqtanyati.db";
    public static final int DB_VERSION = 2;

    public static final String TABLE = "items";
    public static final String COL_ID = "_id";
    public static final String COL_UUID = "uuid";
    public static final String COL_OWNER = "owner";
    public static final String COL_NAME = "name";
    public static final String COL_CATEGORY = "category";
    public static final String COL_BORROWER = "borrower";
    public static final String COL_PHONE = "phone";
    public static final String COL_PLACE = "place";
    public static final String COL_PLACE_OTHER = "place_other";
    public static final String COL_DATE_OUT = "date_out";
    public static final String COL_DATE_DUE = "date_due";
    public static final String COL_STATUS = "status";
    public static final String COL_NOTE = "note";
    public static final String COL_DATE_CLOSED = "date_closed";
    public static final String COL_CREATED = "created_at";
    public static final String COL_UPDATED = "updated_at";
    public static final String COL_DELETED = "deleted";
    public static final String COL_DIRTY = "dirty";

    public ItemsDb(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_UUID + " TEXT NOT NULL DEFAULT '', "
                + COL_OWNER + " TEXT NOT NULL DEFAULT '" + Item.OWNER_LOCAL + "', "
                + COL_NAME + " TEXT NOT NULL, "
                + COL_CATEGORY + " TEXT NOT NULL DEFAULT '" + Item.CAT_TOOLS + "', "
                + COL_BORROWER + " TEXT NOT NULL DEFAULT '', "
                + COL_PHONE + " TEXT NOT NULL DEFAULT '', "
                + COL_PLACE + " TEXT NOT NULL DEFAULT '" + Item.PLACE_HOME + "', "
                + COL_PLACE_OTHER + " TEXT NOT NULL DEFAULT '', "
                + COL_DATE_OUT + " INTEGER NOT NULL DEFAULT 0, "
                + COL_DATE_DUE + " INTEGER, "
                + COL_STATUS + " TEXT NOT NULL DEFAULT '" + Item.STATUS_OUT + "', "
                + COL_NOTE + " TEXT NOT NULL DEFAULT '', "
                + COL_DATE_CLOSED + " INTEGER, "
                + COL_CREATED + " INTEGER NOT NULL DEFAULT 0, "
                + COL_UPDATED + " INTEGER NOT NULL DEFAULT 0, "
                + COL_DELETED + " INTEGER NOT NULL DEFAULT 0, "
                + COL_DIRTY + " INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_items_status ON " + TABLE + "(" + COL_STATUS + ")");
        db.execSQL("CREATE INDEX idx_items_borrower ON " + TABLE + "(" + COL_BORROWER + ")");
        db.execSQL("CREATE UNIQUE INDEX idx_items_uuid ON " + TABLE + "(" + COL_UUID + ") WHERE " + COL_UUID + " <> ''");
        db.execSQL("CREATE INDEX idx_items_owner ON " + TABLE + "(" + COL_OWNER + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN " + COL_UUID + " TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN " + COL_OWNER + " TEXT NOT NULL DEFAULT '" + Item.OWNER_LOCAL + "'");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN " + COL_DELETED + " INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN " + COL_DIRTY + " INTEGER NOT NULL DEFAULT 0");
            // كل صف قديم بياخد معرّف ثابت عشان المزامنة
            Cursor c = db.rawQuery("SELECT " + COL_ID + " FROM " + TABLE, null);
            try {
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    db.execSQL("UPDATE " + TABLE + " SET " + COL_UUID + "=? WHERE " + COL_ID + "=?",
                            new Object[]{UUID.randomUUID().toString(), id});
                }
            } finally {
                c.close();
            }
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_items_uuid ON " + TABLE + "(" + COL_UUID + ") WHERE " + COL_UUID + " <> ''");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_items_owner ON " + TABLE + "(" + COL_OWNER + ")");
        }
    }
}
