package ai.ingobia.voice;

import java.util.List;

/**
 * The one place in the app where a machine types, and the rules that keep it to that one place.
 *
 * A plan's search step may type the phrase he asked for, into the field the route names for search, in the
 * app he named, behind the confirmation he already pressed. Nothing else may type: not the walker, not the
 * explorer, not a status box, not a message box, and not a field whose purpose the route does not name.
 *
 * This is a decision, not an action: it says which node to type into, or why it will not.
 */
public final class Typing {

    public static final String NO_FIELD = "المكان اللي بكتب فيه البحث مش معروف عندي — مش هخمن";
    public static final String NOT_A_SEARCH = "الخطوة دي مش بحث — مش هكتب فيها";

    /** One node as the route recorded it. */
    public static final class Field {
        public final String id, label, kind;
        public Field(String id, String label, String kind) {
            this.id = id == null ? "" : id;
            this.label = label == null ? "" : label;
            this.kind = kind == null ? "" : kind;
        }
    }

    public static final class Decision {
        public final Field field;      // null when it will not type
        public final String say;       // why not, or "" when it will
        Decision(Field field, String say) { this.field = field; this.say = say == null ? "" : say; }
        public boolean typing() { return field != null; }
    }

    private Typing() { }

    /**
     * @param step     the verb of the step that wants to type. Only a search may.
     * @param recorded the nodes the route learned for that screen
     */
    public static Decision forSearch(String step, List<Field> recorded) {
        if (step == null || !"SEARCH".equalsIgnoreCase(step.trim())) return new Decision(null, NOT_A_SEARCH);
        if (recorded == null || recorded.isEmpty()) return new Decision(null, NO_FIELD);
        Field chosen = null;
        for (int i = 0; i < recorded.size(); i++) {
            Field f = recorded.get(i);
            if (!"EDIT".equals(f.kind)) continue;                       // only a field can be typed into
            if (f.id == null || f.id.length() == 0) continue;           // and only one the route can name again
            if (!looksLikeSearch(f.label)) continue;                    // and only one the route calls search
            chosen = f;
            break;
        }
        if (chosen == null) return new Decision(null, NO_FIELD);
        return new Decision(chosen, "");
    }

    /** The route has to say, in its own recorded label, that this field is the search field. */
    static boolean looksLikeSearch(String label) {
        String w = NameSlot.norm(Normalize.of(label));
        String[] words = {"بحث", "ابحث", "search", "دور"};
        for (int i = 0; i < words.length; i++) {
            String t = NameSlot.norm(Normalize.of(words[i]));
            if (t.length() > 0 && w.contains(t)) return true;
        }
        return false;
    }

    /** What he hears after the words went in, so he knows the search is his to send. */
    public static String typedLine(String phrase) {
        return "كتبت «" + (phrase == null ? "" : phrase) + "» في البحث — دوس بحث";
    }
}
