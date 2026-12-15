package ai.ingobia.voice;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/**
 * The browser, driven through the screen: open a page, read what is on it, take one step, and check that the step
 * did something.
 *
 * <p>Nothing here talks to a site directly and nothing posts a form. The page is opened by an intent, the reading
 * comes from the accessibility tree, and the press goes through the same touch path a finger uses. That is his
 * condition from 18:27: «هو بيتصفح حرفيا باستخدام موبايل والاكشن», not an automation that talks to an endpoint.
 *
 * <p>One turn at a time, and every turn has to be proved before the next one: a run that presses four things and
 * cannot say what happened is worse than a run that presses one and stops.
 *
 * <p>{@link #onRealDevice()} is the rule from 11 December, in code: a step that worked on an emulator confirms
 * nothing. The emulator's screens are not the screens he will meet, so a success there is a suggestion with a
 * count, exactly like a page it read.
 */
public final class Browser {

    private Browser() { }

    /** How many steps one run may take. Small on purpose: the first runs are for looking, not for going far. */
    public static final int MAX_TURNS = 4;

    /** How long the page is given to settle after a press. */
    public static final long SETTLE_MS = 1500;

    /** Open a search for the goal, in the browser he already has. A URL, not a form post. */
    public static boolean open(Context c, String goal) {
        if (c == null || goal == null || goal.trim().length() == 0) return false;
        try {
            String q = java.net.URLEncoder.encode(goal.trim(), "UTF-8");
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://ar.wikipedia.org/w/index.php?search=" + q));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** The screen as the gate and the chooser read it: the class carries the role, or a link cannot be seen. */
    public static List<SafetyGate.Node> nodes(Screen sc) {
        List<SafetyGate.Node> out = new ArrayList<SafetyGate.Node>();
        if (sc == null || sc.nodes == null) return out;
        for (int i = 0; i < sc.nodes.size(); i++) {
            Screen.Node s = sc.nodes.get(i);
            if (s == null) continue;
            SafetyGate.Node n = new SafetyGate.Node();
            n.id = s.id;
            n.label = s.text;
            n.desc = s.desc;
            n.cls = s.cls;
            n.visible = s.visible;
            n.enabled = s.enabled;
            n.clickable = s.clickable;
            n.editable = s.editable;
            out.add(n);
        }
        return out;
    }

    /**
     * The page's title, as far as the tree can say.
     *
     * <p>A guess, and named one: the browser's own toolbar is a field and is skipped, so the first text that is not
     * a control is usually the page's title or its first heading. The tree does not mark which is which, so this is
     * not the same thing as the page's own title element.
     */
    public static String titleGuess(List<SafetyGate.Node> nodes) {
        if (nodes == null) return "";
        for (int i = 0; i < nodes.size(); i++) {
            SafetyGate.Node n = nodes.get(i);
            if (n == null || !n.visible || n.clickable || n.editable) continue;
            String t = PageView.clean(n.label);
            if (t.length() == 0) t = PageView.clean(n.desc);
            if (t.length() >= 3) return t;
        }
        return "";
    }

    /** One turn: read the page in front, learn from it, and choose. Nothing is pressed here. */
    public static Browsing.Turn look(Screen sc, String goal, String pkg, LinkStore store) {
        List<SafetyGate.Node> nodes = nodes(sc);
        String title = titleGuess(nodes);
        return Browsing.step(title, null, PageText.of(nodes), nodes, goal, pkg, store);
    }

    /** Whether this is his phone rather than an emulator: the difference between confirming and suggesting. */
    public static boolean onRealDevice() {
        try {
            String f = Build.FINGERPRINT == null ? "" : Build.FINGERPRINT.toLowerCase(java.util.Locale.ROOT);
            String m = Build.MODEL == null ? "" : Build.MODEL.toLowerCase(java.util.Locale.ROOT);
            String p = Build.PRODUCT == null ? "" : Build.PRODUCT.toLowerCase(java.util.Locale.ROOT);
            if (f.contains("generic") || f.contains("emulator") || f.contains("sdk")) return false;
            if (m.contains("sdk") || m.contains("emulator") || m.contains("android sdk")) return false;
            if (p.contains("sdk") || p.contains("emulator") || p.contains("vbox")) return false;
            return true;
        } catch (Throwable t) {
            return false;      // cannot tell: the cautious side, because confirming is the thing that cannot be undone
        }
    }

    /**
     * One run: look, take the step the chooser chose, prove it, and record it only if it worked on his phone.
     *
     * <p>Returns the sentence the run is worth, through {@link Browsing#verdict} - so a run that learned nothing
     * says so instead of looking like progress.
     */
    public static String run(AccessibilityService svc, String goal, LinkStore store) {
        return run(svc, goal, store, null);
    }

    /** The same, writing every reading, every choice and every outcome to the brain as it happens. */
    public static String run(AccessibilityService svc, String goal, LinkStore store, BrainLog brain) {
        return run(svc, goal, store, brain, 0, "chain-" + System.currentTimeMillis());
    }

    /** The same, with the app's version code for the record and a chain id chosen by the caller. */
    public static String run(AccessibilityService svc, String goal, LinkStore store, BrainLog brain,
                             int ver, String chain) {
        int stepNo = 1;
        String chosen = null;
        int count = 0;
        String stopped = "";
        boolean his = onRealDevice();
        String pkg = "";
        for (int turn = 0; turn < MAX_TURNS; turn++) {
            // read whatever is in front, and take the package from the screen itself: the gate needs to know it is
            // looking at a browser, and a package the caller hoped for would be a guess wearing a name
            Screen before = Live.read(svc, null);
            if (before == null) { stopped = "مش قادر أقرا الشاشة"; break; }
            // the service is widened for the read, so the window in front may not be the browser at all: a link
            // that opened another app, or an app he switched to mid-search. Reading it would put another app's
            // screen in the memory, so the walk stops here and says which app it saw (review, 15 December)
            if (!SafetyGate.browserPackage(before.pkg)) {
                stopped = "خرجت من المتصفح — وقفت";
                try { android.util.Log.i("INGOBIA_BROWSE", "left the browser: " + before.pkg); }
                catch (Throwable ignored) { }
                break;
            }
            try { android.util.Log.i("INGOBIA_BROWSE", "page=" + before.pkg + " nodes=" + before.nodes.size()); }
            catch (Throwable ignored) { }
            if (before.pkg != null && before.pkg.length() > 0) pkg = before.pkg;
            Browsing.Turn t = look(before, goal, pkg, store);
            if (t.stemA.length() > 0) {
                try { android.util.Log.i("INGOBIA_BROWSE", "stem match: " + t.stemA + " ~ " + t.stemB); }
                catch (Throwable ignored) { }
            }
            if (!t.step.go || t.step.step == null) { stopped = t.step.said; break; }
            String label = t.step.step.plan.element;
            String pageTitle = titleGuess(nodes(before));
            // one record per step, in the shape docs/INGOBIA-BRAIN-AR.md fixes: everything known before the press
            // is written, then the outcome and the screen after it, and the row is written once
            BrainStep row = brain == null ? null
                    : new BrainStep(chain, stepNo++, System.currentTimeMillis(), before.pkg, before.signature());
            if (row != null) {
                row.read(PageText.of(nodes(before))).his(goal);
                java.util.List<SafetyGate.Node> onPage = nodes(before);
                int touched = 0;
                for (int i = 0; i < onPage.size() && touched < BrainStep.MAX_NODES; i++) {
                    SafetyGate.Node n = onPage.get(i);
                    if (n == null || n.label.length() == 0) continue;
                    if (!n.clickable && !n.editable) continue;
                    row.touchable(n.id, n.label, n.editable ? "خانة" : "زرار");
                    if (touched < 12) {
                        int c = store == null ? 0 : store.links().count(goal, n.label);
                        row.option(c > 0 ? n.label + " (" + c + ")" : n.label);
                    }
                    touched++;
                }
                row.chose(label, t.step.step.plan.why);
            }
            Screen.Node target = find(before, label);
            if (target == null) { stopped = "مش لاقي «" + label + "» على الشاشة"; break; }
            Live.click(svc, target);
            sleep(SETTLE_MS);
            Screen after = Live.read(svc, null);
            int proof = StepProof.judge(shot(before, label), shot(after, label), null);
            if (row != null) {
                row.outcome(proof == StepProof.PROVED ? BrainStep.CONFIRMED : BrainStep.FAILED,
                        after == null ? "" : after.signature());
                row.version(ver);
                brain.add(row);
            }
            chosen = label;
            count = store == null ? 0 : store.links().count(goal, label);
            if (proof != StepProof.PROVED) { stopped = StepProof.said(proof); break; }
            Browsing.record(store, goal, label, proof, his);
        }
        String verdict = Browsing.verdict(store, chosen, count, stopped);
        if (brain != null) brain.trim();
        SafeLog.add("BROWSE", "VERDICT", chosen == null ? "NONE" : "CHOSE");
        // in the logcat too, not only in the app's own log: a run measured on a device has to be readable from the
        // device's log, or the report depends on someone opening the app and copying it by hand
        try {
            android.util.Log.i("INGOBIA_BROWSE", "chosen=" + (chosen == null ? "-" : chosen)
                    + " count=" + count + " verdict=" + verdict);
        } catch (Throwable ignored) { }
        return verdict;
    }

    /**
     * Deep search on the screen: the request, the search page, one result opened, the page read, one link further
     * in when the first page said little, and an answer made of sentences that were actually on those pages.
     *
     * <p>Nothing here invents: {@link Deep#answer} refuses an empty list, and every sentence carries its page. The
     * loop stops at {@link Deep#MAX_PAGES} pages because three pages that were read beat ten that were not.
     */
    public static String deep(AccessibilityService svc, String goal, LinkStore store, BrainLog brain, int ver) {
        // one loop for every kind of hand; see Loop and Hand. This method is the phone's entry into it.
        return Loop.deep(new AndroidHand(svc), goal, store, brain, ver, "chain-" + System.currentTimeMillis()).answer;
    }

    public static final String ASSISTANT_URL = "https://gemini.google.com/app";

    /** How long the assistant is given to answer. It is a conversation, not a page: it needs a few seconds to talk. */
    public static final long ASSISTANT_WAIT_MS = 45000;

    /**
     * The fast mode: a conversation with a search assistant, read as a source.
     *
     * <p>His rule, 22:04: the assistant is «مصدر بيانات زي أي مصدر تاني، مش يعتمد عليه كلام نهائي» - so what it says
     * comes back as claims with the assistant named as their source, exactly like a page's claims carry the page.
     * Nothing it says is treated as confirmed, and the answer still says where each sentence came from.
     *
     * <p>No key: the assistant is opened in the browser like any site, the request is typed into its field, and the
     * answer is read off the screen like any other text.
     */
    public static String fast(AccessibilityService svc, String goal, BrainLog brain, int ver, String chain) {
        return Loop.fast(new AndroidHand(svc), goal, brain, ver, chain).answer;
    }

    static Screen.Node firstField(Screen sc) {
        if (sc == null || sc.nodes == null) return null;
        for (int i = 0; i < sc.nodes.size(); i++) {
            Screen.Node n = sc.nodes.get(i);
            if (n != null && n.editable && n.visible) return n;
        }
        return null;
    }

    /** A control by any of these words. */
    static Screen.Node findAny(Screen sc, String... labels) {
        for (int i = 0; i < labels.length; i++) {
            Screen.Node n = find(sc, labels[i]);
            if (n != null) return n;
        }
        return null;
    }

    /** Whether this package is one of the browsers the gate knows. */
    static boolean browserPackage(String pkg) {
        return SafetyGate.browserPackage(pkg);
    }

    /** The screen as proof sees it: a fingerprint, and the control the step was about. */
    static StepProof.Shot shot(Screen sc, String label) {
        if (sc == null) return null;
        Screen.Node n = find(sc, label);
        return new StepProof.Shot(sc.signature(), n != null, n == null ? "" : n.label(), null);
    }

    static Screen.Node find(Screen sc, String label) {
        if (sc == null || sc.nodes == null || label == null) return null;
        String want = NameSlot.norm(Normalize.of(label));
        for (int i = 0; i < sc.nodes.size(); i++) {
            Screen.Node n = sc.nodes.get(i);
            if (n == null || !n.clickable) continue;
            if (NameSlot.norm(Normalize.of(n.label())).equals(want)) return n;
        }
        return null;
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
