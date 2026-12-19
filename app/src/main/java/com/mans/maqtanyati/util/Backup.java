package com.mans.maqtanyati.util;

import android.content.Context;
import android.net.Uri;

import com.mans.maqtanyati.data.Item;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Saves the whole log as one JSON file, and reads it back. */
public final class Backup {

    public static final String APP = "maqtanyati";
    public static final int FORMAT = 1;

    private Backup() {
    }

    public static String toJson(List<Item> items) {
        JSONObject root = new JSONObject();
        try {
            root.put("app", APP);
            root.put("format", FORMAT);
            root.put("exported_at", System.currentTimeMillis());
            JSONArray array = new JSONArray();
            for (Item item : items) {
                JSONObject o = new JSONObject();
                o.put("name", item.name);
                o.put("category", item.category);
                o.put("borrower", item.borrower);
                o.put("phone", item.phone);
                o.put("place", item.place);
                o.put("place_other", item.placeOther);
                o.put("date_out", item.dateOut);
                if (item.dateDue != null) o.put("date_due", item.dateDue.longValue());
                o.put("status", item.status);
                o.put("note", item.note);
                if (item.dateClosed != null) o.put("date_closed", item.dateClosed.longValue());
                array.put(o);
            }
            root.put("items", array);
        } catch (JSONException e) {
            throw new IllegalStateException("could not build the backup", e);
        }
        return root.toString();
    }

    public static List<Item> fromJson(String text) throws JSONException {
        JSONObject root = new JSONObject(text);
        JSONArray array = root.optJSONArray("items");
        List<Item> items = new ArrayList<>();
        if (array == null) return items;
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) continue;
            Item item = new Item();
            item.name = o.optString("name", "").trim();
            if (item.name.isEmpty()) continue;
            item.category = o.optString("category", Item.CAT_TOOLS);
            item.borrower = o.optString("borrower", "").trim();
            item.phone = o.optString("phone", "").trim();
            item.place = o.optString("place", Item.PLACE_HOME);
            item.placeOther = o.optString("place_other", "").trim();
            item.dateOut = o.optLong("date_out", System.currentTimeMillis());
            if (o.has("date_due") && !o.isNull("date_due")) item.dateDue = o.optLong("date_due");
            item.status = o.optString("status", Item.STATUS_OUT);
            item.note = o.optString("note", "").trim();
            if (o.has("date_closed") && !o.isNull("date_closed")) item.dateClosed = o.optLong("date_closed");
            items.add(item);
        }
        return items;
    }

    public static void write(Context context, Uri uri, String json) throws IOException {
        OutputStream out = context.getContentResolver().openOutputStream(uri, "wt");
        if (out == null) throw new IOException("no stream for " + uri);
        try {
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.flush();
        } finally {
            out.close();
        }
    }

    public static String read(Context context, Uri uri) throws IOException {
        InputStream in = context.getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("no stream for " + uri);
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = in.read(chunk)) > 0) buffer.write(chunk, 0, read);
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }
}
