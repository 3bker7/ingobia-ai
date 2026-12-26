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

    /**
     * The name to say back: the one he said when the table knows it, the name the table does know when what he said
     * is a mangled form of it, and nothing when the table knows neither.
     *
     * <p>Main, 26 December: «السطر يقول اللي فهمه، مش اللي سمعه». The offer repeated the misheard word - «أقدر أفكرك
     * تفتح الذواتساب» - so a man heard the app read back a word that is not a program, in 38 of the 84 offer lines
     * the sweep found (measured 26 December over the 24 measured sets). The recogniser's mistake is the app's to
     * carry, not his to read: the table's own name is said when the word is one or two letters from it, and when
     * nothing is that close the offer says no name at all rather than a word it did not understand.
     */
    public static String spoken(String said) {
        String name = said == null ? "" : said.trim();
        if (name.length() == 0) return "";
        if (!KnownApps.loaded()) return name;
        String[] w = name.split("\\s+");
        for (int i = 0; i < w.length && i < 3; i++) {
            String n = KnownApps.namedFrom(w, i);
            if (n.length() > 0) return n;
        }
        for (int i = 0; i < w.length && i < 3; i++) {
            String c = KnownApps.close(w[i]);
            if (c != null && c.length() > 0) return c;
        }
        return "";
    }

    /** What he hears the first time, for this app. */
    public static String offer(String app, String when) {
        String name = spoken(app);
        String time = when == null ? "" : when.trim();
        // the parser can keep the time inside the target: «الفيسبوك بكرة الصبح» is the app plus when it is. Said
        // back as it came, the offer repeated the time twice - «… تفتح الفيسبوك بكرة الصبح بكرة الصبح …» - which is
        // the kind of sentence that makes the app sound broken while it is doing the right thing (21 December).
        if (time.length() > 0 && name.endsWith(time)) {
            name = name.substring(0, name.length() - time.length()).trim();
        }
        if (name.length() == 0) return "أقدر أفكرك تفتحه، مش أفتحه لوحدي — أعمل كده؟";
        return "أقدر أفكرك تفتح " + name + (time.length() > 0 ? " " + time : "")
                + "، مش أفتحه لوحدي — أعمل كده؟";
    }

    /** What he hears after he said yes: exactly what was set, with the time in it. */
    public static String setLine(String app, String when) {
        String name = spoken(app);
        String time = when == null ? "" : when.trim();
        return "حطيت تذكير: افتح " + name + (time.length() > 0 ? " " + time : "");
    }

    /**
     * The words in the sentence that name the time to come, so the offer and the reminder say them back:
     * «شغل البنترست بكرة الصبح» is «بكرة الصبح». It lives here, not in the service, so the measurement's mirror
     * reads the same words the phone says (21 December: the mirror and the service drifting apart is how the offer
     * showed up as a refusal for a whole day of numbers).
     */
    public static String whenOf(String said) {
        if (said == null) return "";
        String[] w = said.trim().split("\\s+");
        StringBuilder b = new StringBuilder();
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (int i = 0; i < w.length; i++) {
            String t = NameSlot.norm(Normalize.of(w[i]));
            // «بعد ما أرجع» is a time to come that names an event, not a clock: the words go back to him whole
            if (t.equals(NameSlot.norm(Normalize.of("بعد"))) && i + 2 < w.length
                    && NameSlot.norm(Normalize.of(w[i + 1])).equals(NameSlot.norm(Normalize.of("ما")))
                    && isAfterVerb(NameSlot.norm(Normalize.of(w[i + 2])))) {
                String chunk = "بعد ما " + w[i + 2];
                if (seen.add(NameSlot.norm(Normalize.of(chunk)))) { if (b.length() > 0) b.append(' '); b.append(chunk); }
                i += 2;
                continue;
            }
            boolean future = false;
            for (int k = 0; k < NextTime.WORDS.length && !future; k++) {
                String[] ph = NextTime.WORDS[k].split(" ");
                if (ph.length == 1) {
                    future = t.equals(NameSlot.norm(Normalize.of(ph[0])));
                } else if (i + ph.length <= w.length) {
                    StringBuilder j = new StringBuilder();
                    for (int q = 0; q < ph.length; q++) {
                        if (q > 0) j.append(' ');
                        j.append(NameSlot.norm(Normalize.of(w[i + q])));
                    }
                    future = j.toString().equals(NameSlot.norm(Normalize.of(NextTime.WORDS[k])));
                }
            }
            for (int d = 0; d < DAYPART.length && !future; d++) {
                future = t.equals(NameSlot.norm(Normalize.of(DAYPART[d])));
            }
            if (future && seen.add(t)) {
                if (b.length() > 0) b.append(' ');
                b.append(w[i]);
            }
        }
        return b.length() > 0 ? b.toString() : "بكرة";
    }

    /** The day-parts he names with the time: «بكرة الصبح», «بعد ما أرجع بليل». */
    static final String[] DAYPART = {"الصبح", "بليل", "بالليل", "العصر"};

    static boolean isAfterVerb(String t) {
        for (int i = 0; i < NextTime.AFTER.length; i++) {
            if (t.equals(NameSlot.norm(Normalize.of(NextTime.AFTER[i])))) return true;
        }
        return false;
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
