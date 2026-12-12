package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * A sequence of steps that worked together, kept as one thing.
 *
 * <p>This is the honest version of "a skill that improves with use". It is not allowed to rewrite itself, and it
 * is only stored when it has earned it: every step in it separately confirmed, and the whole run clean with no
 * question asked and nothing corrected. Three limits, and each one is a way this goes wrong if it is missing:
 *
 * <ul>
 *   <li><b>Earned.</b> A sequence built out of steps that were not each confirmed is a guess about an app, and a
 *       guess that runs five taps deep is worse than one that runs one.</li>
 *   <li><b>Decaying.</b> A sequence that has not worked in a month is a guess about an app version that may no
 *       longer exist, so it stops being trusted on its own and becomes a lead to try with a fresh read.</li>
 *   <li><b>All or nothing.</b> A failure at any step demotes the whole composition. Dropping only the step that
 *       broke would leave a shorter sequence that was never the thing that worked.</li>
 * </ul>
 */
public final class Compose {

    /** How long a composition stays trusted without a clean run. */
    public static final long DECAY_MS = 30L * 24L * 60L * 60L * 1000L;

    public static final class Skill {
        public final String name;
        public final String[] steps;
        public final int cleanRuns;
        public final long lastOkMs;
        public final boolean confirmed;

        Skill(String name, String[] steps, int cleanRuns, long lastOkMs, boolean confirmed) {
            this.name = name == null ? "" : name;
            this.steps = steps == null ? new String[0] : steps;
            this.cleanRuns = cleanRuns;
            this.lastOkMs = lastOkMs;
            this.confirmed = confirmed && steps != null && steps.length >= 2;
        }

        /** Trusted only if it was confirmed, it has actually run clean at least once, and it has not gone stale. */
        public boolean usable(long now) {
            if (!confirmed || cleanRuns < 1) return false;
            return now - lastOkMs <= DECAY_MS;
        }

        public String line() {
            return name + " (" + steps.length + " خطوة، نجحت " + cleanRuns + " مرة)";
        }
    }

    /**
     * The app's own store, kept beside the other small stores the app writes. A composition that is not saved is
     * forgotten on the next restart, and one that is saved has to survive a restart to be worth keeping.
     */
    private static final String FILE = "compose.tsv";

    public static synchronized Compose skills(android.content.Context c) {
        try {
            java.io.File f = new java.io.File(c.getFilesDir(), FILE);
            if (!f.exists()) return new Compose();
            return load(new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8"));
        } catch (Throwable t) {
            return new Compose();
        }
    }

    public static synchronized void save(android.content.Context c, Compose skills) {
        try {
            java.io.File f = new java.io.File(c.getFilesDir(), FILE);
            java.io.FileOutputStream out = new java.io.FileOutputStream(f);
            try { out.write(skills.save().getBytes("UTF-8")); } finally { out.close(); }
        } catch (Throwable ignored) { }
    }

    private final List<Skill> skills = new ArrayList<Skill>();

    /**
     * Whether a run is even eligible to become a composition. Returns "" when it is, and the reason when it is
     * not, so the caller can log why a promising sequence was not kept rather than silently discarding it.
     */
    public static String eligible(String[] steps, boolean everyStepConfirmed, boolean asked, boolean corrected) {
        if (steps == null || steps.length < 2) return "خطوة واحدة مش تسلسل";
        if (!everyStepConfirmed) return "فيه خطوة مش متأكدة";
        if (asked) return "فيه سؤال في النص";
        if (corrected) return "فيه تصحيح في النص";
        return "";
    }

    /** Keep a run that earned it, or raise its clean count when the same sequence works again. */
    public Skill record(String[] steps, boolean everyStepConfirmed, boolean asked, boolean corrected,
                        long now, String name) {
        if (eligible(steps, everyStepConfirmed, asked, corrected).length() > 0) return null;
        String key = key(steps);
        for (int i = 0; i < skills.size(); i++) {
            Skill s = skills.get(i);
            if (key(s.steps).equals(key)) {
                Skill better = new Skill(s.name, s.steps, s.cleanRuns + 1, now, true);
                skills.set(i, better);
                return better;
            }
        }
        Skill s = new Skill(name == null || name.length() == 0 ? key : name, steps, 1, now, true);
        skills.add(s);
        return s;
    }

    /**
     * A failure anywhere in the sequence demotes the whole thing: it stays as a lead with its count reset, never as
     * a trusted sequence with the broken step quietly removed.
     */
    public void failed(String[] steps, long now) {
        String key = key(steps);
        for (int i = 0; i < skills.size(); i++) {
            Skill s = skills.get(i);
            if (key(s.steps).equals(key)) {
                skills.set(i, new Skill(s.name, s.steps, 0, now, false));
                return;
            }
        }
    }

    public Skill get(String[] steps) {
        String key = key(steps);
        for (int i = 0; i < skills.size(); i++) if (key(skills.get(i).steps).equals(key)) return skills.get(i);
        return null;
    }

    public List<Skill> all() { return new ArrayList<Skill>(skills); }

    public int size() { return skills.size(); }

    /** Every sequence that may be used without a fresh look, which is the only thing a caller needs. */
    public List<Skill> usable(long now) {
        List<Skill> out = new ArrayList<Skill>();
        for (int i = 0; i < skills.size(); i++) if (skills.get(i).usable(now)) out.add(skills.get(i));
        return out;
    }

    static String key(String[] steps) {
        if (steps == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < steps.length; i++) {
            if (i > 0) b.append('>');
            b.append(steps[i] == null ? "" : steps[i].trim());
        }
        return b.toString();
    }

    public String save() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < skills.size(); i++) {
            Skill s = skills.get(i);
            if (!s.confirmed) continue;
            b.append(s.name).append('\t').append(s.cleanRuns).append('\t').append(s.lastOkMs).append('\t')
                    .append(key(s.steps)).append('\n');
        }
        return b.toString();
    }

    public static Compose load(String text) {
        Compose c = new Compose();
        if (text == null) return c;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String[] f = lines[i].split("\t", -1);
            if (f.length < 4) continue;
            int runs;
            long when;
            try { runs = Integer.parseInt(f[1].trim()); when = Long.parseLong(f[2].trim()); }
            catch (NumberFormatException e) { continue; }
            c.skills.add(new Skill(f[0], f[3].split(">"), runs, when, true));
        }
        return c;
    }
}
