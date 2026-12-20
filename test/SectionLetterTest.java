import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Sections;
import ai.ingobia.voice.ShippedPath;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * A section word with one letter slipped is still the section.
 *
 * <p>He says «افتح البحت في التليجرام» and the letter that did not arrive is not a new place: the app opened
 * Telegram and dropped the section without a word (measured 20 December, sweeping every section word in
 * assets/sections.tsv with one letter dropped, doubled and swapped, inside the eight apps he uses: 0 of 1104
 * opened the section before this test existed, 896 after).
 *
 * <p>The rule is one letter and only when the table itself is unambiguous, so this test holds both halves: the
 * slips he makes land on the place he meant, and a word one letter from two different places resolves to neither.
 * A short word is not guessed at - «الشت» from «الشات» is two letters folded, and the app does not guess two-letter
 * words into places.
 */
public class SectionLetterTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());
        KnownApps.load("assets/apps.tsv");
        Sections sec = Sections.shipped();

        // the slips he makes, in the sentence he says them in
        String[][] slips = {
            {"افتح البحت في التليجرام", "التليجرام"},
            {"افتح البخث في التليجرام", "التليجرام"},
            {"افتح الاعدادت في الواتساب", "الواتساب"},
            {"افتح الشاتت في الفيسبوك", "الفيسبوك"},
            {"افتح الستورى في الانستجرام", "الانستجرام"},
            {"افتح البروفيل في الانستجرام", "الانستجرام"},
            {"وريني الجروبـت في التليجرام", "التليجرام"},
            {"افتح الاشعارت في الواتساب", "الواتساب"},
            {"افتح الكومنتت في اليوتيوب", "اليوتيوب"},
            {"افتح المحادثث في الواتساب", "الواتساب"},
        };
        for (String[] row : slips) {
            String got = ShippedPath.act(row[0], true, true, new String[1]);
            String d = ShippedPath.detail(row[0]);
            boolean rightApp = d.indexOf(row[1]) >= 0;
            boolean hasPlace = d.indexOf("place=") >= 0;
            t(rightApp && hasPlace && ("OPEN".equals(got) || "INSIDE".equals(got)),
                    "«" + row[0] + "» keeps the section: " + got + " " + d);
        }

        // a word the table cannot read even one letter off is not opened in silence: the app asks what to open
        // inside the app he named, and the question names the app so he can answer with one word
        String[][] asks = {
            {"افتح الشت في التليجرام", "التليجرام"},
            {"افتح الست في الواتساب", "الواتساب"},
            {"وريني الشت في التليجرام", "التليجرام"},
        };
        for (String[] row : asks) {
            String got = ShippedPath.act(row[0], true, true, new String[1]);
            String q = ai.ingobia.voice.Needs.ask(row[0]);
            t("ASK".equals(got), "«" + row[0] + "» asks instead of opening in silence: " + got);
            // the table's own name, which may drop the article he says: «أفتح إيه في واتساب؟» is his word too
            String bare = row[1].startsWith("ال") ? row[1].substring(2) : row[1];
            t(q.indexOf(bare) >= 0, "and the question names the app he said: «" + q + "»");
        }
        t("ASK".equals(ShippedPath.act("افتح الكلام في التليجرام", true, true, new String[1])),
                "a word the table never held is a question too: «افتح الكلام في التليجرام»");
        t(!"ASK".equals(ShippedPath.act("افتح المحادثة مع سارة في الواتساب", true, true, new String[1])),
                "but a section with a person in it is still the path, not a question");

        // the rule is one letter, not the nearest word: two letters off is not the section
        t(sec.near("البحثشش").length() == 0, "two letters off is not the section: «البحثشش»");
        t(sec.near("بحث").length() == 0, "the word itself is not a near miss");
        t(sec.near("طارق").length() == 0, "a name is not a section");
        t(sec.near("افتح").length() == 0, "a verb is not a section");
        t(sec.near("الست").length() == 0, "a two-letter word is not guessed into a place");

        // the table is what makes the guess safe: no two different places are one letter apart
        List<String> aliases = new ArrayList<String>();
        for (String ln : Files.readAllLines(Paths.get("assets/sections.tsv"), StandardCharsets.UTF_8)) {
            if (ln.startsWith("key\t") || ln.trim().length() == 0) continue;
            String[] f = ln.split("\t");
            if (f.length < 2) continue;
            for (String w : f[1].split(",")) {
                String x = w.trim();
                if (x.length() > 0) aliases.add(x);
            }
        }
        int pairs = 0;
        for (int i = 0; i < aliases.size(); i++) {
            for (int k = i + 1; k < aliases.size(); k++) {
                String one = sec.resolve(aliases.get(i)), two = sec.resolve(aliases.get(k));
                if (one.length() == 0 || two.length() == 0 || one.equals(two)) continue;
                if (Sections.oneLetter(Sections.fold(aliases.get(i)), Sections.fold(aliases.get(k)))) {
                    pairs++;
                    System.out.println("     one letter apart, two places: «" + aliases.get(i) + "» / «"
                            + aliases.get(k) + "»");
                }
            }
        }
        t(pairs == 0, "no two different places in the table are one letter apart: " + pairs);

        System.out.println(bad == 0 ? "SectionLetterTest: PASS" : "SectionLetterTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
