package ai.ingobia.voice;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Build;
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
    /** Where the one sizing attempt has got to, and what the stage line will say about it. */
    private int sizing = StatusSize.NOT_TRIED;
    private int sizeLooks;
    private String sizeLine = "";
    /** The box tapped to open the sizes, so the sheet is never mistaken for it and tapped shut again. */
    private final android.graphics.Rect sizeControlBounds = new android.graphics.Rect();

    public static boolean ready() { return live != null; }

    public static WhatsAppStatusService instance() { return live; }

    /**
     * «خد لقطة شاشة»: the screen as a picture, saved in the phone's own pictures. Android 11 and up only; below it the
     * app says so and takes nothing. The answer comes back on the same thread the system used, and the caller turns it
     * into the spoken line.
     */
    public void shot(final java.util.function.Consumer<String> answer) {
        if (android.os.Build.VERSION.SDK_INT < 30) { answer.accept(Shot.OLD); return; }
        try {
            takeScreenshot(android.view.Display.DEFAULT_DISPLAY,
                    getMainExecutor(),
                    new TakeScreenshotCallback() {
                        @Override public void onSuccess(ScreenshotResult result) {
                            android.graphics.Bitmap bmp = android.graphics.Bitmap.wrapHardwareBuffer(
                                    result.getHardwareBuffer(), result.getColorSpace());
                            if (bmp == null) { answer.accept(Shot.FAILED); return; }
                            String saved = saveShot(bmp);
                            bmp.recycle();
                            answer.accept(saved == null ? Shot.FAILED : Shot.DONE);
                        }
                        @Override public void onFailure(int errorCode) { answer.accept(Shot.FAILED); }
                    });
        } catch (Throwable t) {
            answer.accept(Shot.FAILED);
        }
    }

    /** Writes the picture into the phone's pictures, under a name that says when it was taken. */
    private String saveShot(android.graphics.Bitmap bmp) {
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US);
            String name = "ingobia-" + f.format(new java.util.Date()) + ".png";
            android.content.ContentValues v = new android.content.ContentValues();
            v.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
            v.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_PICTURES + "/Ingobia");
            android.net.Uri uri = getContentResolver().insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) return null;
            java.io.OutputStream out = getContentResolver().openOutputStream(uri);
            if (out == null) return null;
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            return uri.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * The fingerprint of the screen in front of the phone, for a route that is being learned on it. Empty when
     * there is nothing to read, which is honest: a route with no screen is a route the phone cannot vouch for.
     */
    public static java.util.List<String> screenFingerprint() {
        WhatsAppStatusService svc = live;
        if (svc == null) return new java.util.ArrayList<String>();
        try {
            android.view.accessibility.AccessibilityNodeInfo root = svc.getRootInActiveWindow();
            if (root == null) return new java.util.ArrayList<String>();
            android.util.DisplayMetrics dm = svc.getResources().getDisplayMetrics();
            return RouteKey.of(SkelBuild.of(root, dm.widthPixels, dm.heightPixels));
        } catch (Throwable t) {
            return new java.util.ArrayList<String>();
        }
    }

    /** The last package this service already saw in front, so the report can name it without reading again. */
    private static String lastFront = "";
    public static String lastFrontPkg() { return lastFront; }
    static void noteFront(String pkg) { if (pkg != null && pkg.length() > 0) lastFront = pkg; }

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        live = this;
        // how long it has been up is a fact the report carries, and a stop is never silent
        Alive.start(System.currentTimeMillis());
        // SEC-2: a service that has just connected has no walk running, so it comes back narrow whatever the
        // process before it left behind. The wide list used to survive a restart because the flag was static.
        if (Wide.onConnected()) SafeLog.add("WATCH", "RESTART", "narrowed");
        applyWatchList();
        Trail.add(this, "خدمة الوصول اشتغلت — الساعة " + Alive.clock(System.currentTimeMillis()));
    }

    @Override public void onDestroy() {
        long now = System.currentTimeMillis();
        // how long it was actually up, read before stop() clears it: a rebind of a second is not a stop he needs
        // to hear about, and a false alarm spends the one notice that has to stay trustworthy
        long up = Alive.upMs(now);
        Alive.stop(now, "DESTROYED");
        Trail.add(this, "خدمة الوصلت وقفت — الساعة " + Alive.clock(now));
        SafeLog.add("SERVICE", "STOPPED", "DESTROYED");
        if (Alive.worthNoticing(up)) {
            // the one thing the app can do about it: say it, and leave one press to come back
            noticeStopped(now);
        } else {
            SafeLog.add("SERVICE", "STOPPED", "REBIND_QUIET");
        }
        if (live == this) live = null;
        // a service that is going away is not walking anything, and the flag must not outlive it
        Wide.narrow(Wide.GONE);
        running = false;
        handler.removeCallbacksAndMessages(null);
        try { worker.shutdownNow(); } catch (Throwable ignored) { }
        super.onDestroy();
    }

    @Override public void onInterrupt() { }

    /**
     * The notification that says the service stopped, with the phone's own settings screen behind it. Android
     * does not let a dead accessibility service start itself again, so the honest thing is one press, not a
     * silent restart loop.
     */
    private void noticeStopped(long now) {
        String text = Alive.stopSentence(now);
        // when this phone's own battery management is the likely killer, say so and give the path
        String skin = OemPath.skin(Build.MANUFACTURER, Build.BRAND);
        if (skin.length() > 0) text = text + "\n" + Alive.batterySentence(Dicts.get(this), skin, "إنجوبيا AI", now);
        // the notification is one way to say it, not the only one
        if (!sayStopped(text)) toastStopped(text);
    }

    /**
     * The notification and nothing else inside the catch: a phone that refuses to show it (a newer
     * Android where the notification permission was never given) must not also lose the sentence.
     * True only when the phone accepted it.
     */
    private boolean sayStopped(String text) {
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return false;
            if (Build.VERSION.SDK_INT >= 24 && !nm.areNotificationsEnabled()) return false;
            String channel = "ingobia_alive";
            if (Build.VERSION.SDK_INT >= 26) {
                android.app.NotificationChannel ch = new android.app.NotificationChannel(
                        channel, "حالة الخدمة", android.app.NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            android.content.Intent open = new android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS);
            open.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, 71, open,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? android.app.PendingIntent.FLAG_IMMUTABLE : 0));
            android.app.Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new android.app.Notification.Builder(this, channel)
                    : new android.app.Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.stat_notify_error)
                    .setContentTitle(Alive.STOPPED_TITLE)
                    .setContentText(text)
                    .setStyle(new android.app.Notification.BigTextStyle().bigText(text))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .setOngoing(false);
            nm.notify(4212, b.build());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** The fallback that needs no permission: the same sentence in front of his eyes. */
    private void toastStopped(final String text) {
        try {
            new Handler(Looper.getMainLooper()).post(new Runnable() {
                public void run() {
                    try {
                        android.widget.Toast.makeText(WhatsAppStatusService.this, text,
                                android.widget.Toast.LENGTH_LONG).show();
                    } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable ignored) { }
    }

    /**
     * The one thing this service does with every event: read the package name and nothing else.
     *
     * SEC-2 keeps the service pointed at the two route apps, and the explorer widens it only while it runs.
     * SEC-4 uses the package name to keep the floating button off screens that hold money, where an overlay
     * could take the tap meant for it. No node is walked here and no text is read.
     */
    @Override public void onAccessibilityEvent(android.view.accessibility.AccessibilityEvent event) {
        // THE RECORDER'S DOOR, AND ONLY THE RECORDER'S (main, 23 December). When nothing is being recorded this returns
        // "" and every line below runs exactly as it did before; the status path in this service is not touched. When
        // a recording is open, a press inside the recorded app becomes a step - and a screen that cannot be read
        // becomes a gap, never a guessed step.
        try {
            if (RecordGate.recording()) {
                CharSequence evPkg = event == null ? null : event.getPackageName();
                String where = evPkg == null ? "" : evPkg.toString();
                java.util.List<String> labels = new java.util.ArrayList<String>();
                String tapped = "";
                try {
                    Screen sc = Live.read(this, where);
                    if (sc != null && sc.nodes != null) {
                        for (int i = 0; i < sc.nodes.size(); i++) {
                            Screen.Node n = sc.nodes.get(i);
                            if (n == null || !n.visible) continue;
                            labels.add(n.text);
                            if (n.clickable && tapped.length() == 0) tapped = n.text;
                        }
                    }
                } catch (Throwable ignored) { }
                String line = RecordGate.observe(where, RecordGate.labels(labels), tapped);
                if (line.length() > 0) {
                    Speak.say(this, line);
                    Notice.result(line);
                    SafeLog.add("RECORD", RecordGate.recording() ? "STEP" : "STOPPED");
                    return;
                }
            }
        } catch (Throwable ignored) { }
        try {
            CharSequence p = event == null ? null : event.getPackageName();
            String pkg = p == null ? "" : p.toString();
            if (pkg.length() == 0) return;
            boolean money = Sensitive.is(pkg);
            if (money != moneyFront) {
                moneyFront = money;
                SafeLog.add("BUBBLE", money ? "HIDDEN" : "SHOWN", Sensitive.mark(pkg));
            }
            CaptureService.setMoneyFront(money);
        } catch (Throwable ignored) { }
    }

    private volatile boolean moneyFront = false;

    /** True when the last route press did not take: the next step reads the whole screen instead of the id. */
    private boolean lastTapFailed;

    /** The one send for this confirmation. See SendOnce: a second press finds this, not a second send. */
    private SendOnce sendOnce;

    /** What the loop saw last, and for how many looks it has seen nothing new (Pace). */
    private String paceSig = "";
    private int paceStill = 0;

    /**
     * How long to wait before looking at the screen again: almost nothing when the step moved, the loop's old
     * 800 ms only when nothing has changed for several looks. This is where the seconds were going.
     */
    private long pace(String sig) {
        boolean changed = sig != null && !sig.equals(paceSig);
        if (changed) {
            paceSig = sig;
            paceStill = 0;
        } else {
            paceStill++;
        }
        long d = Pace.next(changed, paceStill);
        if (changed && paceStill == 0 && d == Pace.CHANGED) SafeLog.add("PACE", "MOVED", String.valueOf(d));
        return d;
    }

    private static final String PREF_SEND_KEY = "send_once_key";
    private static final String PREF_SEND_STATE = "send_once_state";

    private void saveSendOnce() {
        try {
            getSharedPreferences("ingobia", MODE_PRIVATE).edit()
                    .putString(PREF_SEND_KEY, sendOnce == null ? "" : sendOnce.id())
                    .putInt(PREF_SEND_STATE, sendOnce == null ? -1 : sendOnce.state())
                    .commit();
        } catch (Throwable t) {
            SafeLog.add("SEND", "PERSIST_FAILED", t.getClass().getSimpleName());
        }
    }

    /** Widens the service to every window while the explorer runs, and narrows it again when it stops. */
    public static void setExploring(boolean on) {
        if (on) Wide.begin();
        else Wide.narrow(Wide.STOPPED);
        WhatsAppStatusService s = instance();
        if (s == null) return;
        s.exploring = on;
        s.applyWatchList();
    }

    /**
     * Widens the service to the browser while a read runs, and narrows it again when the read ends.
     *
     * <p>Measured on the release, 15 December: the service was held to WhatsApp, so a read in the browser had no
     * root to read and every search ended with "I cannot read the screen". The widening is the same one the
     * learning walk uses, and it is bounded the same way: it ends with the read, however the read ends.
     */
    public static void setBrowsing(boolean on) {
        if (on) Wide.beginBrowse();
        else Wide.endBrowse(Wide.FINISHED);
        WhatsAppStatusService s = instance();
        if (s == null) return;
        s.applyWatchList();
    }

    /** Push the current list to the system. The package names are the whole point: they are the enforcement. */
    private void applyWatchList() {
        try {
            android.accessibilityservice.AccessibilityServiceInfo info = getServiceInfo();
            if (info == null) return;
            info.packageNames = WatchList.names(Wide.isWide());
            setServiceInfo(info);
            Trail.add(this, WatchList.line(Wide.isWide()));
        } catch (Throwable t) {
            SafeLog.add("WATCH", "FAILED", t.getClass().getSimpleName());
        }
    }

    /** The window in front, for a route step to be checked against after its tap. */
    public AccessibilityNodeInfo root() {
        try { return getRootInActiveWindow(); } catch (Throwable t) { return null; }
    }

    public int screenWidth() { return getResources().getDisplayMetrics().widthPixels; }
    public int screenHeight() { return getResources().getDisplayMetrics().heightPixels; }

    /** The signature of the screen in front right now, for a route to be checked against the one it learned. */
    public String screenSignature() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return "";
            java.util.List<MapBuild.Captured> captured = new java.util.ArrayList<MapBuild.Captured>();
            collect(root, captured, 0);
            java.util.List<AppMap.Node> nodes = new java.util.ArrayList<AppMap.Node>();
            for (int i = 0; i < captured.size(); i++) {
                MapBuild.Captured c = captured.get(i);
                nodes.add(new AppMap.Node(c.label, c.id, c.kind, ""));
            }
            String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
            return Signature.of(pkg, Signature.anchors(nodes));
        } catch (Throwable t) {
            return "";
        }
    }

    /** The package of the window in front, or "" when it cannot be read. */
    public String pkgInFront() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return "";
            CharSequence p = root.getPackageName();
            return p == null ? "" : p.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** One live node as the safety gate sees it, for a route's tap. */
    private SafetyGate.Node gateNode(AccessibilityNodeInfo n) {
        SafetyGate.Node g = new SafetyGate.Node();
        try { g.id = n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName(); } catch (Throwable ignored) { }
        try { if (n.getText() != null) g.label = String.valueOf(n.getText()); } catch (Throwable ignored) { }
        if (g.label.length() == 0) {
            try { if (n.getContentDescription() != null) g.label = String.valueOf(n.getContentDescription()); } catch (Throwable ignored) { }
        }
        try { if (n.getContentDescription() != null) g.desc = String.valueOf(n.getContentDescription()); } catch (Throwable ignored) { }
        try { g.cls = n.getClassName() == null ? "" : n.getClassName().toString(); } catch (Throwable ignored) { }
        try { g.clickable = n.isClickable(); } catch (Throwable ignored) { }
        try { g.editable = n.isEditable(); } catch (Throwable ignored) { }
        try { g.checkable = n.isCheckable(); } catch (Throwable ignored) { }
        try { g.enabled = n.isEnabled(); } catch (Throwable ignored) { }
        try { g.visible = n.isVisibleToUser(); } catch (Throwable ignored) { }
        g.navScore = Explore.mayPress("CLICK", g.label) ? 100 : 0;
        String[] near = around(n);
        SafetyGate.context(g, near[0], near[1], near[2]);
        return g;
    }

    /**
     * The text and classes around a node: its ancestors' text and classes, and its siblings' text. Four of
     * the gate's rules need this and a node cannot answer it about itself. Bounded at four levels up and one
     * level of siblings, so it stays cheap on a big screen.
     */
    private String[] around(AccessibilityNodeInfo n) {
        StringBuilder text = new StringBuilder();
        StringBuilder classes = new StringBuilder();
        StringBuilder sib = new StringBuilder();
        try {
            AccessibilityNodeInfo p = n.getParent();
            int up = 0;
            while (p != null && up < 4) {
                try { if (p.getText() != null) text.append(p.getText()).append(' '); } catch (Throwable ignored) { }
                try { if (p.getContentDescription() != null) text.append(p.getContentDescription()).append(' '); } catch (Throwable ignored) { }
                try { if (p.getClassName() != null) classes.append(p.getClassName()).append(' '); } catch (Throwable ignored) { }
                if (up == 0) {
                    for (int i = 0; i < p.getChildCount(); i++) {
                        AccessibilityNodeInfo c = p.getChild(i);
                        if (c == null || c.equals(n)) continue;
                        try { if (c.getText() != null) sib.append(c.getText()).append(' '); } catch (Throwable ignored) { }
                        try { if (c.getContentDescription() != null) sib.append(c.getContentDescription()).append(' '); } catch (Throwable ignored) { }
                    }
                }
                p = p.getParent();
                up++;
            }
        } catch (Throwable ignored) { }
        return new String[]{text.toString(), sib.toString(), classes.toString()};
    }

    /**
     * Taps the node a plan's step names: by view id first, then by role sitting in its grid cell.
     *
     * A route's tap is the one place where a model's plan touches the phone, so every check happens here,
     * at the moment of the press, and not at the confirmation screen forty-five seconds ago: the app in
     * front must be the app the plan was confirmed for, the node must be a control that navigates, and it
     * must pass the same safety classes the explorer passes. It only taps - it never types, never sends,
     * and never chooses anything.
     */
    public boolean tapIn(String expectedPkg, String id, String role, String cell) {
        // The tap is written down before it happens: a post or a call that runs twice is public and cannot be
        // taken back. An earlier tap on the same control with no ending is a question, never a second tap.
        long at = System.currentTimeMillis();
        TapOnce once = new TapOnce(SendOnce.journal(), TapOnce.actionFor(expectedPkg),
                (id == null ? "" : id) + "|" + (role == null ? "" : role) + "|" + (cell == null ? "" : cell));
        int gate = once.start(at);
        if (gate != TapOnce.ALLOWED) {
            String said = gate == TapOnce.ASK ? once.ask() : "مش قادر أسجل الضغطة — مش هدوس";
            SafeLog.add("ROUTE", gate == TapOnce.ASK ? "TAP_ASK" : "TAP_NOLOG");
            Notice.result(said);
            Speak.say(this, said);
            return false;
        }
        boolean ok = false;
        try {
            ok = tapInBody(expectedPkg, id, role, cell);
        } finally {
            once.done(ok, ok ? "اتداس" : "ماداسش", System.currentTimeMillis());
        }
        return ok;
    }

    private boolean tapInBody(String expectedPkg, String id, String role, String cell) {
        // the declared budget, in the path: a command may spend a fixed number of gestures, and when it is spent
        // the answer is a sentence rather than another attempt
        long nowMs = System.currentTimeMillis();
        if (!Budget.live().allows(Touch.TAP, false, nowMs)) {
            SafeLog.add("ROUTE", "TAP_BUDGET");
            Trail.add(this, Budget.live().refusal(Touch.TAP));
            return false;
        }
        Budget.live().attempt(Budget.TAP, false);
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) { SafeLog.add("ROUTE", "TAP_NO_SCREEN"); return false; }
            String fg = root.getPackageName() == null ? "" : root.getPackageName().toString();
            AccessibilityNodeInfo target = null;
            // the cheap signal first: the system indexes view ids, so one lookup answers the question that walking
            // the whole tree answers. The gate decides whether the cheap read may be trusted, and a full read is
            // the recovery path when it may not: the app changed, the screen could not be read, the id was absent
            // or there twice, or the step before this one failed.
            int idHits = 0;
            java.util.List<AccessibilityNodeInfo> byId = null;
            if (id != null && id.length() > 0) {
                String full = id.indexOf(':') >= 0 ? id : (fg.length() > 0 ? fg + ":id/" : "") + id;
                try { byId = root.findAccessibilityNodeInfosByViewId(full); } catch (Throwable ignored) { }
                if (byId != null) idHits = byId.size();
            }
            int how = Reading.decide(expectedPkg, fg, idHits, lastTapFailed);
            SafeLog.add("READ", Reading.code(how), Reading.why(expectedPkg, fg, idHits, lastTapFailed));
            if (how == Reading.CHEAP) target = byId.get(0);
            if (target == null && id != null && id.length() > 0) {
                // the walk, which is what used to happen on every single step
                target = find(root, null, null, new String[]{id.toLowerCase(java.util.Locale.ROOT)}, null);
            }
            if (target == null && role != null && role.length() > 0 && cell != null && cell.length() > 0) {
                int w = screenWidth(), h = screenHeight();
                ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
                queue.add(root);
                int guard = 0;
                while (!queue.isEmpty() && guard++ < 4000) {
                    AccessibilityNodeInfo n = queue.remove(0);
                    if (n == null) continue;
                    android.graphics.Rect r = new android.graphics.Rect();
                    n.getBoundsInScreen(r);
                    String cls = n.getClassName() == null ? "" : n.getClassName().toString();
                    if (Skel.role(cls).equals(role) && Skel.cell(r.left, r.top, w, h).equals(cell)) { target = n; break; }
                    for (int i = 0; i < n.getChildCount(); i++) {
                        AccessibilityNodeInfo ch = n.getChild(i);
                        if (ch != null) queue.add(ch);
                    }
                }
            }
            if (target == null) { SafeLog.add("ROUTE", "TAP_ABSENT"); return false; }
            SafetyGate.Node g = gateNode(target);
            String why = RouteTap.decide(expectedPkg, fg, Skel.role(g.cls), g, movedSinceLastStep(root, fg));
            if (why.length() > 0) {
                SafeLog.add("ROUTE", "TAP_REFUSED", why);
                // the id, never the label: a label is screen text, and screen text does not go in a log
                Trail.add(this, "ضغطة مرفوضة: " + why + " — " + g.id);
                return false;
            }
            boolean done = click(target);
            if (!done) {
                // the node would not take ACTION_CLICK. The only honest press left is a gesture at its centre, and it
                // goes through the approval that just passed plus Live.tap's own check of the app in front, so a
                // point tap cannot land anywhere the node tap could not
                android.graphics.Rect r = new android.graphics.Rect();
                try { target.getBoundsInScreen(r); } catch (Throwable ignored) { }
                if (r.width() > 0 && r.height() > 0) {
                    done = tapPoint(expectedPkg, r.centerX(), r.centerY());
                    SafeLog.add("ROUTE", done ? "TAP_POINT" : "TAP_POINT_FAILED", g.id);
                    Trail.add(this, done ? "ضغطة إيماءة على " + g.id : "الإيماءة مااتنفذتش على " + g.id);
                }
            }
            lastTapFailed = !done;
            SafeLog.add("ROUTE", done ? "TAPPED" : "TAP_FAILED", g.id);
            return done;
        } catch (Throwable ignored) { }
        return false;
    }

    /** The cheap fingerprint of a screen: the app, the window and how many children the root has. */
    private static String screenKey(String pkg, AccessibilityNodeInfo root) {
        int win = -1, kids = -1;
        try { win = root.getWindowId(); } catch (Throwable ignored) { }
        try { kids = root.getChildCount(); } catch (Throwable ignored) { }
        return (pkg == null ? "" : pkg) + ":" + win + ":" + kids;
    }

    /**
     * True when the screen in front is not the one the last step left behind.
     *
     * <p>A fingerprint, not a tree comparison: the app, the window id and the child count of the root. It costs three
     * calls instead of a walk, and it catches the case that matters - the window was replaced, or the screen's shape
     * changed under the plan. A screen that changed without changing any of the three is not caught here, and that
     * limit is stated rather than hidden.
     */
    private boolean movedSinceLastStep(AccessibilityNodeInfo root, String fg) {
        String now = screenKey(fg, root);
        boolean moved = lastScreenKey != null && lastScreenKey.length() > 0 && !lastScreenKey.equals(now);
        lastScreenKey = now;
        return moved;
    }

    /** The fingerprint of the screen the last step left behind, "" before the first step of a route. */
    private String lastScreenKey = "";

    /**
     * A gesture at a point, waited for: true only when the system said the gesture completed.
     *
     * <p>The wait is bounded by the same timeout the gesture itself has, and silence is not agreement: a callback
     * that never comes is a failed press, not a press that worked.
     */
    private boolean tapPoint(String expectedPkg, int x, int y) {
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final int[] result = new int[]{Touch.REFUSED};
        try {
            Live.tap(this, expectedPkg, x, y, new Live.Done() {
                public void done(int r) { result[0] = r; latch.countDown(); }
            });
            latch.await(Live.GESTURE_TIMEOUT_MS + 500L, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (Throwable ignored) { }
        return result[0] == Touch.RAN;
    }

    /** True when the service is alive, so a send can be automated instead of only prefilled. */
    public static boolean alive() { return live != null; }

    private boolean messageMode;
    private long typedAt;
    private String chatNumber = "";
    private String chatName = "";

    /**
     * Opens the chat with one contact and presses send, then checks the box is empty as proof the message
     * left. The confirmation screen already happened; nothing here decides who to message.
     */
    public void sendMessage(String number, String text, Callback cb) {
        sendMessage(number, "", text, cb);
    }

    /** The same, for a caller that holds no confirmation: the record is keyed on a fresh id of its own. */
    public void sendMessage(String number, String name, String text, Callback cb) {
        sendMessage(number, name, text, SendOnce.freshId(System.currentTimeMillis()), cb);
    }

    /**
     * The same send, with the name the confirmation showed him. The name and the number are both used to
     * decide whose chat is open before a character is typed: the confirmation named a recipient, and the
     * phone has to agree with it.
     */
    public void sendMessage(String number, String name, String text, String confirmationId, Callback cb) {
        // one operation at a time: the body, the mode and the callback are one shared slot, and a second
        // request used to overwrite the first while it was still running
        if (running) { if (cb != null) cb.onDone(false, "فيه حاجة شغالة بالفعل — استنى تخلص"); return; }
        // an ordinary message goes out exactly as he said it: Format.forMessage adds nothing, by rule
        body = Format.forMessage(text);
        chatNumber = number == null ? "" : number;
        chatName = name == null ? "" : name;
        // exactly once, per confirmation: the record is keyed on the confirmation he pressed, so a second tap on
        // the same screen is absorbed while the same words sent later are a new press and go. Keying on the
        // content made «تمام» to the same person impossible to send twice, for ever.
        String sendKey = confirmationId == null || confirmationId.length() == 0
                ? SendOnce.freshId(System.currentTimeMillis()) : confirmationId;
        android.content.SharedPreferences sp = getSharedPreferences("ingobia", MODE_PRIVATE);
        String savedKey = sp.getString(PREF_SEND_KEY, "");
        int savedState = sp.getInt(PREF_SEND_STATE, -1);
        // The journal, attached on the action path itself: the intent is on disk and synced before the press and
        // the outcome after it, so a press that dies in flight becomes a question next time instead of a second
        // send. Without it the state machine above only protects a screen that is still alive.
        if (SendOnce.journal() == null) {
            try {
                SendOnce.attach(new WriteAhead(new java.io.File(getFilesDir(), "send-ahead.log")));
            } catch (Throwable t) {
                SafeLog.add("SEND", "NOJOURNAL", t.getClass().getSimpleName());
            }
        }
        sendOnce = SendOnce.forConfirmation(sendKey, "SEND", chatNumber + "|" + body);
        if (savedKey.length() > 0 && savedKey.equals(sendKey) && savedState >= 0) {
            sendOnce = SendOnce.restore(sendKey, sendKey + "|" + savedState, System.currentTimeMillis());
        }
        if (sendOnce.begin(System.currentTimeMillis()) == SendOnce.REFUSED) {
            int st = sendOnce.state();
            SafeLog.add("SEND", "REFUSED", sendOnce.code());
            if (cb != null) cb.onDone(false, SendOnce.said(st));
            return;
        }
        saveSendOnce();
        callback = cb;
        messageMode = true;
        running = true;
        lastStrategy = "";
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
        if (running) { if (cb != null) cb.onDone(false, "فيه حاجة شغالة بالفعل — استنى تخلص"); return; }
        messageMode = false;
        // the status is bold, and that is the one thing added: Format owns it, and it is markup, not lookalikes
        body = Format.forStatus(text);
        callback = cb;
        running = true;
        lastStrategy = "";
        busy = false;
        launched = false;
        typed = false;
        entered = false;
        navigated = 0;
        sent = false;
        sentAt = 0;
        lastNote = "";
        sizing = StatusSize.NOT_TRIED;
        sizeLooks = 0;
        sizeLine = "";
        sizeControlBounds.setEmpty();
        deadline = System.currentTimeMillis() + 25000L;
        flowStart = System.currentTimeMillis();
        triesInStep = 0;
        lastPhase = "";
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
            // the message flow reads the tree, walks nodes and can scan contacts. On the main thread that is
            // the ANR candidate on a Helios P22, and an ANR is what a freeze looks like from his side
            // (RESPONSIVENESS 2): so it runs on the same worker as the status flow, and only the reporting
            // comes back to the main thread.
            if (messageMode) {
                worker.execute(new Runnable() {
                    public void run() {
                        try {
                            stepMessage();
                        } catch (Throwable t) {
                            SafeLog.add("WA", "MESSAGE", "STEP_FAILED");
                            finish(false, "حصلت مشكلة وأنا بجرّب أبعت");
                        }
                    }
                });
                return;
            }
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
                            // a step that keeps saying «advanced» without changing anything used to reset the
                            // deadline for ever: two limits end it, and the sentence names where it stopped
                            String phase = (typed ? "t" : "-") + (entered ? "e" : "-") + (sent ? "s" : "-")
                                    + (sizing == StatusSize.DONE ? "z" : "-") + navigated;
                            if (!phase.equals(lastPhase)) { lastPhase = phase; triesInStep = 0; }
                            triesInStep++;
                            long elapsed = System.currentTimeMillis() - flowStart;
                            if (System.currentTimeMillis() > deadline
                                    || StatusGuard.giveUp(triesInStep, elapsed)) {
                                finish(false, StatusGuard.sentence(lastNote, typed));
                                return;
                            }
                            // paced like the message flow: a step that advanced is looked at again at once,
                            // and the old 800 ms is kept only for a screen that has not moved
                            handler.postDelayed(tick, pace("status:" + adv + ":" + navigated));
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
        // which flow, how it ended, and which of the four strategies was the last one that hit: a failure
        // on a phone we have never seen then says which step stopped instead of only that something did
        SafeLog.add("WA", messageMode ? "MESSAGE" : "STATUS", ok ? "OK" : "FAIL",
                "STEP" + (navigated), lastStrategy.length() == 0 ? "NONE" : lastStrategy);
        Callback cb = callback;
        callback = null;
        // the size is part of what happened, so it is part of the line that says what happened
        String line = msg;
        if (ok && sizeLine.length() > 0 && (line == null || line.indexOf(sizeLine) < 0)) {
            line = (line == null ? "" : line + "\n") + sizeLine;
        }
        if (cb != null) cb.onDone(ok, line);
    }

    private long flowStart = 0L;
    private int triesInStep = 0;
    private String lastPhase = "";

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
            if (root == null) { busy = false; handler.postDelayed(tick, pace("noscreen")); return; }
            // per-step verification: the expected package, the expected screen, and a field that belongs to it
            String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
            if (!pkg.startsWith("com.whatsapp")) {
                if (!launched) {
                    launched = true;
                    if (chatNumber.length() > 0) Wa.openChat(this, chatNumber, "");
                    note("فتحت واتساب");
                }
                busy = false;
                handler.postDelayed(tick, pace("launch:" + launched));
                return;
            }
            if (!launched) {
                launched = true;
                if (chatNumber.length() > 0) Wa.openChat(this, chatNumber, "");
                busy = false;
                handler.postDelayed(tick, pace("launched:" + launched));
                return;
            }
            AccessibilityNodeInfo field = findEditText(root);
            if (sent) {
                if (field == null || field.getText() == null || String.valueOf(field.getText()).trim().length() == 0) {
                    if (sendOnce != null) { sendOnce.sent(); saveSendOnce(); }
                    finish(true, "SENT");
                    return;
                }
                if (System.currentTimeMillis() - sentAt > 6000L) {
                    // pressed, and the box still holds the text after six seconds: it may or may not have gone.
                    // That is UNKNOWN, never FAILED, and it is never retried on its own (the duplicate rule)
                    if (sendOnce != null) { sendOnce.timedOut(); saveSendOnce(); }
                    finish(false, SendOnce.SAID_UNKNOWN);
                    return;
                }
                busy = false;
                handler.postDelayed(tick, pace("after:" + sent));
                return;
            }
            if (field != null && !typed) {
                // whose chat is open, before anything is typed into it: if the screen does not say it is the
                // recipient the confirmation named, nothing is typed and he is told why
                if (chatNumber.length() > 0 || chatName.length() > 0) {
                    int id = identity(root);
                    if (id != ChatIdentity.OK) {
                        note("الشات مش متأكد منه");
                        finish(false, ChatIdentity.said(id));
                        return;
                    }
                }
                // a message is only ever typed into a chat box; any other box is the wrong screen
                String hint = "";
                try {
                    if (field.getHintText() != null) hint = String.valueOf(field.getHintText());
                    if (hint.length() == 0 && field.getContentDescription() != null) {
                        hint = String.valueOf(field.getContentDescription());
                    }
                } catch (Throwable ignored) { }
                String low = hint.toLowerCase(java.util.Locale.ROOT);
                boolean chatBox = hint.contains("رسالة") || low.contains("message") || low.contains("type a message");
                if (!chatBox) {
                    finish(false, "دي مش شاشة شات — مفيش حاجة اتبعتت");
                    return;
                }
                if (setText(field, body)) { typed = true; note("كتبت الرسالة"); }
                busy = false;
                handler.postDelayed(tick, pace("typed:" + typed));
                return;
            }
            if (field != null && typed) {
                if (typedAt == 0) typedAt = System.currentTimeMillis();
                // the same question once more, at the moment of the press: a screen can change between typing
                // and sending, and a wrong send cannot be undone
                if (chatNumber.length() > 0 || chatName.length() > 0) {
                    int id = identity(root);
                    if (id != ChatIdentity.OK) {
                        note("الشات اتغيّر قبل الإرسال");
                        finish(false, ChatIdentity.said(id));
                        return;
                    }
                }
                AccessibilityNodeInfo send = find(root,
                        new String[]{"إرسال", "Send"}, new String[]{"إرسال", "Send"},
                        new String[]{"send"}, null);
                if (send != null && click(send)) {
                    sent = true;
                    sentAt = System.currentTimeMillis();
                    saveSendOnce();
                    note("دست إرسال");
                } else if (System.currentTimeMillis() - typedAt > 6000L) {
                    // nothing was pressed, so this one provably never left the phone
                    if (sendOnce != null) { sendOnce.failedBeforePress(); saveSendOnce(); }
                    finish(false, "NOBUTTON");
                    return;
                }
                busy = false;
                handler.postDelayed(tick, pace("sendbtn:" + typed));
                return;
            }
            if (typed) {
                if (sendOnce != null) { sendOnce.failedBeforePress(); saveSendOnce(); }
                finish(false, "TYPED");
                return;
            }
            busy = false;
            handler.postDelayed(tick, pace("idle:" + typed + sent));
        } catch (Throwable t) {
            finish(false, "TYPED");
        }
    }

    /**
     * Whose chat is open, from the top of the screen: the header carries the contact's name or number, and a
     * message further down carries neither.
     */
    private int identity(AccessibilityNodeInfo root) {
        java.util.List<String> top = new java.util.ArrayList<String>();
        try {
            java.util.ArrayList<AccessibilityNodeInfo> queue = new java.util.ArrayList<AccessibilityNodeInfo>();
            queue.add(root);
            int guard = 0;
            while (!queue.isEmpty() && guard++ < 400 && top.size() < 16) {
                AccessibilityNodeInfo n = queue.remove(0);
                if (n == null) continue;
                String t = "";
                try { if (n.getText() != null) t = String.valueOf(n.getText()); } catch (Throwable ignored) { }
                if (t.length() == 0) {
                    try { if (n.getContentDescription() != null) t = String.valueOf(n.getContentDescription()); } catch (Throwable ignored) { }
                }
                if (t.trim().length() > 0 && t.length() < 60) top.add(t.trim());
                int count = n.getChildCount();
                for (int i = 0; i < count; i++) {
                    AccessibilityNodeInfo ch = n.getChild(i);
                    if (ch != null) queue.add(ch);
                }
            }
        } catch (Throwable ignored) { }
        return ChatIdentity.check(top, chatNumber, chatName);
    }

    /** Reads the screen in front once and stores it as a map entry. Nothing is pressed here. */
    public void capture(final Callback cb) {
        final AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) { cb.onDone(false, "مفيش شاشة قدامي"); return; }
        final String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
        if (pkg.length() == 0) { cb.onDone(false, "مش عارف الشاشة دي بتاعة مين"); return; }
        noteFront(pkg);
        // the dictionary's hides_tree rows decide whether reading this app is worth trying at all, so an
        // app that hides its screen is never reported to him as an empty screen
        final TreeGate.Verdict gate = gate(pkg, "");
        if (gate.kind == TreeGate.NOT_WORTH_TRYING) {
            Trail.add(this, TreeGate.line(gate));
            SafeLog.add("CAPTURE", "SKIP", "TREE_HIDDEN");
            cb.onDone(false, gate.sentence);
            return;
        }
        SafeLog.add("CAPTURE", "TRY", gate.kind == TreeGate.WORTH_TRYING_DOUBT ? "TREE_PARTIAL" : "TREE_OPEN");
        final java.util.List<MapBuild.Captured> captured = new java.util.ArrayList<MapBuild.Captured>();
        collect(root, captured, 0);
        AppMap.Screen screen = MapBuild.screen(pkg, "", captured);
        if (screen == null) {
            // two different nothings, said differently: nothing on the screen at all, or not enough to be sure
            SafeLog.add("CAPTURE", "EMPTY", captured.isEmpty() ? "NO_NODES" : "THIN");
            cb.onDone(false, captured.isEmpty() ? TreeGate.emptyReading(gate) : Capture.THIN);
            return;
        }
        try {
            // one entry per screen: a screen taught twice replaces itself instead of piling up
            int nodes = Maps.save(this, screen);
            Trail.add(this, "تعلمت شاشة " + screen.signature + " (" + nodes + " عنصر)");
            SafeLog.add("CAPTURE", "OK", nodes + "NODES");
            cb.onDone(true, Capture.answer(nodes));
        } catch (Throwable t) {
            cb.onDone(false, "مش قادر أحفظ الشاشة");
        }
    }

    // ---- the walk loop: one decision at a time, on a timer, with a watchdog and real choices ----

    private boolean walking;
    private boolean walkConfirmed;
    private long walkStartedAt;
    private long lastPressAt = -1;
    private int walkRetries;
    // the numbers of this walk, counted as it goes, said at the end in his words
    private Coverage walkCover = new Coverage();
    private AppMap walkMap;

    /** The map as it stands on this phone, or an empty one when nothing has been captured yet. */
    /**
     * Types into the one field a route named for a search step. It refuses anything else: the package must
     * be the one he named, the node must be found by its own id exactly once, and it must be editable.
     * Returns "" when the words went in, otherwise the sentence he hears.
     */
    public String typeInto(String expectedPkg, String nodeId, String text) {
        if (expectedPkg == null || nodeId == null || nodeId.length() == 0 || text == null) return Typing.NO_FIELD;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "مفيش شاشة قدامي";
        String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
        if (!pkg.equals(expectedPkg)) return "البرنامج اللي قدامي مش اللي كنت متوقعه";
        java.util.List<AccessibilityNodeInfo> hits = null;
        try { hits = root.findAccessibilityNodeInfosByViewId(nodeId); } catch (Throwable ignored) { }
        if (hits == null || hits.size() != 1) return Typing.NO_FIELD;
        AccessibilityNodeInfo field = hits.get(0);
        boolean editable = false;
        try { editable = field.isEditable(); } catch (Throwable ignored) { }
        if (!editable) return Typing.NO_FIELD;
        try { field.performAction(AccessibilityNodeInfo.ACTION_FOCUS); } catch (Throwable ignored) { }
        android.os.Bundle args = new android.os.Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        boolean ok = false;
        try { ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args); } catch (Throwable ignored) { }
        Trail.add(this, "كتبت في البحث (" + nodeId + "): " + (ok ? "تم" : "فشل"));
        return ok ? "" : "مقدرتش أكتب في البحث";
    }

    /**
     * Types into the field in front, found by being editable rather than by an id the map named.
     *
     * <p>A search field on an app nobody has taught has no learned id, and refusing to type until a map exists
     * would mean the person he named is never reached. The package is still checked first: nothing is typed into
     * an app that is not the one he said. Returns "" when the words went in, otherwise the sentence he hears.
     */
    public String typeIntoField(String expectedPkg, String text) {
        if (expectedPkg == null || expectedPkg.length() == 0 || text == null || text.trim().length() == 0) {
            return Typing.NO_FIELD;
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "مفيش شاشة قدامي";
        String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
        if (!pkg.equals(expectedPkg)) return "البرنامج اللي قدامي مش اللي كنت متوقعه";
        AccessibilityNodeInfo field = firstEditable(root);
        if (field == null) return Typing.NO_FIELD;
        try { field.performAction(AccessibilityNodeInfo.ACTION_FOCUS); } catch (Throwable ignored) { }
        android.os.Bundle args = new android.os.Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        boolean ok = false;
        try { ok = field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args); } catch (Throwable ignored) { }
        Trail.add(this, "كتبت الاسم في الحقل: " + (ok ? "تم" : "فشل"));
        return ok ? "" : "مقدرتش أكتب الاسم في البحث";
    }

    /** The first editable node on the screen, bounded so a huge tree cannot hold the walk. */
    private AccessibilityNodeInfo firstEditable(AccessibilityNodeInfo root) {
        java.util.ArrayList<AccessibilityNodeInfo> q = new java.util.ArrayList<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 3000) {
            AccessibilityNodeInfo n = q.remove(0);
            if (n == null) continue;
            boolean ed = false;
            try { ed = n.isEditable(); } catch (Throwable ignored) { }
            if (!ed) {
                try {
                    CharSequence cn = n.getClassName();
                    ed = cn != null && cn.toString().contains("EditText");
                } catch (Throwable ignored) { }
            }
            if (ed) return n;
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) q.add(ch);
            }
        }
        return null;
    }

    /** The rows on the screen in front, as the destination chooser sees them. */
    public java.util.List<Dest.Cand> cands() {
        java.util.List<Dest.Cand> out = new java.util.ArrayList<Dest.Cand>();
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return out;
        java.util.ArrayList<AccessibilityNodeInfo> q = new java.util.ArrayList<AccessibilityNodeInfo>();
        q.add(root);
        int guard = 0;
        while (!q.isEmpty() && guard++ < 3000) {
            AccessibilityNodeInfo n = q.remove(0);
            if (n == null) continue;
            CharSequence tx = n.getText(), dc = n.getContentDescription();
            String id = n.getViewIdResourceName();
            boolean click = false;
            try { click = n.isClickable(); } catch (Throwable ignored) { }
            out.add(new Dest.Cand(id == null ? "" : id, tx == null ? "" : tx.toString(),
                    dc == null ? "" : dc.toString(), "", "", click, -1));
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) q.add(ch);
            }
        }
        return out;
    }

    /**
     * What the dictionary says about reading this app's screen on this phone: read it, read it with
     * doubt, or do not read it. The app's own name is used when the caller does not have it, and whether
     * the app carries a Flutter runtime is checked here because it is the one generic condition that can
     * be answered without opening the app.
     */
    public TreeGate.Verdict gate(String pkg, String appName) {
        String label = appName == null || appName.length() == 0 ? appLabel(pkg) : appName;
        return TreeGate.forApp(Dicts.get(this), pkg, label, flutter(pkg));
    }

    /** The name on the icon, so the row can be found by name when the package is not in the table. */
    private String appLabel(String pkg) {
        try {
            android.content.pm.PackageManager pm = getPackageManager();
            android.content.pm.ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence l = pm.getApplicationLabel(ai);
            return l == null ? "" : l.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Whether the installed app carries Flutter's runtime. Cheap, and it is a real answer, not a guess. */
    private boolean flutter(String pkg) {
        try {
            android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
            if (ai.nativeLibraryDir == null) return false;
            String[] libs = new java.io.File(ai.nativeLibraryDir).list();
            if (libs == null) return false;
            for (int i = 0; i < libs.length; i++) if (libs[i].indexOf("flutter") >= 0) return true;
        } catch (Throwable ignored) { }
        return false;
    }

    /** The package in front, or "" when there is no screen. */
    public String frontPackage() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            String pkg = root == null || root.getPackageName() == null ? "" : root.getPackageName().toString();
            noteFront(pkg);
            return pkg;
        } catch (Throwable t) {
            return "";
        }
    }

    /** The labels on the screen in front, for the per-label review. Passwords are never read. */
    public java.util.List<String> frontLabels() {
        java.util.List<String> out = new java.util.ArrayList<String>();
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return out;
            java.util.List<MapBuild.Captured> captured = new java.util.ArrayList<MapBuild.Captured>();
            collect(root, captured, 0);
            for (int i = 0; i < captured.size(); i++) out.add(captured.get(i).label);
        } catch (Throwable ignored) { }
        return out;
    }

    private AppMap loadMap() {
        return Learned.load(Maps.store(this));
    }

    /**
     * Taps the control the screen in front calls {@code label}, resolved from the map the phone built.
     *
     * This is the local brain's hand: no model named the control, so the label is resolved here, against the
     * screen that is actually in front, and the tap still goes through tapIn's own gate. False means the step
     * could not be resolved on this screen, which the walk reports in his words rather than guessing.
     */
    public boolean tapLabel(String pkg, String label) {
        try {
            AccessibilityNodeInfo root = root();
            int w = screenWidth(), h = screenHeight();
            Skel now = SkelBuild.of(root, w, h);
            AppMap map = loadMap();
            String id = LocalStep.resolve(map, pkg, now, label);
            if (id.length() == 0) {
                SafeLog.add("ROUTE", "LABEL_NOT_FOUND");
                Trail.add(this, LocalStep.why(map, pkg, now, label));
                // the map did not name it exactly. The five rules may propose, and they never press: the one
                // control he is shown is pressed only after he presses it himself
                String chosen = askAbout(pkg, root, label);
                if (chosen.length() == 0) return false;
                return tapIn(pkg, chosen, "", "");
            }
            return tapIn(pkg, id, "", "");
        } catch (Throwable t) {
            SafeLog.add("ROUTE", "LABEL_FAILED");
            return false;
        }
    }

    /**
     * Asks him about a label the map could not name, and returns the id he pressed or "" when he did not.
     *
     * <p>Called from the walk's own background thread, so the screen is started on the main thread and the walk
     * waits for his answer rather than guessing. The wait is bounded: an unanswered question is a stop, not a
     * press.
     */
    private String askAbout(String pkg, AccessibilityNodeInfo root, String label) {
        if (root == null) return "";
        java.util.List<Match.Node> nodes = new ArrayList<Match.Node>();
        ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
        queue.add(root);
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 4000) {
            AccessibilityNodeInfo n = queue.remove(0);
            if (n == null) continue;
            CharSequence tx = n.getText();
            CharSequence dc = n.getContentDescription();
            String idn = n.getViewIdResourceName();
            boolean pressable = clickableUp(n);
            if (pressable || (tx != null && tx.length() > 0) || (dc != null && dc.length() > 0)) {
                nodes.add(new Match.Node(tx == null ? "" : tx.toString(), dc == null ? "" : dc.toString(),
                        idn == null ? "" : idn, pressable, n));
            }
            int count = n.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) queue.add(ch);
            }
        }
        final TapAsk ask = TapAsk.decide(false, nodes, label);
        if (!ask.asks()) {
            SafeLog.add("MATCH", "ASK_NONE", ask.said);
            return "";
        }
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        new android.os.Handler(getMainLooper()).post(new Runnable() {
            public void run() {
                ChooseTap.ask(WhatsAppStatusService.this, ask);
                latch.countDown();
            }
        });
        try {
            latch.await(5, java.util.concurrent.TimeUnit.SECONDS);
            long deadline = System.currentTimeMillis() + ASK_WAIT_MS;
            while (!ChooseTap.answered && System.currentTimeMillis() < deadline) Thread.sleep(200);
        } catch (InterruptedException ignored) { }
        SafeLog.add("MATCH", "ASK_ANSWERED", ChooseTap.answered ? ChooseTap.picked : "TIMEOUT");
        return ChooseTap.answered ? ChooseTap.picked : "";
    }

    /** How long the walk waits for his answer before it stops instead of pressing. */
    static final long ASK_WAIT_MS = 45000L;

    /**
     * Walks toward one goal in one app, deciding through Walk on every tick: settle, press, retry, or stop
     * and offer him the choices. It never stops silently: every ending goes through the callback with words.
     */
    // ---- the self-explorer: it opens nothing itself yet, but once an app is in front and it has no map,
    // it reads the screen, presses only what the safety gate allows, and records what it learned ----

    private boolean exploring;
    private Explorer.State exploreState;
    private String explorePkg = "", exploreDest = "";

    /** On by default, and one switch turns it off completely. */
    public static boolean selfExploreOn(android.content.Context c) {
        return c.getSharedPreferences("ingobia", android.content.Context.MODE_PRIVATE)
                .getBoolean("self_explore", true);
    }

    public static boolean exploring() { return live != null && live.exploring; }

    /** Stops a walk in progress. Reachable from the notification and from the settings switch. */
    public static void stopExplore() {
        WhatsAppStatusService s = live;
        if (s == null || !s.exploring) return;
        s.endExplore(Wide.STOPPED, "التعلم الذاتي اتوقف بأمر من المستخدم", "وقفت التعلم");
        s.handler.removeCallbacksAndMessages(null);
    }

    /**
     * The end of a walk, in one place. It narrows the service every time it is called, so no exit can leave the
     * service reading every window: the list is the enforcement, and it goes back before anything else happens.
     */
    private void endExplore(String why, String trail, String said) {
        exploring = false;
        Wide.narrow(why);
        applyWatchList();
        SafeLog.add("WATCH", "NARROWED", why == null || why.length() == 0 ? "unknown" : why);
        if (trail != null && trail.length() > 0) Trail.add(this, trail);
        if (said != null && said.length() > 0) Notice.result(said);
    }

    /**
     * Explores one app toward one destination, inside the bounds: eight taps, depth three, forty-five
     * seconds, only the closed vocabulary, never a type or a send. Every tap is written to the log with
     * the label it pressed, so a wrong step is visible afterwards.
     */
    public void selfExplore(final String pkg, final String appName, final String dest, final Callback cb) {
        if (exploring || walking) { cb.onDone(false, "فيه حاجة شغالة بالفعل"); return; }
        if (!selfExploreOn(this)) { cb.onDone(false, "التعلم لوحده مقفول من الإعدادات"); return; }
        // walking an app whose screen it cannot see would be eight blind taps, so the gate stops it first
        final TreeGate.Verdict gate = gate(pkg, appName);
        if (gate.kind == TreeGate.NOT_WORTH_TRYING) {
            Trail.add(this, "التعلم الذاتي ملغي: " + TreeGate.line(gate));
            SafeLog.add("WALK", "SKIP", "TREE_HIDDEN");
            cb.onDone(false, gate.sentence);
            return;
        }
        if (gate.kind == TreeGate.WORTH_TRYING_DOUBT) Trail.add(this, "التعلم الذاتي بتحفّظ: " + TreeGate.line(gate));
        exploring = true;
        explorePkg = pkg == null ? "" : pkg;
        exploreDest = dest == null ? "" : dest;
        exploreState = new Explorer.State();
        exploreState.startedAt = System.currentTimeMillis();
        // the explorer walks an app nobody has taught, so it needs every window while it runs (SEC-2)
        setExploring(true);
        Notice.plain(Explorer.startLine(appName), 0);
        // said out loud as well as shown, because the first walk on his phone is the first walk ever
        Speak.say(this, "بتعلم " + (appName == null ? "البرنامج ده" : appName) + " — أول مرة بس");
        Trail.add(this, "التعلم الذاتي بدأ: " + explorePkg + " → " + exploreDest);
        handler.post(new Runnable() { public void run() { exploreTick(appName, cb); } });
    }

    private void exploreTick(final String appName, final Callback cb) {
        if (!exploring) return;
        try {
            exploreTickBody(appName, cb);
        } finally {
            // the narrowing cannot be skipped: whatever ended the walk, the list goes back here, so a path that
            // forgets to call endExplore still leaves the service inside WhatsApp
            if (!exploring && Wide.isWide()) {
                Wide.narrow(Wide.GONE);
                applyWatchList();
                SafeLog.add("WATCH", "NARROWED", "finally");
            }
        }
    }

    private void exploreTickBody(final String appName, final Callback cb) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            handler.postDelayed(new Runnable() { public void run() { exploreTick(appName, cb); } }, 400);
            return;
        }
        String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
        java.util.List<MapBuild.Captured> captured = new java.util.ArrayList<MapBuild.Captured>();
        collect(root, captured, 0);
        // the same privacy path as a manual capture: passwords dropped, hints only, three-node floor
        AppMap.Screen screen = MapBuild.screen(pkg, "", captured);
        if (screen != null) Maps.save(this, screen);
        java.util.List<AppMap.Node> asNodes = new java.util.ArrayList<AppMap.Node>();
        for (int i = 0; i < captured.size(); i++) {
            MapBuild.Captured c = captured.get(i);
            asNodes.add(new AppMap.Node(c.label, c.id, c.kind, ""));
        }
        String sig = screen != null ? screen.signature : Signature.of(pkg, Signature.anchors(asNodes));
        Explorer.Decision d = Explorer.next(exploreState, new Explorer.Frame(pkg, sig, gateNodes(root)),
                exploreDest, explorePkg, false, System.currentTimeMillis());
        if (d.code == Explorer.STOP) {
            endExplore(Wide.STOP_DECISION, "التعلم الذاتي وقف: " + d.code_en + " — " + d.say,
                    Explorer.finishLine(exploreState.taps, false) + " — " + d.say);
            Speak.say(this, Explorer.finishLine(exploreState.taps, false));
            cb.onDone(false, d.say);
            return;
        }
        if (!d.pressing()) {
            handler.postDelayed(new Runnable() { public void run() { exploreTick(appName, cb); } }, 300);
            return;
        }
        AccessibilityNodeInfo target = findForPress(root, d.node);
        if (target == null) {
            endExplore(Wide.BUTTON_GONE, "التعلم الذاتي: الزرار مش موجود دلوقتي — " + d.node.id,
                    "وقفت التعلم: الزرار مش موجود دلوقتي");
            cb.onDone(false, "مش لاقي الزرار");
            return;
        }
        boolean pressed = target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        exploreState.taps++;
        exploreState.depth++;
        exploreState.visited.add(sig);
        // every tap is on the record, with the label it pressed, so a wrong step is visible afterwards
        Trail.add(this, "التعلم: ضغطة " + exploreState.taps + " على " + d.node.id
                + (pressed ? "" : " — التنفيذ رجع فشل"));
        boolean found = "PRESS_DESTINATION".equals(d.code_en);
        if (found || exploreState.taps >= Explore.MAX_TAPS) {
            endExplore(Wide.FINISHED, "التعلم الذاتي خلص: " + exploreState.taps + " ضغطة، "
                    + (found ? "وصل" : "مش لاقي"), Explorer.finishLine(exploreState.taps, found));
            Speak.say(this, Explorer.finishLine(exploreState.taps, found));
            cb.onDone(found, Explorer.finishLine(exploreState.taps, found));
            return;
        }
        handler.postDelayed(new Runnable() { public void run() { exploreTick(appName, cb); } }, Walk.SETTLE_MS);
    }

    /** The nodes on this screen as the safety gate sees them. Passwords are never included at all. */
    private java.util.List<SafetyGate.Node> gateNodes(AccessibilityNodeInfo root) {
        java.util.List<SafetyGate.Node> out = new java.util.ArrayList<SafetyGate.Node>();
        collectForGate(root, out, 0);
        return out;
    }

    private void collectForGate(AccessibilityNodeInfo n, java.util.List<SafetyGate.Node> out, int depth) {
        if (n == null || depth > 25 || out.size() >= MapBuild.MAX_LABELS_PER_SCREEN) return;
        boolean secret = false;
        try { secret = n.isPassword(); } catch (Throwable ignored) { }
        if (secret) return;
        String label = "";
        try { if (n.getText() != null) label = String.valueOf(n.getText()); } catch (Throwable ignored) { }
        if (label.length() == 0) {
            try { if (n.getContentDescription() != null) label = String.valueOf(n.getContentDescription()); } catch (Throwable ignored) { }
        }
        String desc = "";
        try { if (n.getContentDescription() != null) desc = String.valueOf(n.getContentDescription()); } catch (Throwable ignored) { }
        String id = "";
        try { id = n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName(); } catch (Throwable ignored) { }
        String cls = "";
        try { cls = n.getClassName() == null ? "" : n.getClassName().toString(); } catch (Throwable ignored) { }
        boolean clickable = false, editable = false, enabled = true, visible = true;
        try { clickable = n.isClickable(); } catch (Throwable ignored) { }
        try { editable = n.isEditable(); } catch (Throwable ignored) { }
        try { enabled = n.isEnabled(); } catch (Throwable ignored) { }
        try { visible = n.isVisibleToUser(); } catch (Throwable ignored) { }
        if (clickable || editable) {
            SafetyGate.Node g = new SafetyGate.Node();
            g.id = id;
            g.label = label;
            g.desc = desc;
            g.cls = cls;
            g.clickable = clickable;
            g.editable = editable;
            g.enabled = enabled;
            g.visible = visible;
            // the navigation score for this first version is the closed vocabulary itself: a safe word is
            // a hundred, anything else zero, so the gate's threshold cannot be met by a word it does not know
            g.navScore = Explore.mayPress("CLICK", label) ? 100 : 0;
            String[] near = around(n);
            SafetyGate.context(g, near[0], near[1], near[2]);
            out.add(g);
        }
        for (int i = 0; i < n.getChildCount(); i++) collectForGate(n.getChild(i), out, depth + 1);
    }

    /** The live node behind a gate node: the id is tried first, the label second, never a coordinate. */
    private AccessibilityNodeInfo findForPress(AccessibilityNodeInfo root, SafetyGate.Node want) {
        if (want == null) return null;
        if (want.id != null && want.id.length() > 0) {
            java.util.List<AccessibilityNodeInfo> byId = null;
            try { byId = root.findAccessibilityNodeInfosByViewId(want.id); } catch (Throwable ignored) { }
            if (byId != null && byId.size() == 1) return byId.get(0);
        }
        return want.label.length() == 0 ? null : findOne(root, want.label);
    }

    /**
     * @param userConfirmed true when he has just pressed the confirmation screen for this request. An
     *                      OBSERVED route may act only then; a CONFIRMED route does not need it; a
     *                      PROPOSED or SUSPENDED route never acts.
     */
    public void walk(final String pkg, final String goal, final String said, boolean userConfirmed, final Callback cb) {
        if (walking) { cb.onDone(false, "فيه مشية شغالة بالفعل"); return; }
        int route = Routes.state(this, pkg, goal);
        if (!RouteState.usable(route)) {
            Trail.add(this, "المشي مرفوض: المسار " + RouteState.name(route));
            cb.onDone(false, RouteState.say(route));
            return;
        }
        if (!RouteState.mayAct(route, userConfirmed)) {
            // the boundary, read here and only here: observed needs his press, confirmed does not
            Trail.add(this, "المشي مرفوض: المسار " + RouteState.name(route) + " محتاج تأكيد");
            cb.onDone(false, "المسار ده محتاج تأكيدك الأول");
            return;
        }
        walkConfirmed = route == RouteState.CONFIRMED;
        walking = true;
        walkMap = loadMap();
        walkStartedAt = System.currentTimeMillis();
        lastPressAt = -1;
        walkRetries = 0;
        walkCover = new Coverage();
        handler.post(new Runnable() { public void run() { walkTick(pkg, goal, said, cb); } });
    }

    private void walkTick(final String pkg, final String goal, final String said, final Callback cb) {
        if (!walking) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) {
            Trail.add(this, "المشي: مفيش شاشة — بستنى");
            handler.postDelayed(new Runnable() { public void run() { walkTick(pkg, goal, said, cb); } }, 400);
            return;
        }
        String now = root.getPackageName() == null ? "" : root.getPackageName().toString();
        java.util.List<MapBuild.Captured> captured = new java.util.ArrayList<MapBuild.Captured>();
        collect(root, captured, 0);
        java.util.List<AppMap.Node> nodes = new java.util.ArrayList<AppMap.Node>();
        for (int i = 0; i < captured.size(); i++) {
            MapBuild.Captured c = captured.get(i);
            nodes.add(new AppMap.Node(c.label, c.id, c.kind, ""));
        }
        String sig = Signature.of(now, Signature.anchors(nodes));
        walkCover.saw(sig);
        long sincePress = lastPressAt < 0 ? -1 : System.currentTimeMillis() - lastPressAt;
        long stepElapsed = System.currentTimeMillis() - walkStartedAt;
        Walk.Decision d = Walk.decide(walkMap, goal, said, now, sig, sincePress, stepElapsed, walkRetries);
        Trail.add(this, "المشي: " + d.toString());
        if (d.code == Walk.WAIT) {
            handler.postDelayed(new Runnable() { public void run() { walkTick(pkg, goal, said, cb); } }, 300);
            return;
        }
        if (d.code == Walk.PRESS) {
            AccessibilityNodeInfo target = findOne(root, d.node.label);
            if (target == null) {
                walking = false;
                cb.onDone(false, "مش لاقي «" + d.node.label + "» على الشاشة دي");
                return;
            }
            // a learned route presses through the same gate as a plan: the app in front, the role, the class
            SafetyGate.Node g = gateNode(target);
            String refused = RouteTap.decide(pkg, now, Skel.role(g.cls), g);
            if (refused.length() > 0) {
                walking = false;
                SafeLog.add("ROUTE", "WALK_REFUSED", refused);
                cb.onDone(false, RouteTap.refused(refused));
                return;
            }
            boolean ok = target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            if (ok) walkCover.pressed(d.node.label, d.node.kind);
            lastPressAt = System.currentTimeMillis();
            note(ok ? "دست على «" + d.node.label + "»" : "مقدرتش أدوس");
            handler.postDelayed(new Runnable() { public void run() { walkTick(pkg, goal, said, cb); } }, Walk.SETTLE_MS);
            return;
        }
        if (d.code == Walk.RETRY) {
            walkRetries++;
            walkStartedAt = System.currentTimeMillis();
            lastPressAt = -1;
            handler.postDelayed(new Runnable() { public void run() { walkTick(pkg, goal, said, cb); } }, 500);
            return;
        }
        if (d.code == Walk.DONE) {
            walking = false;
            // one more observation of this route, in its own session, so it can become confirmed
            Routes.observe(this, pkg, goal);
            String tally = walkCover.line();
            Trail.add(this, "المشي: " + tally);
            cb.onDone(true, "وصلت — " + tally);
            return;
        }
        // ASK: the two real choices, on the screen, never a silent stop
        walking = false;
        walkCover.stopped(d.node == null ? "" : d.node.label, d.node == null ? "" : d.node.kind);
        String tally = walkCover.line();
        Trail.add(this, "المشي: " + tally);
        ChooseNext.ask(this, d.say + " — " + tally, pkg);
        cb.onDone(false, d.say + " — " + tally);
    }

    private AccessibilityNodeInfo findOne(AccessibilityNodeInfo root, String label) {
        java.util.List<AccessibilityNodeInfo> hits = new java.util.ArrayList<AccessibilityNodeInfo>();
        findLabel(root, label, hits, 0);
        if (hits.size() != 1) return null;   // none, or more than one: never a guess
        AccessibilityNodeInfo n = hits.get(0);
        if (n.isClickable()) return n;
        AccessibilityNodeInfo up = n.getParent();
        return up != null && up.isClickable() ? up : null;
    }

    /**
     * The tree walk: only things that can be pressed or typed into, with their label and id.
     *
     * Two things never reach the map. A password field is dropped whole, because whatever it exposes to
     * accessibility is not ours to keep. A field he can type into keeps its id and the app's own hint,
     * never the text in it: a capture must not copy a draft, a search, an address or a message he was
     * writing. Both are checked here, at the only place a node enters the map.
     */
    private void collect(AccessibilityNodeInfo n, java.util.List<MapBuild.Captured> out, int depth) {
        if (n == null || depth > 25 || out.size() >= MapBuild.MAX_LABELS_PER_SCREEN) return;
        boolean secret = false;
        try { secret = n.isPassword(); } catch (Throwable ignored) { }
        if (secret) {
            // its children go too: a password field's contents are not something to walk into
            return;
        }
        String label = "";
        try { if (n.getText() != null) label = String.valueOf(n.getText()); } catch (Throwable ignored) { }
        if (label.length() == 0) {
            try { if (n.getContentDescription() != null) label = String.valueOf(n.getContentDescription()); } catch (Throwable ignored) { }
        }
        String hint = "";
        try { if (n.getHintText() != null) hint = String.valueOf(n.getHintText()); } catch (Throwable ignored) { }
        String id = "";
        try { id = n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName(); } catch (Throwable ignored) { }
        boolean editable = false;
        try { editable = n.isEditable(); } catch (Throwable ignored) { }
        String kind = editable ? "EDIT" : (n.isClickable() ? "CLICK" : "");
        if (kind.length() > 0) {
            // an EDIT node is kept by its id and hint only; its current text is dropped here
            String keep = "EDIT".equals(kind) ? hint : label;
            if (keep.length() > 0 || id.length() > 0) out.add(new MapBuild.Captured(keep, id, kind, false, hint));
        }
        for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), out, depth + 1);
    }

    /**
     * Presses one node by its label, after the three checks the strict ScreenCheck demands of us here:
     * the package must be the expected one, exactly one node may carry that label, and the node must be
     * clickable. Anything else is refused with the sentence, never pressed anyway.
     */
    public void press(final String expectedPkg, final String label, final Callback cb) {
        final AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) { cb.onDone(false, "مفيش شاشة قدامي"); return; }
        String pkg = root.getPackageName() == null ? "" : root.getPackageName().toString();
        if (!pkg.equals(expectedPkg)) { cb.onDone(false, "البرنامج اللي قدامي مش اللي كنت متوقعه"); return; }
        java.util.List<AccessibilityNodeInfo> hits = new java.util.ArrayList<AccessibilityNodeInfo>();
        findLabel(root, label, hits, 0);
        if (hits.isEmpty()) { cb.onDone(false, "مش لاقي «" + label + "» على الشاشة دي"); return; }
        if (hits.size() > 1) { cb.onDone(false, "فيه أكتر من «" + label + "» — مش هدوس على واحد منهم"); return; }
        AccessibilityNodeInfo n = hits.get(0);
        if (!n.isClickable()) {
            // the label may sit on a child of the pressable row: walk up once, never guess sideways
            AccessibilityNodeInfo up = n.getParent();
            if (up == null || !up.isClickable()) { cb.onDone(false, "«" + label + "» مش زرار"); return; }
            n = up;
        }
        boolean ok = n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        cb.onDone(ok, ok ? "دست على «" + label + "»" : "مقدرتش أدوس على «" + label + "»");
    }

    private void findLabel(AccessibilityNodeInfo n, String label, java.util.List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 25 || out.size() > 5) return;
        String want = NameSlot.norm(label);
        String text = "";
        try { if (n.getText() != null) text = String.valueOf(n.getText()); } catch (Throwable ignored) { }
        if (text.length() == 0) {
            try { if (n.getContentDescription() != null) text = String.valueOf(n.getContentDescription()); } catch (Throwable ignored) { }
        }
        if (NameSlot.norm(text).equals(want) && want.length() > 0) out.add(n);
        for (int i = 0; i < n.getChildCount(); i++) findLabel(n.getChild(i), label, out, depth + 1);
    }

    /** The text of everything on the screen, for the status proof. Never logged, only matched. */
    private int proveStatus(AccessibilityNodeInfo root) {
        if (root == null) return StatusProof.prove(null);
        java.util.List<String> labels = new java.util.ArrayList<String>();
        java.util.ArrayList<AccessibilityNodeInfo> queue = new java.util.ArrayList<AccessibilityNodeInfo>();
        queue.add(root);
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 400) {
            AccessibilityNodeInfo n = queue.remove(0);
            if (n == null) continue;
            try {
                if (n.getText() != null) labels.add(String.valueOf(n.getText()));
                else if (n.getContentDescription() != null) labels.add(String.valueOf(n.getContentDescription()));
            } catch (Throwable ignored) { }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) queue.add(ch);
            }
        }
        return StatusProof.prove(labels);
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
                // the composer closed, and that is all it proves. A posted status leaves a "just now" mark
                // beside it, so that mark is the success, a bounded few looks find it, and no mark at all is
                // reported as unknown rather than as a publish that may never have happened.
                int v = proveStatus(root);
                if (StatusProof.isSuccess(v)) {
                    finish(true, StatusProof.said(v));
                    return true;
                }
                if (v == StatusProof.UNREADABLE) {
                    SafeLog.add("WA", "STATUS", "UNKNOWN");
                    finish(false, StatusProof.SAID_UNKNOWN);
                    return true;
                }
                if (System.currentTimeMillis() - sentAt > 4000L) {
                    SafeLog.add("WA", "STATUS", "ABSENT");
                    finish(false, StatusProof.said(StatusProof.ABSENT));
                    return true;
                }
                return false;
            }
            if (System.currentTimeMillis() - sentAt > 6000L) {
                finish(false, "كتبت النص بس مش لاقي زر الإرسال — دوس إرسال بنفسك");
                return false;
            }
            return false;
        }

        // the sizes are checked before the composer is looked for: a sheet that comes up as its own window
        // has no composer on it, and the post must not be lost to a screen the composer is not on
        if (typed && sizing != StatusSize.DONE) return stepSize(root);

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
            String low = hint.toLowerCase(java.util.Locale.ROOT);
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
            // the text is in, so the size is the next thing: the composer opens small, and a small status
            // is the wrong thing for the person this app is for. One attempt, bounded, and a sheet that does
            // not give up a size costs two looks and not the post.
            if (sizing != StatusSize.DONE) return stepSize(root);
            AccessibilityNodeInfo send = find(root,
                    new String[]{"إرسال", "ارسال", "Send", "نشر", "Post"},
                    new String[]{"إرسال", "ارسال", "Send", "نشر", "Post", "إرسال الحالة", "Send status"},
                    new String[]{"send", "post", "send_button", "btn_send", "status_send", "send_status"}, null);
            if (send != null && click(send)) {
                sent = true;
                sentAt = System.currentTimeMillis();
                note("دست إرسال");
                return true;
            }
            // the composer's send is an icon on many versions: no text, no description, only an id
            AccessibilityNodeInfo icon = findBySendId(root);
            if (icon != null && click(icon)) {
                sent = true;
                sentAt = System.currentTimeMillis();
                note("دست زرار الإرسال (أيقونة)");
                return true;
            }
            // nothing to press: say what was on the screen once, so the next version can match it
            if (typed) note("كتبت النص ومش لاقي زر الإرسال — " + clickables());
            return false;
        }

        AccessibilityNodeInfo textEntry = find(root,
                new String[]{"نص", "Text", "اكتب", "كتابة", "حالة نصية", "Text status"},
                new String[]{"نص", "Text", "اكتب نص", "Text status", "حالة نصية"},
                new String[]{"text_status", "status_text", "text_btn", "status_text_button",
                        "text_status_button", "status_composer"}, null);
        if (textEntry != null && click(textEntry)) {
            entered = true;          // we are inside the status flow now, and only now
            note("اخترت حالة نصية");
            return true;
        }
        // the pencil on the status screen is an icon on both WhatsApp and WhatsApp Business: it carries no words,
        // and it is where the flow really starts (Ahmed, 16 December: it stopped right here)
        AccessibilityNodeInfo pencil = findByStatusId(root);
        if (pencil != null && click(pencil)) {
            entered = true;
            note("دست القلم في شاشة الحالة");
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

    /**
     * The send icon: a clickable node whose id mentions «send», anywhere on the screen. It is the one shape the
     * labelled search misses on the versions where the button carries no words (Ahmed, 16 December).
     */
    private AccessibilityNodeInfo findBySendId(AccessibilityNodeInfo root) {
        if (root == null) return null;
        java.util.ArrayDeque<AccessibilityNodeInfo> q = new java.util.ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        AccessibilityNodeInfo best = null;
        int guard = 0;
        while (!q.isEmpty() && guard++ < 4000) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            String id = "";
            try { id = n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName().toLowerCase(java.util.Locale.ROOT); } catch (Throwable ignored) { }
            if (id.indexOf("send") >= 0 && n.isClickable()) best = n;
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c = n.getChild(i);
                if (c != null) q.add(c);
            }
        }
        return best;
    }

    /**
     * The pencil: a clickable node whose id mentions the status composer, the pencil or a floating button on the
     * status screen. On the versions we have seen the button has no text at all, so the id is the only handle.
     */
    private AccessibilityNodeInfo findByStatusId(AccessibilityNodeInfo root) {
        if (root == null) return null;
        String[] want = {"status_fab", "fab", "status_pencil", "pencil", "status_button", "new_status",
                "add_status", "my_status", "status_compose", "compose"};
        java.util.ArrayDeque<AccessibilityNodeInfo> q = new java.util.ArrayDeque<AccessibilityNodeInfo>();
        q.add(root);
        AccessibilityNodeInfo best = null;
        int guard = 0;
        while (!q.isEmpty() && guard++ < 4000) {
            AccessibilityNodeInfo n = q.poll();
            if (n == null) continue;
            String id = "";
            try { id = n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName().toLowerCase(java.util.Locale.ROOT); } catch (Throwable ignored) { }
            if (n.isClickable()) {
                for (int i = 0; i < want.length; i++) {
                    if (id.indexOf(want[i]) >= 0) { best = n; break; }
                }
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo c = n.getChild(i);
                if (c != null) q.add(c);
            }
        }
        return best;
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
        // the whole tree goes to a file he can send us: names and ids only, never his words
        try { StatusDump.save(this, getRootInActiveWindow(), lastNote); } catch (Throwable ignored) { }
        String seen = visibleLabels();
        String where = lastNote.length() == 0 ? "أول ما بدأت" : ("بعد «" + lastNote + "»");
        String base;
        if (sent) base = "دست إرسال بس الحالة مش اتأكدت";
        else if (typed) base = "كتبت النص بس مش لاقي زر الإرسال";
        else if (launched) base = "وقفت " + where + " — يمكن نسخة واتساب عندك مختلفة";
        else base = "مش قادر أفتح واتساب";
        // the screen is left exactly where it is, so the last step is his and it is one tap
        base = base + "\nسايب الشاشة زي ما هي — كمّل بإيدك من غير ما تخرج";
        String buttons = clickables();
        if (buttons.length() > 0 && !buttons.equals(seen)) base = base + "\nالأزرار اللي شفتها: " + buttons;
        if (seen.length() == 0) return base;
        return base + "\nاللي شفته على الشاشة: " + seen;
    }

    /** What the failure sentence says when the screen could not be read at all, instead of a silent gap. */
    static final String SCREEN_UNREADABLE = "(مش قادر أقرا الشاشة)";

    /** The labels actually on screen, so a screenshot of the error tells us what to match next. */
    private String visibleLabels() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return SCREEN_UNREADABLE;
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
            return SCREEN_UNREADABLE;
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

    /**
     * One step of the one sizing attempt. True when it moved, false when the next look should be sooner.
     * A size that cannot be found is not a failure: the status still goes, and the stage line says which of
     * the two happened.
     */
    private boolean stepSize(AccessibilityNodeInfo root) {
        if (sizing == StatusSize.NOT_TRIED) {
            AccessibilityNodeInfo aa = findSizeControl(root);
            if (aa != null && click(aa)) {
                sizing = StatusSize.OPENED;
                sizeLooks = 0;
                note("فتحت حجم الخط");
                return true;
            }
            sizing = StatusSize.DONE;
            sizeLine = StatusSize.said(false);
            SafeLog.add("WA", "STATUS_SIZE", StatusSize.code(false));
            note(sizeLine);
            return true;
        }
        if (sizing == StatusSize.OPENED) {
            AccessibilityNodeInfo big = findLargestSize(root);
            if (big != null && click(big)) {
                sizing = StatusSize.PICKED;
                sizeLine = StatusSize.said(true);
                SafeLog.add("WA", "STATUS_SIZE", StatusSize.code(true));
                note("كبرت الخط");
                return true;
            }
            if (++sizeLooks > StatusSize.LOOKS) {
                // the sheet is open over the composer, so it is closed before anything else is pressed
                if (findLargestSize(root) != null) performGlobalAction(GLOBAL_ACTION_BACK);
                sizing = StatusSize.DONE;
                sizeLine = StatusSize.said(false);
                SafeLog.add("WA", "STATUS_SIZE", StatusSize.code(false));
                note(sizeLine);
                return true;
            }
            return false;
        }
        // a size was picked and the sheet is usually still open: close it only when it is still there,
        // because a back press on a composer that already closed would leave the status behind
        if (findLargestSize(root) != null) performGlobalAction(GLOBAL_ACTION_BACK);
        sizing = StatusSize.DONE;
        return true;
    }

    /**
     * The box that opens the status sizes, or null. The composer itself is never it, and a box that only
     * carries the word inside a sentence is not it either: StatusSize matches whole labels and known ids.
     */
    private AccessibilityNodeInfo findSizeControl(AccessibilityNodeInfo root) {
        ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
        queue.add(root);
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 3000) {
            AccessibilityNodeInfo n = queue.remove(0);
            if (n == null) continue;
            if (!isComposerField(n) && StatusSize.isControl(ownText(n), ownDesc(n), ownId(n))) {
                AccessibilityNodeInfo target = clickableOrParent(n);
                if (target != null) {
                    try { target.getBoundsInScreen(sizeControlBounds); } catch (Throwable ignored) { }
                    return target;
                }
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) queue.add(ch);
            }
        }
        return null;
    }

    /**
     * The largest of the sizes on screen, or null. Tallest wins, and on a tie the rightmost, because the sizes
     * run small to large. The box that opened the sheet is excluded by its bounds, so the sheet is not tapped
     * shut by a second press on the control.
     */
    private AccessibilityNodeInfo findLargestSize(AccessibilityNodeInfo root) {
        ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
        queue.add(root);
        ArrayList<StatusSize.Choice> choices = new ArrayList<StatusSize.Choice>();
        ArrayList<AccessibilityNodeInfo> nodes = new ArrayList<AccessibilityNodeInfo>();
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 3000) {
            AccessibilityNodeInfo n = queue.remove(0);
            if (n == null) continue;
            if (!isComposerField(n)) {
                AccessibilityNodeInfo target = clickableOrParent(n);
                if (target != null) {
                    android.graphics.Rect r = new android.graphics.Rect();
                    try { target.getBoundsInScreen(r); } catch (Throwable ignored) { }
                    boolean same = !sizeControlBounds.isEmpty() && sizeControlBounds.equals(r);
                    choices.add(new StatusSize.Choice(ownText(n), ownDesc(n), ownId(n),
                            r.height(), r.right, same));
                    nodes.add(target);
                }
            }
            for (int i = 0; i < n.getChildCount(); i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) queue.add(ch);
            }
        }
        int pick = StatusSize.largest(choices);
        return pick < 0 ? null : nodes.get(pick);
    }

    /** A box he types into is the composer, never a size control and never a size. */
    private boolean isComposerField(AccessibilityNodeInfo n) {
        try {
            CharSequence c = n.getClassName();
            String cls = c == null ? "" : c.toString();
            return cls.contains("EditText");
        } catch (Throwable t) {
            return false;
        }
    }

    private AccessibilityNodeInfo clickableOrParent(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo cur = n;
        for (int i = 0; i < 5 && cur != null; i++) {
            if (cur.isClickable()) return cur;
            cur = cur.getParent();
        }
        return null;
    }

    private String ownText(AccessibilityNodeInfo n) {
        try { return n.getText() == null ? "" : n.getText().toString(); } catch (Throwable t) { return ""; }
    }

    private String ownDesc(AccessibilityNodeInfo n) {
        try {
            return n.getContentDescription() == null ? "" : n.getContentDescription().toString();
        } catch (Throwable t) { return ""; }
    }

    private String ownId(AccessibilityNodeInfo n) {
        try { return n.getViewIdResourceName() == null ? "" : n.getViewIdResourceName(); }
        catch (Throwable t) { return ""; }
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
        lastStrategy = "";
        if (root == null) return null;
        ArrayList<AccessibilityNodeInfo> queue = new ArrayList<AccessibilityNodeInfo>();
        queue.add(root);
        AccessibilityNodeInfo loose = null;
        String hit = "";                    // the last node that matched, which is where the walk stopped
        // Every node that matched becomes a candidate and the choice happens after the walk, not during it:
        // taking the first hit made the walk order decide, and on a screen with two «إرسال» labels that is a
        // coin toss that presses. See Match for the five rules.
        java.util.List<Match.Node> candidates = new ArrayList<Match.Node>();
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 5000) {
            AccessibilityNodeInfo n = queue.remove(0);
            if (n == null) continue;
            String how = strategyOf(n, texts, descs, idParts, classes);
            if (how.length() > 0) {
                hit = how;
                boolean pressable = clickableUp(n);
                if (!pressable && loose == null) loose = n;
                CharSequence tx = n.getText();
                CharSequence dc = n.getContentDescription();
                String idn = n.getViewIdResourceName();
                candidates.add(new Match.Node(tx == null ? "" : tx.toString(), dc == null ? "" : dc.toString(),
                        idn == null ? "" : idn, pressable, n));
            }
            int count = n.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo ch = n.getChild(i);
                if (ch != null) queue.add(ch);
            }
        }
        String want = texts != null && texts.length > 0 ? texts[0]
                : (descs != null && descs.length > 0 ? descs[0] : "");
        Match.Pick pick = Match.pick(candidates, want);
        if (pick.tie()) {
            // two things could be the one he meant: a question, never a silent pick
            lastAsk = pick.ask();
            lastStrategy = pick.why;
            SafeLog.add("MATCH", "TIE", pick.why);
            return null;
        }
        if (pick.found()) {
            lastStrategy = hit + " · " + pick.why;
            return (AccessibilityNodeInfo) pick.one.tag;
        }
        lastStrategy = hit;
        return loose;
    }

    /** The question the last match could not answer, or empty. The screen says it instead of pressing. */
    private String lastAsk = "";

    String takeAsk() {
        String said = lastAsk;
        lastAsk = "";
        return said;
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
            if (root == null) return SCREEN_UNREADABLE;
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
            return SCREEN_UNREADABLE;
        }
    }

    /**
     * Which of the four strategies the last matching call hit on: CLASS, DESC, TEXT, ID, or "" when nothing
     * did. Assigned once per find() call from that call's own local result and never accumulated across
     * calls, and read from the main thread by finish(), so it is volatile.
     */
    private volatile String lastStrategy = "";

    /** The strategy this node matches with, or "" for none. Pure: it decides nothing and remembers nothing. */
    private String strategyOf(AccessibilityNodeInfo n, String[] texts, String[] descs, String[] idParts, String[] classes) {
        if (classes != null) {
            CharSequence cn = n.getClassName();
            String cls = cn == null ? "" : cn.toString();
            for (int i = 0; i < classes.length; i++) if (cls.equals(classes[i])) return "CLASS";
        }
        // description first, then the label; whole words only, counters stripped, so «حالة» still
        // matches «أضف إلى الحالة» and «الحالة ٣» but not a sentence that merely mentions it
        CharSequence d = n.getContentDescription();
        if (d != null && descs != null && textHit(d.toString(), descs)) return "DESC";
        CharSequence t = n.getText();
        if (t != null && texts != null && textHit(t.toString(), texts)) return "TEXT";
        if (idParts != null) {
            String id = n.getViewIdResourceName();
            if (id != null) {
                String low = id.toLowerCase(java.util.Locale.ROOT);
                for (int i = 0; i < idParts.length; i++) if (low.contains(idParts[i])) return "ID";
            }
        }
        return "";
    }
}
