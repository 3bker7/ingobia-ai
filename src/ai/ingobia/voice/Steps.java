package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * How this owner actually got something done, kept so the same path can be reused instead of guessed
 * again: the steps that worked for one action, in order, under the verb and what it acted on.
 * Storage and reading only. Nothing here decides, plans or runs a step. Plain Java, tested off the
 * device; one tab-separated line per attempt, appended, so a half-written file loses at most one line.
 */
public final class Steps {

    /** One attempt: the steps it went through, and whether the last step succeeded. */
    public static final class Run {
        public final long at;
        public final String verb;
        public final String target;
        public final boolean ok;
        public final List<String> steps;
        Run(long at, String verb, String target, boolean ok, List<String> steps) {
            this.at = at; this.verb = verb; this.target = target; this.ok = ok;
            this.steps = steps;
        }
        public String key() { return verb + "|" + target; }
        /** «1720... · CALL|mahmoud · ok · confirm > dial» */
        public String line() {
            StringBuilder sb = new StringBuilder();
            sb.append(at).append(" · ").append(key()).append(ok ? " · ok · " : " · failed · ");
            for (int i = 0; i < steps.size(); i++) {
                if (i > 0) sb.append(" > ");
                sb.append(steps.get(i));
            }
            return sb.toString();
        }
    }

    private static final int MAX_LINES = 500;
    private static final char TAB = '\t';

    private Steps() { }

    /** Writes down what one action went through. Never throws: losing a note must not break a command. */
    public static synchronized void learn(File file, Action a, boolean ok) {
        if (file == null || a == null) return;
        try {
            List<String> kept = new ArrayList<String>();
            List<Run> old = read(file, MAX_LINES - 1);
            for (int i = 0; i < old.size(); i++) kept.add(encode(old.get(i)));
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory()) parent.mkdirs();
            // the new history is written beside the old one and swapped in. Before this, the live file was
            // emptied the moment the write started, so a kill in between lost up to MAX_LINES of history -
            // the app forgetting where it had been, which is what it uses to walk a screen it has seen.
            File tmp = new File(file.getAbsolutePath() + ".new");
            FileOutputStream out = new FileOutputStream(tmp, false);
            try {
                out.write((encode(new Run(System.currentTimeMillis(), a.verb, a.target, ok, a.steps)) + "\n").getBytes("UTF-8"));
                for (int i = 0; i < kept.size(); i++) out.write((kept.get(i) + "\n").getBytes("UTF-8"));
                out.flush();
                out.getFD().sync();
            } finally {
                try { out.close(); } catch (IOException ignored) { }
            }
            if (!tmp.renameTo(file)) {
                if (file.exists() && !file.delete()) return;
                tmp.renameTo(file);
            }
        } catch (Throwable t) {
            Diagnostics.add("steps", "مش قادر يكتب", "", 0, "skip", t.getClass().getSimpleName());
        }
    }

    /** The most recent runs for one verb and target, newest first. Empty when it was never done. */
    public static synchronized List<Run> recall(File file, String verb, String target, int max) {
        List<Run> out = new ArrayList<Run>();
        if (file == null) return out;
        String v = verb == null ? "" : verb;
        String t = target == null ? "" : target;
        List<Run> all = read(file, MAX_LINES);
        for (int i = 0; i < all.size() && out.size() < max; i++) {
            Run r = all.get(i);
            if (v.equals(r.verb) && t.equals(r.target)) out.add(r);
        }
        return out;
    }

    /** The steps of the newest run that worked, or an empty list. This is what a planner would reuse. */
    public static synchronized List<String> bestSteps(File file, String verb, String target) {
        List<Run> runs = recall(file, verb, target, 20);
        for (int i = 0; i < runs.size(); i++) {
            if (runs.get(i).ok && !runs.get(i).steps.isEmpty()) return runs.get(i).steps;
        }
        return new ArrayList<String>();
    }

    private static String encode(Run r) {
        StringBuilder sb = new StringBuilder();
        sb.append(r.at).append(TAB).append(clean(r.verb)).append(TAB).append(clean(r.target))
          .append(TAB).append(r.ok ? "ok" : "fail").append(TAB);
        for (int i = 0; i < r.steps.size(); i++) {
            if (i > 0) sb.append(" > ");
            sb.append(clean(r.steps.get(i)));
        }
        return sb.toString();
    }

    private static List<Run> read(File file, int max) {
        List<Run> out = new ArrayList<Run>();
        if (file == null || !file.isFile()) return out;
        BufferedReader r = null;
        try {
            r = new BufferedReader(new FileReader(file));
            String line;
            while ((line = r.readLine()) != null && out.size() < max) {
                if (line.length() == 0) continue;
                String[] parts = line.split("\t", 5);
                if (parts.length < 5) continue;
                long at;
                try { at = Long.parseLong(parts[0].trim()); } catch (NumberFormatException bad) { continue; }
                List<String> steps = new ArrayList<String>();
                for (String s : parts[4].split(">")) {
                    String one = s.trim();
                    if (one.length() > 0) steps.add(one);
                }
                out.add(new Run(at, parts[1], parts[2], "ok".equals(parts[3].trim()), steps));
            }
        } catch (Throwable t) {
            Diagnostics.add("steps", "مش قادر يقرا", "", 0, "skip", t.getClass().getSimpleName());
        } finally {
            if (r != null) try { r.close(); } catch (IOException ignored) { }
        }
        return out;
    }

    private static String clean(String s) {
        if (s == null) return "?";
        return s.replace('\t', ' ').replace('\n', ' ').replace('>', '-').trim();
    }
}
