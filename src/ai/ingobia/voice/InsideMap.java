package ai.ingobia.voice;

/**
 * The way into a place inside an app, taken from the map the phone learned and never from a guess.
 *
 * <p>The sentence half is {@link Inside}: it says which app, which section and whose. This is the phone half: the
 * screen that holds the section's button and the label on that button, or nothing at all. Nothing is invented here
 * - a section the map has no button for comes back unknown, and the app says it does not know the way yet instead
 * of pressing the nearest word.
 *
 * <p>Ahmed's rule, 15 December: if a step is not certain, ask. A wrong tap inside Instagram is his own account
 * doing something he did not ask for, which is worse than a question.
 */
public final class InsideMap {

    /** The first step in: the screen it starts from, and the button to press on it. */
    public static final class Step {
        public final String screen, node, pkg;
        Step(String pkg, String screen, String node) { this.pkg = pkg; this.screen = screen; this.node = node; }
        public boolean known() { return screen.length() > 0 && node.length() > 0; }
        public String toString() { return pkg + " " + screen + " → «" + node + "»"; }
    }

    private InsideMap() { }

    /**
     * The button for a section in an app, from the map and the shipped section table: a node whose own label is one
     * of the section's words. The app's own name and other sections are not buttons for this one.
     */
    public static Step entry(AppMap map, String pkg, String section, Sections sections) {
        if (map == null || pkg == null || section == null || sections == null) return new Step("", "", "");
        if (pkg.length() == 0 || section.length() == 0) return new Step("", "", "");
        for (int s = 0; s < map.screens.size(); s++) {
            AppMap.Screen sc = map.screens.get(s);
            if (sc == null || sc.pkg == null || !sc.pkg.equals(pkg)) continue;
            for (int n = 0; n < sc.nodes.size(); n++) {
                AppMap.Node node = sc.nodes.get(n);
                if (node == null || node.label == null || node.label.length() == 0) continue;
                if (section.equals(sections.resolve(node.label))) {
                    return new Step(pkg, sc.signature, node.label);
                }
            }
        }
        return new Step(pkg, "", "");
    }

    /** Whether the phone knows the way into this place at all. */
    public static boolean knows(AppMap map, String pkg, String section, Sections sections) {
        return entry(map, pkg, section, sections).known();
    }

    /**
     * What he hears when the way in is not known yet: the truth, and the offer to learn it. No promise that it will
     * work, because nothing has been walked on his phone.
     */
    public static String unknown(String app, String section) {
        String place = app == null || app.length() == 0 ? "" : app;
        String sec = section == null ? "" : section;
        if (sec.length() == 0) return "";
        if (place.length() == 0) return "لسه ماعرفش طريق " + sec + " — أعلّمه؟";
        return "لسه ماعرفش طريق " + sec + " في " + place + " — أعلّمه؟";
    }
}
