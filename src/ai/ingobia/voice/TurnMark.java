package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * What the turn in flight committed to, and what it wrote down.
 *
 * <p>The service marks two things while it works: the moment it commits to running something (a command, a screen that
 * completes a request, a note that was written) and, at the end of the turn, the codes it recorded and whether it asked
 * him something. A measurement reads them; in normal use nobody does, and nothing here changes a decision the app makes.
 *
 * <p>It lives in the shipped sources, not in the measurement door, because the service marks as it goes: a class that
 * only exists in a measurement build would have to be referenced from the sentence path, and then the published build
 * would carry a hook that does nothing for a reason nobody can see. This is a few fields and no door.
 */
public final class TurnMark {

    private TurnMark() { }

    private static volatile String ran = "";
    private static volatile String ranTarget = "";
    private static volatile boolean asked = false;
    private static volatile List<String> codes = new ArrayList<String>();

    /** Called before each measured turn, so one turn's mark can never be read as the next one's. */
    public static void reset() {
        ran = "";
        ranTarget = "";
        asked = false;
        codes = new ArrayList<String>();
    }

    /** Called where the app commits to doing something: the command it runs, or the screen that completes it. */
    public static void ran(String what) {
        ran(what, "");
    }

    /**
     * The same mark, with the thing the command names.
     *
     * <p>«طفي الفلاش» is an OPEN_APP whose target is the phone's own «TORCH_OFF»: the type name alone says OPEN and
     * the capability is what runs. A measurement that kept only the type read the app's right answer as a program
     * launch (phone corpus rows 173 and 174, 22 December), so the target travels with the mark.
     */
    public static void ran(String what, String target) {
        if (what == null || what.trim().length() == 0) return;
        ran = what.trim();
        ranTarget = target == null ? "" : target.trim();
    }

    /** Called once per turn by the service, after the turn has ended. */
    public static void keep(List<String> turnCodes, boolean turnAsked) {
        codes = turnCodes == null ? new ArrayList<String>() : turnCodes;
        asked = turnAsked;
    }

    public static String ranType() { return ran; }

    /** The name the command carried - an app, a capability id, a person. Empty when the mark named nothing. */
    public static String ranTarget() { return ranTarget; }

    public static boolean asked() { return asked; }

    public static List<String> codes() { return codes; }

    /** The corpus's own name for what the assistant decided to do. */
    public static String kind(int kind) {
        if (kind == Assist.CALC) return "CALC";
        if (kind == Assist.NOTE) return "NOTE";
        if (kind == Assist.NOTE_READ) return "NOTE_READ";
        if (kind == Assist.ALARM) return "ALARM";
        if (kind == Assist.TIMER) return "TIMER";
        if (kind == Assist.REMIND) return "REMIND";
        if (kind == Assist.CALENDAR) return "CALENDAR";
        return "";
    }

    /**
     * Whether the assistant's own answer was an action rather than a question. The mirror draws this line the same way
     * (see ShippedPath.acted): a note that says «كتبت», a sum with a result, and a read-back with words in it are
     * actions; «احسب إيه؟» and «قوللي الملاحظة نفسها» are questions.
     */
    public static boolean assistActs(int kind, String told) {
        if (told == null) return false;
        String t = told.trim();
        if (t.length() == 0) return false;
        boolean question = t.endsWith("؟") || t.endsWith("?");
        if (kind == Assist.NOTE) return t.startsWith("كتبت");
        if (kind == Assist.NOTE_READ) return !question;
        if (kind == Assist.CALC) return !question && !t.equals(Calc.UNSURE);
        return false;
    }
}
