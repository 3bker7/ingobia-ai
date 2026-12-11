package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What the engine handed us, and what we made of it, kept so he can look at it himself.
 *
 * This is the page that turns his phone into the instrument: without it, every failure looks the same from
 * his side («البرنامج مش فاهم») and the only way to know whether the verb arrived intact is to guess. Each
 * request is one line: the words the engine produced, and the command we took from them, or that we took
 * nothing.
 *
 * Three verdicts, and the third is the honest one:
 *   understood  — the words produced a command
 *   refused     — the words produced nothing, and the app said so instead of guessing
 *   heard wrong — he corrected it, which is the only way the app can know it heard him wrong
 *
 * It lives on the phone and nowhere else: it is not in the diagnostics report, nothing sends it, and the
 * page says so at the top. If he wants anyone to see it, he copies it himself.
 */
public final class Heard {

    /** The last few requests: enough to see a pattern, short enough to read on one screen. */
    public static final int MAX = 20;

    public static final int UNDERSTOOD = 0, REFUSED = 1, WRONG = 2;

    public static final String HEAD = "ده اللي سمعته في آخر طلباتك — على تليفونك بس، ومش بيتبعت لحد";

    public static final class Entry {
        public final String said;
        public final String understood;
        public int verdict;
        Entry(String said, String understood, int verdict) {
            this.said = said == null ? "" : said;
            this.understood = understood == null ? "" : understood;
            this.verdict = verdict;
        }
    }

    private static final List<Entry> LIST = new ArrayList<Entry>();

    private Heard() { }

    /** One request as it was heard. An empty command means we understood nothing from it. */
    public static void add(String said, String command) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return;
        String c = command == null ? "" : command.trim();
        synchronized (LIST) {
            if (LIST.size() >= MAX) LIST.remove(0);
            LIST.add(new Entry(s, c, c.length() == 0 ? REFUSED : UNDERSTOOD));
        }
    }

    /** He corrected the newest one: that is the app learning it heard him wrong, not that it refused. */
    public static void wrong() {
        synchronized (LIST) {
            if (LIST.isEmpty()) return;
            LIST.get(LIST.size() - 1).verdict = WRONG;
        }
    }

    public static List<Entry> all() {
        synchronized (LIST) { return new ArrayList<Entry>(LIST); }
    }

    public static int count() {
        synchronized (LIST) { return LIST.size(); }
    }

    public static void clear() {
        synchronized (LIST) { LIST.clear(); }
    }

    /** One line, in his language: what was heard, then what came of it. */
    public static String line(Entry e) {
        if (e == null) return "";
        String heard = "«" + e.said + "»";
        if (e.verdict == WRONG) {
            return heard + " — فهمت: " + plain(e.understood) + " — وده كان سمع غلط";
        }
        if (e.verdict == REFUSED) return heard + " — مفهمتش حاجة، وقلتلك كده";
        return heard + " — فهمت: " + plain(e.understood);
    }

    /** The whole page: a heading that says where it lives, then the lines, newest last. */
    public static String page() {
        StringBuilder sb = new StringBuilder(HEAD).append('\n');
        List<Entry> l = all();
        if (l.isEmpty()) return sb.append("لسه مسمعتش حاجة من أول ما فتحت البرنامج").toString();
        for (int i = 0; i < l.size(); i++) sb.append('\n').append(line(l.get(i)));
        return sb.toString();
    }

    /** The command in his words, so the page is readable without knowing the codes. */
    public static String plain(String command) {
        if (command == null || command.length() == 0) return "ولا حاجة";
        if ("CALL".equals(command)) return "اتصال";
        if ("OPEN".equals(command)) return "فتح برنامج";
        if ("SEND".equals(command) || "WA_MESSAGE".equals(command)) return "رسالة";
        if ("SEARCH".equals(command)) return "بحث";
        if ("STATUS".equals(command) || "WA_STATUS".equals(command)) return "حالة";
        if ("REMIND".equals(command)) return "تذكير";
        if ("ALARM".equals(command)) return "منبه";
        if ("TORCH".equals(command)) return "النور";
        if ("NOTE".equals(command)) return "ملاحظة";
        if ("TIMER".equals(command)) return "مؤقت";
        if ("CALC".equals(command)) return "حساب";
        if ("VOLUME".equals(command)) return "الصوت";
        if ("CALENDAR".equals(command)) return "موعد";
        return command;
    }

    /** Saved as one line per request: verdict, what was heard, what was understood. */
    public static String encode() {
        StringBuilder sb = new StringBuilder();
        List<Entry> l = all();
        for (int i = 0; i < l.size(); i++) {
            Entry e = l.get(i);
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.verdict).append('\t').append(one(e.said)).append('\t').append(one(e.understood));
        }
        return sb.toString();
    }

    /** Reads what was saved. A broken line is skipped rather than throwing away the rest. */
    public static void load(String saved) {
        synchronized (LIST) { LIST.clear(); }
        if (saved == null || saved.trim().length() == 0) return;
        String[] lines = saved.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String[] f = lines[i].split("\t", -1);
            if (f.length < 3) continue;
            int verdict;
            try { verdict = Integer.parseInt(f[0].trim()); } catch (Throwable t) { continue; }
            if (verdict < 0 || verdict > WRONG) verdict = UNDERSTOOD;
            synchronized (LIST) {
                if (LIST.size() >= MAX) LIST.remove(0);
                LIST.add(new Entry(f[1], f[2], verdict));
            }
        }
    }

    private static String one(String s) { return s == null ? "" : s.replace('\t', ' ').replace('\n', ' '); }
}
