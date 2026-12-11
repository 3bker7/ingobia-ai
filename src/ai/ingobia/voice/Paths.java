package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The named paths into the three apps we are starting with, as data. A step whose label has not been read
 * off his phone is a PLACEHOLDER, marked as such, and a path containing one is refused with the step that
 * needs capturing. A guessed label never enters the map as if it were learned.
 */
public final class Paths {

    private Paths() { }

    public static final class Step {
        public final int index;
        public final String label;
        public final boolean learned;
        Step(int index, String label, boolean learned) { this.index = index; this.label = label; this.learned = learned; }
    }

    public static final class Path {
        public final String pkg;
        public final String goal;
        public final List<Step> steps = new ArrayList<Step>();
        Path(String pkg, String goal) { this.pkg = pkg; this.goal = goal; }
        /** The first step whose label is still a placeholder, or null when the whole path was captured. */
        public Step firstUnlearned() {
            for (int i = 0; i < steps.size(); i++) if (!steps.get(i).learned) return steps.get(i);
            return null;
        }
        public boolean ready() { return !steps.isEmpty() && firstUnlearned() == null; }
    }

    public final List<Path> paths = new ArrayList<Path>();

    public static Paths parse(String text) {
        Paths out = new Paths();
        if (text == null) return out;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (!f[0].equals("PATH") || f.length < 6) continue;
            Path p = out.find(f[1].trim(), f[2].trim());
            if (p == null) { p = new Path(f[1].trim(), f[2].trim()); out.paths.add(p); }
            int idx;
            try { idx = Integer.parseInt(f[3].trim()); } catch (Throwable t) { continue; }
            p.steps.add(new Step(idx, f[4].trim(), "1".equals(f[5].trim())));
        }
        return out;
    }

    public Path find(String pkg, String goal) {
        for (int i = 0; i < paths.size(); i++) {
            Path p = paths.get(i);
            if (p.pkg.equals(pkg) && p.goal.equals(goal)) return p;
        }
        return null;
    }

    /** What to say when the path cannot run yet: which app, which goal, which step needs a capture. */
    public static String whyNot(Path p) {
        if (p == null) return "المسار ده مش موجود عندي";
        if (p.steps.isEmpty()) return "المسار ده فاضي";
        Step s = p.firstUnlearned();
        if (s == null) return "";
        return "محتاج أشوف شاشة «" + p.goal + "» على تليفونك الأول — الخطوة "
                + Calc.toArabicDigits(String.valueOf(s.index)) + " لسه مش متعلمة";
    }
}
