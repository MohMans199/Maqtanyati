package com.mans.maqtanyati.util;

import android.content.Context;

import com.mans.maqtanyati.R;
import com.mans.maqtanyati.data.Item;

/** Turns the stored codes into the Arabic words people read. */
public final class Labels {

    private Labels() {
    }

    public static String status(Context context, String status) {
        if (Item.STATUS_RETURNED.equals(status)) return context.getString(R.string.status_returned);
        if (Item.STATUS_DAMAGED.equals(status)) return context.getString(R.string.status_damaged);
        return context.getString(R.string.status_out);
    }

    public static String category(Context context, String category) {
        if (Item.CAT_DEVICES.equals(category)) return context.getString(R.string.cat_devices);
        if (Item.CAT_SUPPLIES.equals(category)) return context.getString(R.string.cat_supplies);
        if (Item.CAT_OTHER.equals(category)) return context.getString(R.string.cat_other);
        return context.getString(R.string.cat_tools);
    }

    public static String place(Context context, Item item) {
        if (Item.PLACE_WORK.equals(item.place)) return context.getString(R.string.place_work);
        if (Item.PLACE_OTHER.equals(item.place)) {
            String other = item.placeOther == null ? "" : item.placeOther.trim();
            return other.isEmpty() ? context.getString(R.string.place_other) : other;
        }
        return context.getString(R.string.place_home);
    }
}
