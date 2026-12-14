package ai.ingobia.voice;

/**
 * Which numbers a requested measurement mode asks for.
 *
 * <p>Split out of {@link Measure} because that class reads the accessibility service and cannot be compiled off the
 * phone, and this decision is the part worth testing: the tree read starves a software-drawn emulator, so a mode
 * that only wants the tap number must not run it. Plan row 48 waits on that number, and the run that would have
 * produced it was skipped for exactly this reason.
 */
public final class MeasureMode {

    public final boolean apps;
    public final boolean tree;
    public final boolean gesture;

    MeasureMode(boolean apps, boolean tree, boolean gesture) {
        this.apps = apps;
        this.tree = tree;
        this.gesture = gesture;
    }

    /** all: everything. tap: the app index and the gesture, no tree read. anything else: everything. */
    public static MeasureMode forMode(String mode) {
        String m = mode == null ? "" : mode.trim().toLowerCase(java.util.Locale.ROOT);
        if (m.equals("tap")) return new MeasureMode(true, false, true);
        return new MeasureMode(true, true, true);
    }
}
