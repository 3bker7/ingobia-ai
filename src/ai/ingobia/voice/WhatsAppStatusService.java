package ai.ingobia.voice;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;

/**
 * Drives WhatsApp's own screens to post a text status, because WhatsApp has no public way to post
 * one from outside the app. Each tick reads whatever screen is showing and does the one thing that
 * screen allows, instead of walking a fixed script, because the labels differ between versions.
 */
public class WhatsAppStatusService extends AccessibilityService {

    public interface Callback {
        void onStep(String message);
        void onDone(boolean ok, String message);
    }

    private static WhatsAppStatusService live;
    private final Handler handler = new Handler(Looper.getMainLooper());
    /** One step at a time, in order: a step that takes longer than the gap must not overlap the next. */
    private final java.util.concurrent.ExecutorService worker =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private long deadline;
    private String body = "";
    private Callback callback;
    private boolean running;
    private boolean launched;
    private boolean typed;
    /** Set only after we walked into the status flow ourselves: nothing is typed before that. */
    private boolean entered;
    /** How many times we tried to leave a conversation and find the status flow ourselves. */
    private int navigated;
    private boolean sent;
    private boolean busy;
    private long sentAt;
    private volatile String lastNote = "";

    public static boolean ready() { return live != null; }

    public static WhatsAppStatusService instance() { return live; }

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        live = this;
    }

    @Override public void onDestroy() {
        if (live == this) live = null;
        running = false;
        handler.removeCallbacksAndMessages(null);
        try { worker.shutdownNow(); } catch (Throwable ignored) { }
        super.onDestroy();
    }

    @Override public void onInterrupt() { }

    @Override public void onAccessibilityEvent(android.view.accessibility.AccessibilityEvent event) { }

    /** True when the service is alive, so a send can be automated instead of only prefilled. */
    public static boolean alive() { return live != null; }

    private boolean messageMode;
    private long typedAt;
    private String chatNumber = "";

    /**
     * Opens the chat with one contact and presses send, then checks the box is empty as proof the message
     * left. The confirmation screen already happened; nothing here decides who to message.
     */
    public void sendMessage(String number, String text, Callback cb) {
        body = text == null ? "" : text;
        chatNumber = number == null ? "" : number;
        callback = cb;
        messageMode = true;
        running = true;
        busy = false;
        typed = false;
        sent = false;
        sentAt = 0;
        typedAt = 0;
        lastNote = "";
        deadline = System.currentTimeMillis() + 30000L;
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 400);
    }

    public void postStatus(String text, Callback cb) {
        messageMode = false;
        body = text == null ? "" : text;
        callback = cb;
        running = true;
        busy = false;
        launched = false;
        typed = false;
        entered = false;
        navigated = 0;
        sent = false;
        sentAt = 0;
        lastNote = "";
        deadline = System.currentTimeMillis() + 25000L;
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 400);
    }

    public void cancel() {
        running = false;
        busy = false;
        handler.removeCallbacks(tick);
        callback = null;
    }

    /**
     * One step, then the next one is scheduled only after it has finished. Reading WhatsApp's screen
     * tree can take longer than the gap between steps, and overlapping steps fought each other.
     */
    private final Runnable tick = new Runnable() {
        public void run() {
            if (!running || busy) return;
            busy = true;
            if (messageMode) { stepMessage(); return; }
            worker.execute(new Runnable() {
                public void run() {
                    boolean advanced;
                    try {
                        advanced = step();
                    } catch (Throwable t) {
                        advanced = false;
                    }
                    final boolean adv = advanced;
                    handler.post(new Runnable() {
                        public void run() {
                            busy = false;
                            if (!running) return;
                            if (adv) deadline = System.currentTimeMillis() + 12000L;
                            if (System.currentTimeMillis() > deadline) {
                                finish(false, failReason());
                                return;
                            }
                            handler.postDelayed(tick, 800);
                        }
                    });
                }
            });
        }
    };

    private void finish(final boolean ok, final String msg) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            handler.post(new Runnable() { public void run() { finish(ok, msg); } });
            return;
        }
        running = false;
        handler.removeCallbacks(tick);
        Callback cb = callback;
        callback = null;
        if (cb != null) cb.onDone(ok, msg);
    }

    private void note(String s) {
        lastNote = s;
        Callback cb = callback;
        if (cb != null) cb.onStep(s);
    }

    /** Reads the current screen and does the one useful thing on it. */
    /** The message flow: open the chat, type into the chat box only, press send, then prove it left. */
    private void stepMessage() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) { busy = false; handler.postDelayed(tick, 500); return; }
            // per-step verification: the expected package, the expected screen, and a field that belongs to it
            String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
            if (!pkg.startsWith("com.whatsapp")) {
                if (!launched) {
                    launched = true;
                    if (chatNumber.length() > 0) Wa.openChat(this, chatNumber, "");
                    note("فتحت واتساب");
                }
                busy = false;
                handler.postDelayed(tick, 700);
                return;
            }
            if (!launched) {
                launched = true;
                if (chatNumber.length() > 0) Wa.openChat(this, chatNumber, "");
                busy = false;
                handler.postDelayed(tick, 900);
                return;
            }
            AccessibilityNodeInfo field = findEditText(root);
            if (sent) {
                if (field == null || field.getText() == null || String.valueOf(field.getText()).trim().length() == 0) {
                    finish(true, "SENT");
                    return;
                }
                if (System.currentTimeMillis() - sentAt > 6000L) {
                    finish(false, "TYPED");
                    return;
                }
                busy = false;
                handler.postDelayed(tick, 500);
                return;
            }
            if (field != null && !typed) {
                // a message is only ever typed into a chat box; any other box is the wrong screen
                String hint = "";
                try {
                    if (field.getHintText() != null) hint = String.valueOf(field.getHintText());
                    if (hint.length() == 0 && field.getContentDescription() != null) {
                        hint = String.valueOf(field.getContentDescription());
                    }
                } catch (Throwable ignored) { }
                String low = hint.toLowerCase();
                boolean chatBox = hint.contains("رسالة") || low.contains("message") || low.contains("type a message");
                if (!chatBox) {
                    finish(false, "دي مش شاشة شات — مفيش حاجة اتبعتت");
                    return;
                }
                if (setText(field, body)) { typed = true; note("كتبت الرسالة"); }
                busy = false;
                handler.postDelayed(tick, 600);
                return;
            }
            if (field != null && typed) {
                if (typedAt == 0) typedAt = System.currentTimeMillis();
                AccessibilityNodeInfo send = find(root,
                        new String[]{"إرسال", "Send"}, new String[]{"إرسال", "Send"},
                        new String[]{"send"}, null);
                if (send != null && click(send)) {
                    sent = true;
                    sentAt = System.currentTimeMillis();
                    note("دست إرسال");
                } else if (System.currentTimeMillis() - typedAt > 6000L) {
                    finish(false, "NOBUTTON");
                    return;
                }
                busy = false;
                handler.postDelayed(tick, 600);
                return;
            }
            if (typed) { finish(false, "TYPED"); return; }
            busy = false;
            handler.postDelayed(tick, 500);
        } catch (Throwable t) {
            finish(false, "TYPED");
        }
    }

    private boolean step() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
        if (!pkg.startsWith("com.whatsapp")) {
            if (!launched) {
                launched = true;
                launchWhatsApp();
                note("فتحت واتساب");
            }
            return false;
        }

        if (sent) {
            AccessibilityNodeInfo still = findEditText(root);
            if (still == null) {
                finish(true, "الحالة اتنشرت على واتساب");
                return true;
            }
            if (System.currentTimeMillis() - sentAt > 6000L) {
                finish(false, "كتبت النص بس مش لاقي زر الإرسال — دوس إرسال بنفسك");
                return false;
            }
            return false;
        }

        AccessibilityNodeInfo field = findEditText(root);
        if (field != null) {
            // a status is only ever typed into the status composer. A chat that happened to be open is
            // the wrong place, so if we did not walk in through the status steps we stop and say so.
            // a chat box carries its own hint or description, not the typed text, so read those
            String hint = "";
            try {
                if (field.getHintText() != null) hint = String.valueOf(field.getHintText());
                if (hint.length() == 0 && field.getContentDescription() != null) {
                    hint = String.valueOf(field.getContentDescription());
                }
            } catch (Throwable ignored) { }
            String low = hint.toLowerCase();
            boolean chatBox = hint.contains("رسالة") || low.contains("message") || low.contains("type a message");
            if (!entered) {
                // leaving the conversation first is the whole point: refuse only when that fails too
                if (navigated < 2) {
                    navigated++;
                    note("شفت خانة شات — بخرج منها وبجيب الحالة");
                    if (chatBox) performGlobalAction(GLOBAL_ACTION_BACK);
                    return true;      // next tick looks again, now from a different screen
                }
                finish(false, "مش لاقي شاشة الحالة — افتح واتساب وجرب تاني، مفيش حاجة اتنشرت");
                return false;
            }
            if (chatBox) {
                finish(false, "دي شاشة شات مش حالة — مفيش حاجة اتنشرت");
                return false;
            }
            if (!typed) {
                if (setText(field, body)) {
                    typed = true;
                    note("كتبت النص");
                    return true;
                }
                return false;
            }
            AccessibilityNodeInfo send = find(root,
                    new String[]{"إرسال", "Send", "نشر", "Post"},
                    new String[]{"إرسال", "Send", "نشر", "Post"},
                    new String[]{"send", "post"}, null);
            if (send != null && click(send)) {
                sent = true;
                sentAt = System.currentTimeMillis();
                note("دست إرسال");
                return true;
            }
            return false;
        }

        AccessibilityNodeInfo textEntry = find(root,
                new String[]{"نص", "Text", "اكتب", "كتابة"},
                new String[]{"نص", "Text", "اكتب نص", "Text status"},
                new String[]{"text_status", "status_text", "text_btn"}, null);
        if (textEntry != null && click(textEntry)) {
            entered = true;          // we are inside the status flow now, and only now
            note("اخترت حالة نصية");
            return true;
        }

        AccessibilityNodeInfo add = find(root,
                new String[]{"إضافة إلى الحالة", "إضافة حالة", "حالة جديدة", "أضف حالة", "حالتي", "Add to status", "New status", "My status", "Add status"},
                new String[]{"إضافة إلى الحالة", "إضافة حالة", "حالة جديدة", "أضف حالة", "حالتي", "Add to status", "New status", "My status", "Add status", "حالة"},
                new String[]{"pencil", "add_status", "status_fab", "status_button", "camera", "my_status", "status_fab_button"}, null);
        if (add != null && click(add)) {
            entered = true;
            note("دخلت إنشاء حالة");
            return true;
        }

        AccessibilityNodeInfo tab = find(root,
                new String[]{"التحديثات", "الحالات", "التحديث", "Updates", "Status"},
                new String[]{"التحديثات", "Updates", "Status", "الحالات"},
                new String[]{"updates", "tab_status"}, null);
        if (tab != null && click(tab)) {
            note("فتحت تبويب التحديثات");
            return true;
        }
        return false;
    }

    private void launchWhatsApp() {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage("com.whatsapp");
            if (i == null) i = getPackageManager().getLaunchIntentForPackage("com.whatsapp.w4b");
            if (i == null) return;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable ignored) { }
    }

    private String failReason() {
        String seen = visibleLabels();
        String where = lastNote.length() == 0 ? "أول ما بدأت" : ("بعد «" + lastNote + "»");
        String base;
        if (sent) base = "دست إرسال بس الحالة مش اتأكدت";
        else if (typed) base = "كتبت النص بس مش لاقي زر الإرسال";
        else if (launched) base = "وقفت " + where + " — يمكن نسخة واتساب عندك مختلفة";
        else base = "مش قادر أفتح واتساب";
        String buttons = clickables();
        if (buttons.length() > 0) base = base + "\nالأزرار اللي شفتها: " + buttons;
        if (seen.length() == 0) return base;
        return base + "\nاللي شفته على الشاشة: " + seen;
    }

    /** The labels actually on screen, so a screenshot of the error tells us what to match next. */
    private String visibleLabels() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return "";
            ArrayList<String> labels = new ArrayList<String>();
            ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
            queue.add(root);
            int guard = 0;
            while (!queue.isEmpty() && guard++ < 800 && labels.size() < 10) {
                AccessibilityNodeInfo n = queue.remove(0);
                if (n == null) continue;
                CharSequence t = n.getText();
                CharSequence d = n.getContentDescription();
                String s = t != null && t.length() > 0 ? t.toString()
                        : (d != null && d.length() > 0 ? d.toString() : "");
                if (s.length() > 0 && s.length() < 30 && !labels.contains(s)) labels.add(s);
                int count = n.getChildCount();
                for (int i = 0; i < count; i++) {
                    AccessibilityNodeInfo ch = n.getChild(i);
                    if (ch != null) queue.add(ch);
                }
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < labels.size(); i++) {
                if (i > 0) sb.append(" · ");
                sb.append(labels.get(i));
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private AccessibilityNodeInfo findEditText(AccessibilityNodeInfo root) {
        if (root == null) return null;
        ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
        queue.add(root);
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 3000) {
            AccessibilityNodeInfo n = queue.remove(0);
            if (n == null) continue;
            CharSequence cn = n.getClassName();
            String cls = cn == null ? "" : cn.toString();
            if (cls.contains("EditText") || cls.contains("EditTextCompat")) return n;
            int count = n.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) queue.add(ch);
            }
        }
        return null;
    }

    private boolean setText(AccessibilityNodeInfo field, String text) {
        try {
            Bundle b = new Bundle();
            b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            boolean ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
            if (!ok) {
                field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
            }
            return ok;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean click(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo cur = n;
        for (int i = 0; i < 5 && cur != null; i++) {
            if (cur.isClickable() && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
            cur = cur.getParent();
        }
        try {
            return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Whole-word match on the folded label, with any counter numbers removed. */
    static boolean textHit(String raw, String[] wanted) {
        return Labels.hit(raw, wanted);
    }

    private AccessibilityNodeInfo find(AccessibilityNodeInfo root, String[] texts, String[] descs, String[] idParts, String[] classes) {
        if (root == null) return null;
        ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
        queue.add(root);
        AccessibilityNodeInfo loose = null;
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 5000) {
            AccessibilityNodeInfo n = queue.remove(0);
            if (n == null) continue;
            if (matches(n, texts, descs, idParts, classes)) {
                if (clickableUp(n)) return n;   // a button is worth more than a label
                if (loose == null) loose = n;
            }
            int count = n.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) queue.add(ch);
            }
        }
        return loose;
    }

    private boolean clickableUp(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo cur = n;
        for (int i = 0; i < 5 && cur != null; i++) {
            if (cur.isClickable()) return true;
            cur = cur.getParent();
        }
        return false;
    }

    /** The first clickable things on screen, so a failed post says what to match next time. */
    private String clickables() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return "";
            ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
            queue.add(root);
            ArrayList<String> out = new ArrayList<String>();
            int guard = 0;
            while (!queue.isEmpty() && guard++ < 3000 && out.size() < 10) {
                AccessibilityNodeInfo n = queue.remove(0);
                if (n == null) continue;
                if (n.isClickable()) {
                    CharSequence t = n.getText();
                    CharSequence d = n.getContentDescription();
                    String s = t != null && t.length() > 0 ? t.toString()
                            : (d != null && d.length() > 0 ? d.toString() : "");
                    String id = n.getViewIdResourceName();
                    String line = (s.length() == 0 ? "?" : s) + (id == null ? "" : " [" + id.replaceAll(".*/", "") + "]");
                    if (!out.contains(line)) out.add(line);
                }
                for (int i = 0; i < n.getChildCount(); i++) {
                    AccessibilityNodeInfo ch = n.getChild(i);
                    if (ch != null) queue.add(ch);
                }
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < out.size(); i++) {
                if (i > 0) sb.append(" · ");
                sb.append(out.get(i));
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private boolean matches(AccessibilityNodeInfo n, String[] texts, String[] descs, String[] idParts, String[] classes) {
        if (classes != null) {
            CharSequence cn = n.getClassName();
            String cls = cn == null ? "" : cn.toString();
            for (int i = 0; i < classes.length; i++) if (cls.equals(classes[i])) return true;
        }
        // description first, then the label; whole words only, counters stripped, so «حالة» still
        // matches «أضف إلى الحالة» and «الحالة ٣» but not a sentence that merely mentions it
        CharSequence d = n.getContentDescription();
        if (d != null && descs != null && textHit(d.toString(), descs)) return true;
        CharSequence t = n.getText();
        if (t != null && texts != null && textHit(t.toString(), texts)) return true;
        if (idParts != null) {
            String id = n.getViewIdResourceName();
            if (id != null) {
                String low = id.toLowerCase();
                for (int i = 0; i < idParts.length; i++) if (low.contains(idParts[i])) return true;
            }
        }
        return false;
    }
}
