package ai.ingobia.voice;

import android.accessibilityservice.AccessibilityService;

import java.util.List;

/**
 * The phone's hand: the accessibility tree for reading, a real touch for pressing.
 *
 * <p>This is the only class in the browsing stack that knows it is on Android. Everything above it - {@link Loop},
 * {@link Browsing}, {@link Walker}, {@link Deep}, {@link Memory} - is pure, so the same loop runs on a computer with a
 * different {@link Hand} behind it and nothing else changes. His rule, 14 December 22:06.
 */
public final class AndroidHand implements Hand {

    private final AccessibilityService svc;

    public AndroidHand(AccessibilityService svc) {
        this.svc = svc;
    }

    @Override
    public Seen read() {
        Screen sc = Live.read(svc, null);
        if (sc == null) return null;
        List<SafetyGate.Node> nodes = Browser.nodes(sc);
        return new Seen(sc.pkg, Browser.titleGuess(nodes), PageText.of(nodes), sc.signature(), nodes);
    }

    @Override
    public boolean press(String label) {
        if (label == null || label.length() == 0) return false;
        Screen sc = Live.read(svc, null);
        if (sc == null) return false;
        Screen.Node pick = find(sc.nodes, label, true);
        if (pick == null) pick = find(sc.nodes, label, false);
        if (pick == null) return false;
        if (Live.click(svc, pick) == Touch.OK) return true;
        // no view id to click: a real touch on the control's middle, which is what a person does. Nothing here posts
        // a form or talks to an endpoint; his rule, 14 December 18:27.
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final int[] result = {Touch.NO_SCREEN};
        Live.tap(svc, sc.pkg, pick.cx(), pick.cy(), new Live.Done() {
            public void done(int r) {
                result[0] = r;
                latch.countDown();
            }
        });
        try {
            latch.await(6, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        return result[0] == Touch.OK;
    }

    @Override
    public boolean type(String label, String text) {
        if (text == null) return false;
        Screen sc = Live.read(svc, null);
        if (sc == null) return false;
        Screen.Node target = null;
        for (int i = 0; i < sc.nodes.size(); i++) {
            Screen.Node n = sc.nodes.get(i);
            if (!n.editable) continue;
            if (label == null || label.length() == 0 || WordMatch.is(n.label(), label) || WordMatch.has(n.label(), label)) {
                target = n;
                break;
            }
            if (target == null) target = n;   // the only field on the page is the field
        }
        if (target == null) return false;
        return Live.type(svc, target, text) == Touch.OK;
    }

    @Override
    public boolean back() {
        try {
            return svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public boolean enter() {
        Screen sc = Live.read(svc, null);
        if (sc == null) return false;
        Screen.Node target = null;
        for (int i = 0; i < sc.nodes.size(); i++) {
            if (sc.nodes.get(i).editable) { target = sc.nodes.get(i); break; }
        }
        if (target == null) return false;
        // the field's own Enter: the text is set again with a newline at the end, which is what submits a web
        // composer with no button. Measured on the computer, not yet on his phone.
        return Live.type(svc, target, target.text + "\n") == Touch.OK;
    }

    @Override
    public void settle(long ms) {
        if (ms > 0) android.os.SystemClock.sleep(ms);
    }

    static Screen.Node find(List<Screen.Node> nodes, String label, boolean clickableOnly) {
        if (nodes == null) return null;
        for (int i = 0; i < nodes.size(); i++) {
            Screen.Node n = nodes.get(i);
            if (clickableOnly && !n.clickable) continue;
            if (WordMatch.is(n.label(), label) || WordMatch.has(n.label(), label)) return n;
        }
        return null;
    }
}
