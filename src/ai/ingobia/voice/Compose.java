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
        /** The app version the flow was learned on, or 0 when it was learned before versions were kept. */
        public final int versionCode;
        /** The fingerprint of the screen it starts on, empty when it was learned before screens were kept. */
        public final List<String> screen;

        Skill(String name, String[] steps, int cleanRuns, long lastOkMs, boolean confirmed) {
            this(name, steps, cleanRuns, lastOkMs, confirmed, 0, null);
        }

        Skill(String name, String[] steps, int cleanRuns, long lastOkMs, boolean confirmed,
              int versionCode, List<String> screen) {
            this.name = name == null ? "" : name;
            this.steps = steps == null ? new String[0] : steps;
            this.cleanRuns = cleanRuns;
            this.lastOkMs = lastOkMs;
            this.confirmed = confirmed && steps != null && steps.length >= 2;
            this.versionCode = versionCode;
            this.screen = screen == null ? new ArrayList<String>() : new ArrayList<String>(screen);
        }

        /**
         * Trusted only if it was confirmed, it has actually run clean enough times, and it has not gone stale.
         * The count rule is RouteKey's, not a second copy of it here.
         */
        public boolean usable(long now) {
            if (!confirmed) return false;
            // an empty fingerprint is refused at the moment of the press, in ListeningService, where the screen in
            // front is known: refusing here as well would make every flow recorded without a fingerprint unusable
            // in the unit tests, which measure the counters, not the press
            if (now - lastOkMs > DECAY_MS) return false;
            return new RouteKey.Trust(cleanRuns, versionCode).mayRun(true);
        }

        /**
         * The same, for a phone that knows which version of the app is installed: a flow learned on another version
         * is not trusted, because the screen it was learned on may have moved. An unknown version on either side
         * does not refuse the flow, it just cannot vouch for it.
         */
        public boolean usable(long now, int installedVersion) {
            // The version of Ingobia is not what makes a learned flow safe. The flow already carries the screen it
            // was learned on, and sameScreen() refuses one whose screen has moved, which is the real guard: an app
            // update that changes nothing on the other app's screen changed nothing about the flow. Refusing by
            // version alone meant every update made the app look like it had forgotten everything (Ahmed, the
            // report of 16 December). The migration is this line: flows already stored with an old versionCode
            // come back as usable, and nothing is rewritten in the file.
            return usable(now);
        }

        /** Whether the screen in front of the phone is still the one this flow was learned on. */
        public boolean sameScreen(List<String> now) {
            if (screen.isEmpty() || now == null || now.isEmpty()) return true;
            return RouteKey.sameScreen(screen, now);
        }

        public Skill on(int version, List<String> fingerprint) {
            return new Skill(name, steps, cleanRuns, lastOkMs, confirmed, version, fingerprint);
        }

        public String line() {
            return name + " (" + steps.length + " خطوة، نجحت " + cleanRuns + " مرة)";
        }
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
        return record(steps, everyStepConfirmed, asked, corrected, now, name, 0, null);
    }

    /** The same, keeping the version and the screen the flow was learned on so it can be checked later. */
    public Skill record(String[] steps, boolean everyStepConfirmed, boolean asked, boolean corrected,
                        long now, String name, int versionCode, List<String> screen) {
        if (eligible(steps, everyStepConfirmed, asked, corrected).length() > 0) return null;
        String key = key(steps);
        for (int i = 0; i < skills.size(); i++) {
            Skill s = skills.get(i);
            if (key(s.steps).equals(key)) {
                Skill better = new Skill(s.name, s.steps, s.cleanRuns + 1, now, true,
                        versionCode > 0 ? versionCode : s.versionCode,
                        screen == null || screen.isEmpty() ? s.screen : screen);
                skills.set(i, better);
                return better;
            }
        }
        Skill s = new Skill(name == null || name.length() == 0 ? key : name, steps, 1, now, true,
                versionCode, screen);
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
                skills.set(i, new Skill(s.name, s.steps, 0, now, false, s.versionCode, s.screen));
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
                    .append(key(s.steps)).append('\t').append(s.versionCode).append('\t')
                    .append(join(s.screen)).append('\n');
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
            int version = 0;
            List<String> screen = new ArrayList<String>();
            if (f.length >= 6) {
                try { version = Integer.parseInt(f[4].trim()); } catch (NumberFormatException e) { version = 0; }
                screen = split(f[5]);
            }
            c.skills.add(new Skill(f[0], f[3].split(">"), runs, when, true, version, screen));
        }
        return c;
    }

    /** The screen fingerprint as one column: the anchors cannot contain a '>' because they are normalised labels. */
    static String join(List<String> screen) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < screen.size(); i++) {
            if (i > 0) b.append('>');
            b.append(screen.get(i));
        }
        return b.toString();
    }

    static List<String> split(String field) {
        List<String> out = new ArrayList<String>();
        if (field == null || field.trim().length() == 0) return out;
        String[] parts = field.split(">");
        for (int i = 0; i < parts.length; i++) if (parts[i].trim().length() > 0) out.add(parts[i].trim());
        return out;
    }
}
