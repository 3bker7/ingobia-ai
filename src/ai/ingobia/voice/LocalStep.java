package ai.ingobia.voice;

/**
 * A step the phone plans itself: the control the screen names, resolved to the control it actually is.
 *
 * The local brain has no model to name a view id ahead of time, so a step of its plan carries a label, and the
 * id is found from the map the phone built and the screen in front of it at the moment of the tap. Nothing here
 * taps anything: it answers which control the step means, or says in his words why this screen cannot offer it.
 */
public final class LocalStep {

    private LocalStep() { }

    /** The move toward the control the screen calls {@code label}, or a move with no press and the reason. */
    public static Navigate.Move move(AppMap map, String pkg, Skel screen, String label) {
        String l = label == null ? "" : label.trim();
        if (l.length() == 0) return Navigate.Move.none("الخطوة دي مالهاش اسم على الشاشة", "NO_LABEL");
        if (map == null || map.screens.isEmpty()) return Navigate.Move.none("لسه ماعرفش شاشات البرنامج ده — مش هخمن", "NO_MAP");
        if (screen == null || screen.empty()) return Navigate.Move.none("مش قادر أقرا الشاشة اللي قدامي", "NO_SCREEN");
        return Navigate.next(map, pkg, RouteSession.key(pkg, screen), l, l);
    }

    /** The view id of the control the screen calls {@code label}, or "" when this screen cannot offer it. */
    public static String resolve(AppMap map, String pkg, Skel screen, String label) {
        Navigate.Move m = move(map, pkg, screen, label);
        if (!m.go() || m.press == null) return "";
        return m.press.id == null ? "" : m.press.id;
    }

    /** What he is told when the step cannot be resolved: the move's own sentence, never a guess. */
    public static String why(AppMap map, String pkg, Skel screen, String label) {
        return move(map, pkg, screen, label).why;
    }
}
