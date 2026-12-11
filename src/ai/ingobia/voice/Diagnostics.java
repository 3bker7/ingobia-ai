package ai.ingobia.voice;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * One ordered record of what the voice path did: when, which stage, which engine, what text, how long,
 * what was decided and why. Plain Java, so every rule below can be checked without a phone.
 * The screen shows the newest lines; nothing in the app is allowed to swallow a failure silently.
 */
public final class Diagnostics {

    public static final class Event {
        public final long at;
        public final String stage;
        public final String engine;
        public final String text;
        public final long ms;
        public final String decision;
        public final String reason;
        Event(long at, String stage, String engine, String text, long ms, String decision, String reason) {
            this.at = at; this.stage = stage; this.engine = engine; this.text = text;
            this.ms = ms; this.decision = decision; this.reason = reason;
        }
        /** «16:05:12 · listening · vosk · «اتصل على محمود» · 380ms · accept · ok» */
        public String line() {
            SimpleDateFormat f = new SimpleDateFormat("HH:mm:ss", Locale.US);
            StringBuilder sb = new StringBuilder();
            sb.append(f.format(new Date(at))).append(" · ").append(stage);
            if (engine != null && engine.length() > 0) sb.append(" · ").append(engine);
            if (text != null && text.length() > 0) sb.append(" · «").append(text).append("»");
            if (ms > 0) sb.append(" · ").append(ms).append("ms");
            if (decision != null && decision.length() > 0) sb.append(" · ").append(decision);
            if (reason != null && reason.length() > 0) sb.append(" · ").append(reason);
            return sb.toString();
        }
    }

    public interface Sink {
        void onEvent(Event e);
    }

    private static final int KEEP = 200;
    private static final List<Event> events = new ArrayList<Event>();
    private static final List<Sink> sinks = new ArrayList<Sink>();

    private Diagnostics() { }

    public static synchronized void add(String stage, String engine, String text, long ms, String decision, String reason) {
        Event e = new Event(System.currentTimeMillis(), stage == null ? "?" : stage,
                engine == null ? "" : engine, text == null ? "" : text, ms,
                decision == null ? "" : decision, reason == null ? "" : reason);
        events.add(e);
        if (events.size() > KEEP) events.remove(0);
        for (int i = 0; i < sinks.size(); i++) {
            try { sinks.get(i).onEvent(e); } catch (Throwable ignored) { }
        }
    }

    public static void add(String stage, String reason) { add(stage, "", "", 0, "", reason); }

    /** What the owner meant, before anything was chosen. */
    public static void intent(String engine, String text, String reason) {
        add("intent", engine, text, 0, "hear", reason);
    }

    /** The plan: one action today, a list later. The whole plan is written down, not just the first. */
    public static void plan(String engine, int actions, String line) {
        add("plan", engine, line, 0, actions + " action", "");
    }

    /** One step of one action: what it tried and whether it worked. */
    public static void step(String engine, String action, String step, boolean ok, String reason) {
        add("step", engine, action + " · " + step, 0, ok ? "ok" : "failed", reason);
    }


    public static synchronized void watch(Sink s) {
        if (s != null && !sinks.contains(s)) sinks.add(s);
    }

    public static synchronized void unwatch(Sink s) { sinks.remove(s); }

    /** Newest first, at most n lines: exactly what «آخر الأخطاء» shows. */
    public static synchronized List<String> tail(int n) {
        List<String> out = new ArrayList<String>();
        for (int i = events.size() - 1; i >= 0 && out.size() < n; i--) out.add(events.get(i).line());
        return out;
    }

    public static synchronized int count() { return events.size(); }

    public static synchronized void clear() { events.clear(); }
}
