import ai.ingobia.voice.MeasureMode;

/**
 * Which measurements a mode asks for.
 *
 * <p>Written because plan row 48 needs the tap number from a real device, and the run that would produce it was
 * deliberately not taken: the tree read starves a software-drawn emulator, so asking for "all" to get a gesture
 * number costs the screens. A mode that wants only the tap must not run the tree, and that is a decision worth a
 * test rather than a comment in a workflow.
 */
public final class MeasurePlanTest {

    private static int passed = 0, failed = 0;

    private static void t(boolean ok, String what) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("BAD  " + what); }
    }

    public static void main(String[] a) {
        MeasureMode tap = MeasureMode.forMode("tap");
        t(tap.gesture, "the tap mode measures the gesture");
        t(tap.apps, "and the app index, which is cheap and needs no accessibility service");
        t(!tap.tree, "and does NOT read the tree, which is what starves the emulator");

        MeasureMode all = MeasureMode.forMode("all");
        t(all.tree && all.gesture && all.apps, "the all mode still measures everything");

        MeasureMode none = MeasureMode.forMode(null);
        t(none.tree && none.gesture && none.apps, "an empty mode falls back to all, not to nothing");
        t(MeasureMode.forMode(" TAP ").gesture && !MeasureMode.forMode(" TAP ").tree,
                "the mode is read case-insensitively and trimmed, because it arrives from adb as typed");

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
