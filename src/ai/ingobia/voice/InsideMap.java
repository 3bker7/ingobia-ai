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
     * The second step: the person himself, on the screen the section leads to.
     *
     * <p>Ahmed asked for «افتح ستوري عمر على الانستجرام» by name. The map knows the way in; this is the name to
     * look for once he is in. The label has to be the name, whole word - «عمر» is not «عمرو» and not «عمران» - and
     * when two nodes carry it the answer is a question, not a tap.
     */
    public static Step person(AppMap map, String pkg, String section, String name, Sections sections) {
        if (map == null || pkg == null || name == null || name.trim().length() == 0) return new Step("", "", "");
        String want = NameSlot.norm(Normalize.of(name)).trim();
        if (want.length() < 2) return new Step("", "", "");
        Step found = null;
        for (int s = 0; s < map.screens.size(); s++) {
            AppMap.Screen sc = map.screens.get(s);
            if (sc == null || sc.pkg == null || !sc.pkg.equals(pkg)) continue;
            for (int n = 0; n < sc.nodes.size(); n++) {
                AppMap.Node node = sc.nodes.get(n);
                if (node == null || node.label == null) continue;
                if (!want.equals(NameSlot.norm(Normalize.of(node.label)).trim())) continue;
                Step hit = new Step(pkg, sc.signature, node.label);
                if (found != null && !found.node.equals(hit.node)) return new Step("", "", "");   // two of them
                found = hit;
            }
        }
        return found == null ? new Step("", "", "") : found;
    }

    /** Both steps when the map knows both, so the path can be said with the buttons he will see. */
    public static String plan(AppMap map, String pkg, String section, String person, Sections sections) {
        Step in = entry(map, pkg, section, sections);
        if (!in.known()) return "";
        if (person == null || person.trim().length() == 0) return "أدخل «" + in.node + "»";
        Step who = person(map, pkg, section, person, sections);
        if (!who.known()) return "أدخل «" + in.node + "»، وبعدين أدور على «" + person + "» بنفسي";
        return "أدخل «" + in.node + "»، وبعدين أدوس على «" + who.node + "»";
    }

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
