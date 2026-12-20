package com.mans.maqtanyati.cloud;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import com.google.firebase.firestore.WriteBatch;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.util.Prefs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * مزامنة بسيطة وقابلة للتفسير:
 *  ١) بنجيب كل حاجة من السحابة (users/{uid}/maq) وندمجها محليًا، الأحدث في updatedAt بيكسب.
 *  ٢) بنرفع الصفوف اللي فيها تعديل محلي.
 * القاعدة: التليفون هو المصدر الأساسي، والسحابة مرآة. لو النت قطع، كل حاجة بتفضل محفوظة محليًا.
 */
public final class SyncManager {

    public static final class Result {
        public boolean ok;
        public int pushed;
        public int pulled;
        public String message = "";
    }

    public interface Callback {
        void done(Result result);
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean running = false;

    private SyncManager() {
    }

    public static boolean isRunning() {
        return running;
    }

    public static void sync(Context context, Callback cb) {
        final Context app = context.getApplicationContext();
        final String uid = Cloud.owner(app);
        if (Item.OWNER_LOCAL.equals(uid)) {
            Result r = new Result();
            r.ok = false;
            r.message = "مفيش حساب مسجل دخول";
            if (cb != null) cb.done(r);
            return;
        }
        if (running) {
            Result r = new Result();
            r.ok = false;
            r.message = "المزامنة شغالة";
            if (cb != null) cb.done(r);
            return;
        }
        running = true;
        WORKER.execute(() -> {
            Result result = new Result();
            ItemsRepository repo = new ItemsRepository(app, uid);
            try {
                FirebaseFirestore db = FirebaseFirestore.getInstance();
                CollectionReference col = db.collection("users").document(uid).collection("maq");

                // ١) سحب
                QuerySnapshot snapshot = Tasks.await(col.get(Source.SERVER), 30, TimeUnit.SECONDS);
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    Item remote = fromMap(doc.getId(), doc.getData());
                    if (remote == null) continue;
                    if (repo.upsertFromCloud(remote)) result.pulled++;
                }

                // ٢) رفع
                List<Item> dirty = repo.dirty();
                for (int i = 0; i < dirty.size(); i += 400) {
                    List<Item> chunk = dirty.subList(i, Math.min(i + 400, dirty.size()));
                    WriteBatch batch = db.batch();
                    for (Item item : chunk) {
                        batch.set(col.document(item.uuid), toMap(item));
                    }
                    Tasks.await(batch.commit(), 30, TimeUnit.SECONDS);
                    for (Item item : chunk) {
                        repo.markClean(item.uuid);
                        result.pushed++;
                    }
                }

                // ٣) تنظيف شواهد الحذف القديمة (٦٠ يوم)
                repo.purgeTombstones(System.currentTimeMillis() - 60L * 24 * 60 * 60 * 1000);
                result.ok = true;
                Prefs.setLastSync(app, System.currentTimeMillis(), "");
            } catch (Exception e) {
                result.ok = false;
                result.message = friendly(e);
                Prefs.setLastSync(app, Prefs.lastSync(app), result.message);
            } finally {
                repo.close();
                running = false;
            }
            final Result r = result;
            if (cb != null) MAIN.post(() -> cb.done(r));
        });
    }

    /** مزامنة صامتة بعد أي تعديل (من غير ما تزعّج المستخدم). */
    public static void syncQuietly(Context context) {
        if (!Cloud.available(context)) return;
        if (Item.OWNER_LOCAL.equals(Cloud.owner(context))) return;
        sync(context, null);
    }

    private static String friendly(Exception e) {
        String m = e == null ? "" : String.valueOf(e.getMessage());
        if (e instanceof java.util.concurrent.TimeoutException || m.contains("timeout") || m.contains("UNAVAILABLE")) {
            return "مفيش نت أو السيرفر مش رد. البيانات محفوظة على التليفون.";
        }
        if (m.contains("PERMISSION_DENIED")) {
            return "السيرفر رفض الوصول. راجع قواعد Firestore.";
        }
        if (m.contains("UNAUTHENTICATED")) {
            return "الحساب محتاج تسجيل دخول تاني.";
        }
        return "المزامنة مشتغلتش. جرّب تاني.";
    }

    private static Map<String, Object> toMap(Item item) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", item.name == null ? "" : item.name);
        m.put("category", item.category);
        m.put("borrower", item.borrower == null ? "" : item.borrower);
        m.put("phone", item.phone == null ? "" : item.phone);
        m.put("place", item.place);
        m.put("place_other", item.placeOther == null ? "" : item.placeOther);
        m.put("date_out", item.dateOut);
        m.put("date_due", item.dateDue == null ? null : item.dateDue);
        m.put("status", item.status);
        m.put("note", item.note == null ? "" : item.note);
        m.put("date_closed", item.dateClosed == null ? null : item.dateClosed);
        m.put("updated_at", item.updatedAt);
        m.put("deleted", item.deleted);
        return m;
    }

    private static Item fromMap(String uuid, Map<String, Object> m) {
        if (m == null) return null;
        Item item = new Item();
        item.uuid = uuid;
        item.name = str(m.get("name"));
        item.category = str(m.get("category"), Item.CAT_TOOLS);
        item.borrower = str(m.get("borrower"));
        item.phone = str(m.get("phone"));
        item.place = str(m.get("place"), Item.PLACE_HOME);
        item.placeOther = str(m.get("place_other"));
        item.dateOut = num(m.get("date_out"), 0L);
        Object due = m.get("date_due");
        item.dateDue = due == null ? null : num(due, 0L);
        item.status = str(m.get("status"), Item.STATUS_OUT);
        item.note = str(m.get("note"));
        Object closed = m.get("date_closed");
        item.dateClosed = closed == null ? null : num(closed, 0L);
        item.updatedAt = num(m.get("updated_at"), 0L);
        Object deleted = m.get("deleted");
        item.deleted = deleted instanceof Boolean && (Boolean) deleted;
        return item;
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static String str(Object o, String fallback) {
        String s = str(o);
        return s.isEmpty() ? fallback : s;
    }

    private static long num(Object o, long fallback) {
        if (o instanceof Number) return ((Number) o).longValue();
        if (o instanceof String) {
            try {
                return Long.parseLong(((String) o).trim());
            } catch (Exception ignored) {
            }
        }
        return fallback;
    }

    /** عدد الصفوف المستنية الرفع (للعرض في شاشة الحساب). */
    public static List<Item> pending(Context context) {
        ItemsRepository repo = new ItemsRepository(context, Cloud.owner(context));
        try {
            List<Item> out = new ArrayList<>(repo.dirty());
            return out;
        } finally {
            repo.close();
        }
    }
}
