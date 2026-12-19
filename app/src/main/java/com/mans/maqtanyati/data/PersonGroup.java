package com.mans.maqtanyati.data;

import java.util.ArrayList;
import java.util.List;

/** Everything one person is holding right now. */
public class PersonGroup {
    public final String name;
    public final List<Item> openItems = new ArrayList<>();
    public int returnedCount = 0;
    public int damagedCount = 0;
    public int lateCount = 0;

    public PersonGroup(String name) {
        this.name = name;
    }

    public int totalCount() {
        return openItems.size() + returnedCount + damagedCount;
    }
}
