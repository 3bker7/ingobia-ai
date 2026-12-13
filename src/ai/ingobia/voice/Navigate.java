package ai.ingobia.voice;

/**
 * The next move toward a destination, decided from the map and the live screen, never from coordinates.
 * It only proposes; the accessibility service performs the tap and ScreenCheck guards it. An unknown screen
 * or a missing node stops the walk with the exact sentence to say, instead of wandering.
 */
public final class Navigate {

    private Navigate() { }

    public static final class Move {
        public final AppMap.Node press;  // null when there is nothing to press
        public final String why;         // Arabic, what to say when press is null
        public final String code;        // a stable English code for the log
        Move(AppMap.Node press, String why, String code) { this.press = press; this.why = why; this.code = code; }
        /** A move with nothing to press, carrying the sentence he is told and a stable code for the log. */
        public static Move none(String why, String code) { return new Move(null, why, code); }
        public boolean go() { return press != null; }
    }

    /**
     * @param map        what we know
     * @param pkg        the package in front
     * @param signature  the screen we computed now
     * @param wanted     the action he asked for, as the lexicon names it («profile»، «search»)
     * @param said       the words he used, so the app's own term can be resolved
     */
    public static Move next(AppMap map, String pkg, String signature, String wanted, String said) {
        AppMap.Screen here = map.find(pkg, signature);
        if (here == null) {
            return new Move(null, "الشاشة دي مش معروفة عندي — وقفت ومش هخمن", "UNKNOWN_SCREEN");
        }
        String term = AppMap.term(pkg, said == null || said.length() == 0 ? wanted : said);
        AppMap.Node n = map.nodeFor(here, term);
        if (n == null) n = map.nodeFor(here, wanted);
        if (n == null) {
            return new Move(null, "مش لاقي «" + (term.length() > 0 ? term : wanted) + "» على الشاشة دي", "NODE_NOT_FOUND");
        }
        if (n.kind.equals("EDIT")) {
            return new Move(null, "«" + n.label + "» ده مكان كتابة مش زرار", "NOT_A_BUTTON");
        }
        return new Move(n, "", "");
    }
}
