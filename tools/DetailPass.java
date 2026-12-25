import ai.ingobia.voice.When;
import ai.ingobia.voice.Every;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The detail set, graded one axis at a time.
 *
 * <p>main's rule, 23 December: a number that says «قرأ الطلب صح» for both «حط منبه ٧ الصبح» and «حط منبه ٨ الصبح» cannot
 * say whether the hour was read right. Each axis gets its own column, and a wrong value is wrong - not a question and
 * not a partial success.
 *
 * <p>Three columns per axis: right (the detail carries the value the sentence named), wrong (it carries a different
 * value - the dangerous one), and asked (the app asked instead of acting; safe, and counted apart).
 */
public class DetailPass {


    /** «2026-01-31T10:00» as an instant, in the phone's own time zone. */
    static long instant(String s) {
        try {
            return new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm").parse(s).getTime();
        } catch (Exception e) { return 0; }
    }

    /** An instant as «2026-02-28 10:00», the way a calendar row writes what it wants. */
    static String stamp(long at) {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date(at));
    }

    /** The instant the length rows are measured from, so their numbers do not move with the clock. */
    static final long LENGTH_NOW = 1766000000000L;

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        // a fixed clock, so a day can be graded: 23 December 2026, eleven at night, Cairo
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 23, 23, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        String path = a.length > 0 ? a[0] : "data/corpus/detail.tsv";
        Map<String, int[]> byAxis = new LinkedHashMap<String, int[]>();
        List<String> wrongs = new ArrayList<String>();
        List<String> asks = new ArrayList<String>();
        int n = 0;
        for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String axis = f[0].trim(), said = f[1].trim(), want = f[2].trim();
            n++;
            int[] c = byAxis.get(axis);
            if (c == null) { c = new int[3]; byAxis.put(axis, c); }
            // THE COMPOUND AXIS (found 25 December): two requests in one sentence, and the app answers them one at a
            // time instead of running half of what he asked. The row wants «SPLIT».
            if ("compound".equals(axis)) {
                String d0 = ShippedPath.detail(said);
                // the app names the halves when it can and says plainly that it could not when it cannot; both are
                // the split question, and both come before any detail question (main, 25 December)
                if (d0.startsWith("ask=ده طلبين") || d0.startsWith("ask=الجملة دي فيها أكتر من طلب")) c[0]++;
                else { c[1]++; wrongs.add(axis + " | «" + said + "» must be answered as two requests, got «" + d0 + "»"); }
                continue;
            }
            // THE CHAIN AXIS (main, 25 December): a repeating reminder is a series, and the day he named has to survive
            // every short month. The row is «start>anchor|d1,d2,d3,...»: the first date is what the sentence resolves
            // to, and the rest are the next fires counted from the anchor, not from the fire before them.
            if ("chain".equals(axis)) {
                int gt = want.indexOf('>');
                String startText = gt < 0 ? "" : want.substring(0, gt);
                String rest = gt < 0 ? "" : want.substring(gt + 1).trim();
                int bar = rest.indexOf('|');
                String anchorText = bar < 0 ? "" : rest.substring(0, bar).trim();
                String[] dates = (bar < 0 ? "" : rest.substring(bar + 1)).split(",");
                When.Out o = startText.length() == 0 ? null : When.resolve(said, instant(startText));
                if (o == null || o.at <= 0) {
                    c[1]++;
                    wrongs.add(axis + " | «" + said + "» from " + startText + " resolved to no moment: "
                            + (o == null ? "no start" : o.why));
                    continue;
                }
                int anchor = Integer.parseInt(anchorText);
                long step = o.at;
                String first = stamp(step);
                boolean all = dates.length > 0 && first.equals(dates[0].trim());
                StringBuilder got = new StringBuilder(first);
                for (int i = 1; i < dates.length; i++) {
                    step = Every.next(step, Every.parse(said), anchor);
                    got.append(" , ").append(stamp(step));
                    if (!stamp(step).equals(dates[i].trim())) all = false;
                }
                if (all) c[0]++;
                else {
                    c[1]++;
                    wrongs.add(axis + " | «" + said + "» from " + startText + " wanted «" + want + "» got «" + got + "»");
                }
                continue;
            }
            // THE CALENDAR AXIS (main, 24 December): a month is a calendar month, so the row carries the instant it starts
            // from and the date it must land on - «start>want». Measured on When with that instant, in Africa/Cairo, so
            // the twice-yearly time change is part of the measurement rather than something the clock hides.
            if ("calendar".equals(axis)) {
                int gt = want.indexOf('>');
                String startText = gt < 0 ? "" : want.substring(0, gt);
                String expect = gt < 0 ? want : want.substring(gt + 1).trim();
                When.Out o = startText.length() == 0 ? null : When.resolve(said, instant(startText));
                String gotDate = o == null || o.at <= 0 ? "" : stamp(o.at);
                if (gotDate.equals(expect)) c[0]++;
                else {
                    c[1]++;
                    wrongs.add(axis + " | «" + said + "» from " + startText + " wanted «" + expect + "» got «"
                            + (gotDate.length() == 0 ? (o == null ? "no start" : o.why) : gotDate) + "»");
                }
                continue;
            }
            String d = ShippedPath.detail(said);
            // a length is measured on a fixed instant, in minutes from now: the clock hour is the wrong thing to grade
            // here (a length is not an hour of the day), and a number that moves with the machine's clock is not a
            // number (main, 24 December: the unit shapes go into the set as rows, not only into the suite)
            String got;
            if ("length".equals(axis)) {
                When.Out o = When.resolve(said, LENGTH_NOW);
                got = o.at > 0 ? Long.toString((o.at - LENGTH_NOW) / 60000L) : "";
            } else {
                got = value(axis, d);
            }
            // a row that must be asked: two names, a pronoun, a missing piece. «ASK» in the value column means the
            // right answer is a question, and a value where a question was required is wrong (main, 24 December)
            if ("ASK".equals(want)) {
                // a pronoun is never a person: the app asks «مش لاقي «ده»» and that is the question this row wants
                if (d.startsWith("ask=") || pronoun(got)) { c[0]++; continue; }
                c[1]++;
                wrongs.add(axis + " | «" + said + "» must be asked, got «" + d + "»");
                continue;
            }
            // a pronoun is not a person, and the app asks instead of inventing one: ListeningService's own recipient
            // path answers a target that is nobody in the contacts with «مش لاقي «ده» في جهات الاتصال». The detail can
            // only say what the parser cut, so a pronoun here is counted as the question the app really asks
            if ("name".equals(axis) && pronoun(got)) { c[2]++; asks.add(axis + " | «" + said + "» -> " + d + " (the app asks: not a person)"); continue; }
            if (got.length() == 0) {
                if (d.startsWith("ask=") || d.length() == 0 || d.startsWith("say=")) { c[2]++; asks.add(axis + " | «" + said + "» -> " + d); }
                else { c[1]++; wrongs.add(axis + " | «" + said + "» wanted «" + want + "» got «" + d + "»"); }
                continue;
            }
            boolean ok = "amount".equals(axis) ? latin(got).equals(latin(want)) : same(got, want);
            if (ok || ("app".equals(axis) && sameApp(got, want))) c[0]++;
            else { c[1]++; wrongs.add(axis + " | «" + said + "» wanted «" + want + "» got «" + d + "»"); }
        }
        System.out.println("axis          rows   right  wrong  asked");
        for (Map.Entry<String, int[]> e : byAxis.entrySet()) {
            int[] c = e.getValue();
            System.out.printf("%-12s %5d %7d %6d %6d%n", e.getKey(), c[0] + c[1] + c[2], c[0], c[1], c[2]);
        }
        System.out.println("TOTAL         " + n);
        if (!wrongs.isEmpty()) {
            System.out.println("WRONG (" + wrongs.size() + "):");
            for (int i = 0; i < wrongs.size(); i++) System.out.println("  " + wrongs.get(i));
        }
        if (!asks.isEmpty()) {
            System.out.println("ASKED (" + asks.size() + "):");
            for (int i = 0; i < asks.size(); i++) System.out.println("  " + asks.get(i));
        }
    }

    /** The value the detail carries on one axis, or "" when it carries none. */
    static String value(String axis, String d) {
        if (d == null) return "";
        // the mirror writes CAMERA / SETTINGS / CALENDAR where he said «الكاميرا» / «الاعدادات» / «التقويم». main's
        // rule: a code that never reaches his ear is a defect in this tool, not in the app, so it is mapped back to the
        // name he said before anything is graded (24 December)
        d = d.replace("app=CAMERA", "app=الكاميرا").replace("app=SETTINGS", "app=الاعدادات")
             .replace("app=CALENDAR", "app=التقويم");
        if ("name".equals(axis)) {
            if (d.startsWith("to=")) {
                String v = d.substring(3).trim();
                int b = v.indexOf(" body=");
                return b >= 0 ? v.substring(0, b).trim() : v;
            }
            int at = d.indexOf("phone=contact ");
            if (at >= 0) return d.substring(at + 14).trim();
            return "";
        }
        if ("app".equals(axis)) {
            // the phone decides which program a name is: «phone=app البلاي ستور» carries the name, and the phone is what
            // resolves it - that is not a wrong app
            if (d.startsWith("phone=app ")) return d.substring(10).trim();
            if (d.startsWith("app=")) {
                String v = d.substring(4);
                int place = v.indexOf(" place=");
                return place >= 0 ? v.substring(0, place).trim() : v.trim();
            }
            return "";
        }
        if ("hour".equals(axis)) {
            // the hour the app would ring at, whether or not the line also carries the day: «at=07:00» and
            // «at=2026-12-25 06:00» both carry one clock time
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2}:\\d{2})").matcher(d);
            if (!m.find()) return "";
            String time = m.group(1);
            if (time.length() == 4) time = "0" + time;
            return time;
        }
        if ("repeat".equals(axis)) {
            int ev = d.indexOf("every=");
            return ev < 0 ? "" : d.substring(ev + 6).trim();
        }
        if ("body".equals(axis)) {
            int b = d.indexOf("body=");
            return b < 0 ? "" : d.substring(b + 5).trim();
        }
        if ("day".equals(axis)) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("at=(\\d{4}-\\d{2}-\\d{2})").matcher(d);
            return m.find() ? m.group(1) : "";
        }
        if ("amount".equals(axis)) {
            int c = d.indexOf("calc=");
            return c < 0 ? "" : latin(d.substring(c + 5).trim());
        }
        return "";
    }

    /** Arabic-Indic digits as the numbers they are, so «٣٥٠» and «350» are the same amount. */
    static String latin(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '\u0660' && ch <= '\u0669') sb.append((char) ('0' + (ch - '\u0660')));
            else if (ch == '\u066B' || ch == '\u066C') sb.append('.');
            else sb.append(ch);
        }
        return sb.toString().trim();
    }

    /**
     * Whether two ways of saying the program are the same program. The detail carries the name as parsed, not the
     * package the phone would open, so «الوتساب» and «الواتساب» look different here while the app's own reader may
     * take them to the same program. Both are put through that reader and compared there; when neither resolves, they
     * are compared as written.
     */
    static boolean sameApp(String a, String b) {
        String ca = ai.ingobia.voice.KnownApps.close(a);
        String cb = ai.ingobia.voice.KnownApps.close(b);
        if (ca.length() > 0 && cb.length() > 0) return norm(ca).equals(norm(cb));
        return false;
    }

    /** The same name, said the same way: the article and the ta-marbuta are how it is written, not what it is. */
    /** The words that point at something in front of him instead of naming a person. */
    static boolean pronoun(String w) {
        String n = norm(w);
        String[] p = {"ده", "دي", "دا", "ده", "دول", "نفسه", "نفسها", "حد"};
        for (int i = 0; i < p.length; i++) if (n.equals(norm(p[i]))) return true;
        return false;
    }

    static boolean same(String a, String b) {
        return norm(a).equals(norm(b));
    }

    static String norm(String s) {
        String t = s == null ? "" : s.trim();
        t = t.replace('\u0623', '\u0627').replace('\u0625', '\u0627').replace('\u0622', '\u0627')
             .replace('\u0629', '\u0647').replace('\u0649', '\u064A')
             .replace('\u0626', '\u064A').replace('\u0624', '\u0648');
        t = t.replace("\u0621", "");
        if (t.startsWith("\u0627\u0644") && t.length() > 3) t = t.substring(2);
        return t;
    }
}
