package com.mans.maqtanyati.data;

import java.util.Calendar;
import java.util.UUID;

/** One lent belonging: what it is, who has it, where it came from, and whether it came back. */
public class Item {

    public static final String STATUS_OUT = "out";
    public static final String STATUS_RETURNED = "returned";
    public static final String STATUS_DAMAGED = "damaged";

    public static final String CAT_TOOLS = "tools";
    public static final String CAT_DEVICES = "devices";
    public static final String CAT_SUPPLIES = "supplies";
    public static final String CAT_OTHER = "other";

    public static final String PLACE_HOME = "home";
    public static final String PLACE_WORK = "work";
    public static final String PLACE_OTHER = "other";

    /** صاحب البيانات: "local" قبل تسجيل الدخول، أو uid الحساب بعد كده. */
    public static final String OWNER_LOCAL = "local";

    public long id = 0L;
    /** معرّف ثابت بين الأجهزة (بيتولد عند أول حفظ). */
    public String uuid = "";
    public String owner = OWNER_LOCAL;
    public String name = "";
    public String category = CAT_TOOLS;
    public String borrower = "";
    public String phone = "";
    public String place = PLACE_HOME;
    public String placeOther = "";
    public long dateOut = 0L;
    /** Null when no expected return date was set. */
    public Long dateDue = null;
    public String status = STATUS_OUT;
    public String note = "";
    /** When it came back, or when it was reported damaged. */
    public Long dateClosed = null;
    /** آخر تعديل (ملي ثانية). أساس حل التعارض بين الأجهزة. */
    public long updatedAt = 0L;
    /** محذوفة (شاهد حذف بيتزامن، مش بتظهر في الشاشات). */
    public boolean deleted = false;
    /** فيها تعديل لسه ما اترفعش للسحابة. */
    public boolean dirty = false;

    public boolean isOpen() {
        return STATUS_OUT.equals(status);
    }

    public boolean isReturned() {
        return STATUS_RETURNED.equals(status);
    }

    public boolean isDamaged() {
        return STATUS_DAMAGED.equals(status);
    }

    public boolean hasDue() {
        return dateDue != null && dateDue > 0L;
    }

    /** Still out and the expected return day has already passed. */
    public boolean isLate(long now) {
        return isOpen() && hasDue() && startOfDay(dateDue) < startOfDay(now);
    }

    /**
     * عدد الأيام المتأخرة محسوب بالتقويم (مش بقسمة الملي ثانية على 86400000)
     * عشان تغيير التوقيت الصيفي ما يقلّلش اليوم يوم.
     */
    public int daysLate(long now) {
        if (!isLate(now)) return 0;
        Calendar from = Calendar.getInstance();
        from.setTimeInMillis(startOfDay(dateDue));
        Calendar to = Calendar.getInstance();
        to.setTimeInMillis(startOfDay(now));
        int days = 0;
        while (days < 3650) {
            from.add(Calendar.DAY_OF_MONTH, 1);
            if (!from.before(to)) {
                days++;
                break;
            }
            days++;
        }
        return days;
    }

    public void markReturned(long when) {
        status = STATUS_RETURNED;
        dateClosed = when;
    }

    public void markDamaged(long when) {
        status = STATUS_DAMAGED;
        dateClosed = when;
    }

    public void reopen() {
        status = STATUS_OUT;
        dateClosed = null;
    }

    public void ensureUuid() {
        if (uuid == null || uuid.trim().isEmpty()) uuid = UUID.randomUUID().toString();
    }

    public Item copy() {
        Item other = new Item();
        other.id = id;
        other.uuid = uuid;
        other.owner = owner;
        other.name = name;
        other.category = category;
        other.borrower = borrower;
        other.phone = phone;
        other.place = place;
        other.placeOther = placeOther;
        other.dateOut = dateOut;
        other.dateDue = dateDue;
        other.status = status;
        other.note = note;
        other.dateClosed = dateClosed;
        other.updatedAt = updatedAt;
        other.deleted = deleted;
        other.dirty = dirty;
        return other;
    }

    public static long startOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Trimmed name, or an empty string. */
    public String cleanName() {
        return name == null ? "" : name.trim();
    }

    public String cleanBorrower() {
        return borrower == null ? "" : borrower.trim();
    }
}
