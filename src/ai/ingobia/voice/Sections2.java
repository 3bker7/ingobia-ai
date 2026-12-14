package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The sections of «عالم إنجوبيا», and which stored rows belong to each.
 *
 * <p>He asked for two places and no third: «ادخل» holds everything he can control and change, «عالم إنجوبيا»
 * holds all the sections. This class is the second one's list, in his words, and the rule that decides which
 * rows a section shows. It is separate from the screens so the rule can be tested without a phone.
 *
 * <p>The section of a row is already stored with it (RecordRow.section), and a row written before that column
 * existed derives it from its kind - so an old bill and a new bill land in the same place.
 */
public final class Sections2 {

    private Sections2() { }

    /** One section: what it is called on the screen, and what it holds. */
    public static final class Section {
        public final String name;
        public final String what;
        public final String key;
        Section(String name, String what, String key) { this.name = name; this.what = what; this.key = key; }
    }

    /** The sections, in the order they are shown: money first, because that is what he opens it for. */
    public static final Section[] ALL = {
            new Section("محفظتي", "اللي دفعته", "محفظتي"),
            new Section("فواتيري", "اللي عليك", "فواتيري"),
            new Section("أقساطي", "الأقساط", "أقساطي")
    };

    /** The section a row lands in when its type is not one we know. Shown only when it has rows. */
    public static final String UNKNOWN = "مش معروف";

    /** The three sections, plus the unknown one when it actually holds something. */
    public static List<Section> shown(List<Records.Line> lines) {
        List<Section> out = new ArrayList<Section>();
        for (int i = 0; i < ALL.length; i++) out.add(ALL[i]);
        if (!filter(lines, UNKNOWN).isEmpty()) {
            out.add(new Section(UNKNOWN, "حاجات مش مفهومة", UNKNOWN));
        }
        return out;
    }

    /** The section by its key, or null. */
    public static Section of(String key) {
        if (key == null) return null;
        for (int i = 0; i < ALL.length; i++) if (ALL[i].key.equals(key)) return ALL[i];
        if (UNKNOWN.equals(key)) return new Section(UNKNOWN, "حاجات مش مفهومة", UNKNOWN);
        return null;
    }

    /**
     * The rows that belong to one section, in the order they were given.
     *
     * A key that names no section returns nothing rather than everything: a typo must not show him the whole
     * ledger under the heading «فواتيري».
     */
    public static List<Records.Line> filter(List<Records.Line> lines, String key) {
        List<Records.Line> out = new ArrayList<Records.Line>();
        Section s = of(key);
        if (lines == null || s == null) return out;
        for (int i = 0; i < lines.size(); i++) {
            Records.Line l = lines.get(i);
            if (l == null) continue;
            RecordRow row = RecordRow.parse(l.raw);
            String section = row == null ? RecordRow.of(l.kind) : row.section;
            if (s.key.equals(section)) out.add(l);
        }
        return out;
    }

    /** What the section shows when it is empty, in his words. */
    public static String empty(String key) {
        Section s = of(key);
        if (s == null) return "مفيش حاجة هنا";
        return "مفيش حاجة في " + s.name + " لسه";
    }
}
