package com.mans.maqtanyati.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class ItemsDb extends SQLiteOpenHelper {

    public static final String DB_NAME = "maqtanyati.db";
    public static final int DB_VERSION = 1;

    public static final String TABLE = "items";
    public static final String COL_ID = "_id";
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

    public ItemsDb(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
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
                + COL_UPDATED + " INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_items_status ON " + TABLE + "(" + COL_STATUS + ")");
        db.execSQL("CREATE INDEX idx_items_borrower ON " + TABLE + "(" + COL_BORROWER + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the first release; nothing to migrate yet.
    }
}
