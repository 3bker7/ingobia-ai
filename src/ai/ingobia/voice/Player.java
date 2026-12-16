package ai.ingobia.voice;

import java.util.List;

/**
 * Playing a skill sheet, one numbered step at a time: find the element, act on it, prove it, and go on only if it proved.
 *
 * <p>Ahmed, 16 December: no skipping, no gluing steps together, and a report in his words from the same numbers. The
 * engine here is the whole loop - the ladder decides where to press, the step decides when a step has failed, the proof
 * decides whether it worked, and the vault supplies a secret without it ever touching the sheet.
 */
public final class Player {

    /** What the phone shows the player: the elements, the proof evidence, and whether it is still moving. */
    public interface Screen {
        List<Ladder.Node> nodes();
        Proof.Seen seen();
        boolean spinner();
        long quietMs();
    }

    /** What the player may do to the phone. */
    public interface Act {
        boolean tap(Ladder.Node node);
        boolean type(Ladder.Node node, String value);
    }

    /** Where a secret comes from. It answers with the value or with the reason it cannot. */
    public interface Vault {
        String value(String id);      // the value, or "" when it cannot
        String why(String id);        // the reason, in his words, when value() is empty
    }

    private Player() { }

    /**
     * Play the whole sheet. It returns the run with every step's outcome and the reason for the first stop, so the
     * report is a fact about what happened rather than a summary of what was meant to happen.
     */
    public static Run play(Sheet.Read sheet, Screen screen, Act act, Vault vault) {
        Run run = new Run();
        if (sheet == null || !sheet.ok()) {
            run.stop(0, sheet == null ? "الورقة مش موجودة" : sheet.why);
            return run;
        }
        for (int i = 0; i < sheet.steps.size(); i++) {
            Sheet.Step s = sheet.steps.get(i);
            Ladder.Want want = want(s);
            Ladder.Pick pick = Ladder.find(want, screen == null ? null : screen.nodes());
            if (!pick.ok()) {
                run.stop(s.n, pick.why);
                return run;
            }
            if (s.secret) {
                String v = vault == null ? "" : vault.value(s.vault);
                if (v == null || v.length() == 0) {
                    String why = vault == null ? "الخزنة مش موجودة" : vault.why(s.vault);
                    run.stop(s.n, why == null || why.length() == 0 ? "مش لاقي كلمة السر" : why);
                    return run;
                }
                if (act == null || !act.type(pick.node, v)) {
                    run.stop(s.n, "مقدرتش أكتب في «" + pick.node.text + "»");
                    return run;
                }
            } else if ("TYPE".equals(s.kind)) {
                if (act == null || !act.type(pick.node, s.var.length() > 0 ? s.var : "")) {
                    run.stop(s.n, "مقدرتش أكتب في «" + pick.node.text + "»");
                    return run;
                }
            } else if ("TAP".equals(s.kind)) {
                if (act == null || !act.tap(pick.node)) {
                    run.stop(s.n, "مقدرتش أدوس على «" + pick.node.text + "»");
                    return run;
                }
            }
            // the step is done only when its own condition holds on the screen after the action
            boolean proved = s.post.isEmpty() || Proof.holds(s.post, screen == null ? null : screen.seen());
            if (!proved) {
                run.stop(s.n, "عملت الخطوة والحاجة اللي المفروض تظهر مظهرتش");
                return run;
            }
            run.done(s.n);
        }
        // every step went through: the routine is a success only if the marker it learned is on the screen
        if (Proof.holds(marker(sheet.success), screen == null ? null : screen.seen())) run.sawEvidence();
        return run;
    }

    /** The recorded identity of a step, in the shape the ladder asks for. */
    static Ladder.Want want(Sheet.Step s) {
        Ladder.Want w = new Ladder.Want().text(s.label).viewId(s.viewId);
        w.clickable("TAP".equals(s.kind));
        w.editable("TYPE".equals(s.kind));
        if (s.x >= 0 && s.y >= 0) w.at(s.x / 1000.0, s.y / 1000.0);
        return w;
    }

    /** The success marker of the sheet as a condition the proof can judge. */
    static List<Proof.Cond> marker(String success) {
        java.util.List<Proof.Cond> out = new java.util.ArrayList<Proof.Cond>();
        String m = success == null ? "" : success.trim();
        int colon = m.indexOf(':');
        if (colon > 0) out.add(new Proof.Cond(m.substring(0, colon), m.substring(colon + 1)));
        return out;
    }
}
