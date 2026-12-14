import ai.ingobia.voice.StepProof;

/**
 * Proof is the part that decides whether the agent is allowed to believe itself.
 *
 * <p>Three cases matter more than the happy one. A screen that redrew because a banner appeared or a clock
 * ticked is not proof that the press landed. A typing step whose field is still empty is not proof that it
 * typed. And a step that changed nothing at all is a no, not a maybe - it has to stop, because carrying on from
 * a screen that did not move is how an agent walks off the page.
 */
public class StepProofTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    static StepProof.Shot shot(String fp, boolean there, String text, String field) {
        return new StepProof.Shot(fp, there, text, field);
    }

    public static void main(String[] a) {
        // the press landed: the control it pressed is gone
        t(StepProof.judge(shot("wa:1:20", true, "نشر", null), shot("wa:1:19", false, "", null), null) == StepProof.PROVED,
                "the control is gone, so the press landed");
        t(StepProof.mayContinue(StepProof.PROVED), "and the loop may go on");

        // the control is still there and the screen did not move: the press did nothing
        t(StepProof.judge(shot("wa:1:20", true, "نشر", null), shot("wa:1:20", true, "نشر", null), null) == StepProof.NOTHING,
                "nothing moved at all: the press did nothing");
        t(!StepProof.mayContinue(StepProof.NOTHING), "and the loop stops rather than pressing again");

        // a banner appeared: the fingerprint moved, the control did not
        t(StepProof.judge(shot("wa:1:20", true, "نشر", null), shot("wa:2:24", true, "نشر", null), null) == StepProof.UNSURE,
                "the screen changed and the control did not: a banner is not a press");

        // the control's own text changed, which is the control reporting its own state
        t(StepProof.judge(shot("wa:1:20", true, "إرسال", null), shot("wa:1:20", true, "تم", null), null) == StepProof.PROVED,
                "the control's own text changed, so something happened to it");

        // typing: the field holds what was typed
        t(StepProof.judge(shot("wa:1:20", true, "خانة", ""), shot("wa:1:20", true, "خانة", "الجو حلو"), "الجو حلو") == StepProof.PROVED,
                "the field holds the text, so the typing landed");
        // typing that did not land, while the screen redrew: not a yes
        t(StepProof.judge(shot("wa:1:20", true, "خانة", ""), shot("wa:3:30", true, "خانة", ""), "الجو حلو") == StepProof.UNSURE,
                "the screen redrew and the field is still empty: the typing is not proved");
        t(StepProof.judge(shot("wa:1:20", true, "خانة", ""), shot("wa:1:20", true, "خانة", ""), "الجو حلو") == StepProof.NOTHING,
                "and an empty field on an unmoved screen is a no");

        // unsure never continues, and every verdict has something to say
        t(!StepProof.mayContinue(StepProof.UNSURE), "unsure never continues the loop");
        for (int v : new int[]{StepProof.PROVED, StepProof.NOTHING, StepProof.UNSURE}) {
            t(StepProof.said(v).length() > 3, "verdict " + v + " has a sentence he can read: " + StepProof.said(v));
        }
        t(StepProof.judge(null, shot("a", true, "", null), null) == StepProof.UNSURE, "a missing screen is not a yes");

        System.out.println(bad == 0 ? "PASS StepProofTest" : "FAIL StepProofTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
