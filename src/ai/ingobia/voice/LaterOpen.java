package ai.ingobia.voice;

import java.util.HashMap;
import java.util.Map;

/**
 * «شغل البنترست بكرة الصبح»: an open at a time to come.
 *
 * <p>The app does not open an app later - it has no way to be sure it is awake and allowed at that hour, and a screen
 * that opens by itself at 7 in the morning is not what a man asking for it expects to see. Until 21 December the
 * answer was a flat «مش بعرف أعملها في وقت جاي — أعملها دلوقتي لو تحب», and it was the biggest single bucket of
 * refusals in the eighth seed: 34 rows.
 *
 * <p>Main's instruction, 21 December: do not turn it into a reminder silently. Offer once, in these words - «أقدر
 * أفكرك تفتحه، مش أفتحه لوحدي — أعمل كده؟» - and record his answer PER APP. After the first time, the answer is
 * applied without asking again: an app he said yes about is offered a reminder straight away, and an app he said no
 * about is left alone with the plain refusal. Nothing here opens anything: a reminder rings, and he opens the app.
 */
public final class LaterOpen {

    /** How long the offer waits for an answer. */
    public static final long LIFE_MS = 90000L;

    private static final Map<String, Boolean> answers = new HashMap<String, Boolean>();
    private static String waitingApp;
    private static String waitingWhen;
    private static long at;

    private LaterOpen() { }

    /** The app named in a command that opens at a time to come, or "" when the sentence is not that shape. */
    public static String app(Command c) {
        if (c == null || c.type != Command.OPEN_APP) return "";
        String t = c.target == null ? "" : c.target.trim();
        if (t.length() == 0) return "";
        // a switch of the phone is not an app to be reminded about: «شغل الفلاش بكرة» is a torch condition, not a
        // reminder to open the torch
        if (Capability.handles(t)) return "";
        return t;
    }

    /** What he hears the first time, for this app. */
    public static String offer(String app, String when) {
        String name = app == null ? "" : app.trim();
        String time = when == null ? "" : when.trim();
        if (name.length() == 0) return "أقدر أفكرك تفتحه، مش أفتحه لوحدي — أعمل كده؟";
        return "أقدر أفكرك تفتح " + name + (time.length() > 0 ? " " + time : "")
                + "، مش أفتحه لوحدي — أعمل كده؟";
    }

    /** What he hears after he said yes: exactly what was set, with the time in it. */
    public static String setLine(String app, String when) {
        String name = app == null ? "" : app.trim();
        String time = when == null ? "" : when.trim();
        return "حطيت تذكير: افتح " + name + (time.length() > 0 ? " " + time : "");
    }

    /** What he hears after he said no the first time: the plain refusal, and nothing is set. */
    public static final String NO = "ماشي — مش هفتحه ولا هفكرك. قوللي لو غيرت رأيك";

    /** Whether this app has been answered before, so the question is not asked twice. */
    public static synchronized boolean answered(String app) {
        return app != null && answers.containsKey(app.trim());
    }

    /** His answer for this app, once it is known. */
    public static synchronized boolean saysYes(String app) {
        Boolean b = app == null ? null : answers.get(app.trim());
        return b != null && b.booleanValue();
    }

    /** Records his answer for this app. From now on the offer is not repeated for it. */
    public static synchronized void record(String app, boolean yes) {
        if (app != null && app.trim().length() > 0) answers.put(app.trim(), Boolean.valueOf(yes));
    }

    /** The offer waiting for an answer, with the words that named the time, or null. */
    public static synchronized String[] pending(long now) {
        if (waitingApp == null) return null;
        if (now - at > LIFE_MS) { waitingApp = null; waitingWhen = null; return null; }
        return new String[]{waitingApp, waitingWhen};
    }

    /** Keeps the offer and returns what he hears. */
    public static synchronized String ask(String app, String when, long now) {
        waitingApp = app;
        waitingWhen = when;
        at = now;
        return offer(app, when);
    }

    /** The offer, once: the answer is spent whether it was a yes or a no. */
    public static synchronized String[] take() {
        String[] r = waitingApp == null ? null : new String[]{waitingApp, waitingWhen};
        waitingApp = null;
        waitingWhen = null;
        return r;
    }

    public static synchronized void clear() {
        waitingApp = null;
        waitingWhen = null;
    }
}
