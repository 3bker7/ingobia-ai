package ai.ingobia.voice;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;

/**
 * Drives WhatsApp's own screens to post a text status, because WhatsApp has no public way
 * to post a status from outside the app. Every step is logged so a failure says where it stopped.
 */
public class WhatsAppStatusService extends AccessibilityService {

    public interface Callback {
        void onStep(String message);
        void onDone(boolean ok, String message);
    }

    private static WhatsAppStatusService live;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int step;
    private long deadline;
    private String body = "";
    private Callback callback;
    private boolean running;

    public static boolean ready() { return live != null; }

    public static WhatsAppStatusService instance() { return live; }

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        live = this;
    }

    @Override public void onDestroy() {
        if (live == this) live = null;
        super.onDestroy();
    }

    @Override public void onInterrupt() { }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }

    public void postStatus(String text, Callback cb) {
        body = text == null ? "" : text;
        callback = cb;
        step = 0;
        running = true;
        deadline = System.currentTimeMillis() + 15000L;
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 400);
    }

    public void cancel() {
        running = false;
        handler.removeCallbacks(tick);
        callback = null;
    }

    private final Runnable tick = new Runnable() {
        public void run() {
            if (!running) return;
            boolean advanced;
            try {
                advanced = doStep();
            } catch (Throwable t) {
                advanced = false;
            }
            if (advanced) {
                step++;
                deadline = System.currentTimeMillis() + 9000L;
                if (step > 5) {
                    finish(true, "الحالة اتنشرت على واتساب");
                    return;
                }
            }
            if (System.currentTimeMillis() > deadline) {
                finish(false, failReason(step));
                return;
            }
            handler.postDelayed(this, 700);
        }
    };

    private void finish(boolean ok, String msg) {
        running = false;
        handler.removeCallbacks(tick);
        Callback cb = callback;
        callback = null;
        if (cb != null) cb.onDone(ok, msg);
    }

    private void note(String s) {
        Callback cb = callback;
        if (cb != null) cb.onStep(s);
    }

    private boolean doStep() {
        switch (step) {
            case 0: {
                Intent i = getPackageManager().getLaunchIntentForPackage("com.whatsapp");
                if (i == null) i = getPackageManager().getLaunchIntentForPackage("com.whatsapp.w4b");
                if (i == null) return false;
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                note("فتحت واتساب");
                return true;
            }
            case 1: {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                if (root == null) return false;
                String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
                if (!pkg.startsWith("com.whatsapp")) return false;
                AccessibilityNodeInfo tab = find(root,
                        new String[]{"التحديثات", "الحالات", "التحديث", "Updates"},
                        new String[]{"التحديثات", "Updates", "Status", "الحالات"},
                        new String[]{"updates", "tab_status"}, null);
                if (tab == null) return false;
                if (!click(tab)) return false;
                note("فتحت تبويب التحديثات");
                return true;
            }
            case 2: {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                AccessibilityNodeInfo add = find(root,
                        new String[]{"إضافة إلى الحالة", "إضافة حالة", "حالة جديدة", "أضف حالة", "Add to status", "New status"},
                        new String[]{"إضافة إلى الحالة", "إضافة حالة", "حالة جديدة", "Add to status", "New status", "إضافة"},
                        new String[]{"pencil", "add_status", "status_fab", "status_button", "camera"}, null);
                if (add == null) return false;
                if (!click(add)) return false;
                note("دخلت إنشاء حالة");
                return true;
            }
            case 3: {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                AccessibilityNodeInfo txt = find(root,
                        new String[]{"نص", "Text"},
                        new String[]{"نص", "Text", "إضافة نص"},
                        new String[]{"text_status", "status_text", "text_btn"}, null);
                if (txt == null) return false;
                if (!click(txt)) return false;
                note("اخترت حالة نصية");
                return true;
            }
            case 4: {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                AccessibilityNodeInfo field = find(root, null, null, null,
                        new String[]{"android.widget.EditText", "androidx.appcompat.widget.AppCompatEditText"});
                if (field == null) return false;
                Bundle b = new Bundle();
                b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, body);
                boolean ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
                if (!ok) {
                    field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                    ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
                }
                if (!ok) return false;
                note("كتبت النص");
                return true;
            }
            case 5: {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                AccessibilityNodeInfo send = find(root,
                        new String[]{"إرسال", "Send", "نشر", "Post"},
                        new String[]{"إرسال", "Send", "نشر", "Post"},
                        new String[]{"send"}, null);
                if (send == null) return false;
                if (!click(send)) return false;
                note("دست إرسال");
                return true;
            }
            default:
                return false;
        }
    }

    private String failReason(int s) {
        switch (s) {
            case 0: return "مش قادر أفتح واتساب";
            case 1: return "مش لاقي تبويب التحديثات — يمكن نسخة واتساب عندك مختلفة";
            case 2: return "مش لاقي زر إضافة حالة";
            case 3: return "مش لاقي زر «نص» في شاشة الحالة";
            case 4: return "مش لاقي مكان الكتابة";
            case 5: return "كتبت النص بس مش لاقي زر النشر — دوس إرسال بنفسك";
            default: return "وقفت في خطوة " + s;
        }
    }

    private boolean click(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo cur = n;
        for (int i = 0; i < 5 && cur != null; i++) {
            if (cur.isClickable() && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
            cur = cur.getParent();
        }
        return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    private AccessibilityNodeInfo find(AccessibilityNodeInfo root, String[] texts, String[] descs, String[] idParts, String[] classes) {
        if (root == null) return null;
        ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
        queue.add(root);
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 5000) {
            AccessibilityNodeInfo n = queue.remove(0);
            if (n == null) continue;
            if (matches(n, texts, descs, idParts, classes)) return n;
            int count = n.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) queue.add(ch);
            }
        }
        return null;
    }

    private boolean matches(AccessibilityNodeInfo n, String[] texts, String[] descs, String[] idParts, String[] classes) {
        if (classes != null) {
            CharSequence cn = n.getClassName();
            String cls = cn == null ? "" : cn.toString();
            for (int i = 0; i < classes.length; i++) if (cls.equals(classes[i])) return true;
        }
        CharSequence t = n.getText();
        if (t != null && texts != null) {
            String nt = ArabicText.normText(t.toString());
            for (int i = 0; i < texts.length; i++) {
                String cand = ArabicText.normText(texts[i]);
                if (nt.equals(cand) || nt.contains(cand)) return true;
            }
        }
        CharSequence d = n.getContentDescription();
        if (d != null && descs != null) {
            String nd = ArabicText.normText(d.toString());
            for (int i = 0; i < descs.length; i++) {
                String cand = ArabicText.normText(descs[i]);
                if (nd.equals(cand) || nd.contains(cand)) return true;
            }
        }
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
