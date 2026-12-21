package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * A learned fact the app may act on, and the evidence it rests on.
 *
 * An entry without evidence is not knowledge, it is a guess with a name, so this class refuses to hand one out:
 * `usable()` is false and `why()` says what is missing. That is the runtime half of the rule the build-time
 * audit (tools/kb_audit.py) enforces on the file.
 *
 * Evidence is bound, not summarised: each record names where it came from, when, which app version, the exact
 * signature that was on screen, and what was seen. A record that cannot name all five is not evidence.
 */
public final class KnowledgeBase {

    /** Where an evidence record came from. The audit accepts the same four words. */
    public static final String VENDOR = "vendor";
    public static final String RECORDING = "recording";
    public static final String RUN = "run";
    public static final String MODEL = "model";

    public static final class Evidence {
        public final String source, observedAt, appVersion, signature, what;

        public Evidence(String source, String observedAt, String appVersion, String signature, String what) {
            this.source = source;
            this.observedAt = observedAt;
            this.appVersion = appVersion;
            this.signature = signature;
            this.what = what;
        }

        public boolean complete() {
            return filled(source) && filled(observedAt) && filled(appVersion)
                    && filled(signature) && filled(what);
        }

        public boolean knownSource() {
            if (source == null) return false;
            String s = source.trim().toLowerCase(java.util.Locale.ROOT);
            return s.equals(VENDOR) || s.equals(RECORDING) || s.equals(RUN) || s.equals(MODEL);
        }
    }

    public static final class Entry {
        public final String id, value;
        public final double confidence;
        public final List<Evidence> evidence;

        public Entry(String id, String value, double confidence, List<Evidence> evidence) {
            this.id = id;
            this.value = value;
            this.confidence = confidence;
            this.evidence = evidence == null ? new ArrayList<Evidence>() : evidence;
        }
    }

    private KnowledgeBase() { }

    /**
     * Why this entry may not be used, or null when it may. A model-only entry is never usable: the model may
     * propose, it may not be the thing that makes a fact true.
     */
    public static String why(Entry e) {
        if (e == null) return "no entry";
        if (!filled(e.id)) return "an entry with no id cannot be traced";
        if (!filled(e.value)) return "an entry with no value says nothing";
        if (e.evidence.isEmpty()) return "no evidence at all";
        boolean real = false;
        for (Evidence ev : e.evidence) {
            if (ev == null) return "an empty evidence record";
            if (!ev.complete()) return "evidence that does not name source, date, version, signature and what was seen";
            if (!ev.knownSource()) return "evidence from an unknown source: " + ev.source;
            if (!MODEL.equals(ev.source.trim().toLowerCase(java.util.Locale.ROOT))) real = true;
        }
        if (!real) return "the model is the only evidence";
        if (e.confidence <= 0.0) return "confidence " + e.confidence + " means it is not believed";
        return null;
    }

    public static boolean usable(Entry e) {
        return why(e) == null;
    }

    /** The value, or null. Callers must treat null as "I do not know", never as a default. */
    public static String value(Entry e) {
        return usable(e) ? e.value : null;
    }

    /** One line for the decision log: what was used, or why nothing was. */
    public static String line(Entry e) {
        String bad = why(e);
        if (bad == null) {
            return "kb " + e.id + " -> used (confidence " + e.confidence + ", " + e.evidence.size()
                    + " evidence record" + (e.evidence.size() == 1 ? "" : "s") + ")";
        }
        return "kb " + (e == null ? "<null>" : e.id) + " -> not used (" + bad + ")";
    }

    private static boolean filled(String s) {
        return s != null && s.trim().length() > 0;
    }
}
