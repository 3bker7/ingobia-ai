package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * One run of a skill sheet, step by step, and the report he hears afterwards.
 *
 * <p>Ahmed, 16 December: every touch and every typing is its own numbered step, and a run never skips one. If a step
 * fails the run stops there - it does not carry on, does not jump over the step, and does not glue two steps together.
 * Each run leaves a report in his words: what it did in order, where it stopped, and the real reason.
 */
public final class Run {

    /** What happened at one step. */
    public static final String DONE = "DONE";
    public static final String STOPPED = "STOPPED";
    public static final String WAITING_HIM = "WAITING_HIM";
    public static final String NOT_REACHED = "NOT_REACHED";

    /** One step's outcome, with the reason when it did not go through. */
    public static final class At {
        public final int n;
        public final String what;
        public final String why;
        At(int n, String what, String why) { this.n = n; this.what = what; this.why = why; }
    }

    private final List<At> log = new ArrayList<At>();
    private boolean stopped;
    private boolean evidence;

    /** A step went through. */
    public void done(int n) {
        if (stopped) return;        // nothing is recorded after a stop: the run is over at that step
        log.add(new At(n, DONE, ""));
    }

    /**
     * The run stops here, and the reason is the real one - the screen's words, or the vault's: «كلمة السر اتغيرت» or
     * «الخزنة مقفولة». Never a silent stop.
     */
    public void stop(int n, String why) {
        if (stopped) return;
        log.add(new At(n, STOPPED, why == null ? "" : why));
        stopped = true;
    }

    /**
     * A step that needs him after all - a choice only he can make. A password is not one of these: the engine knows
     * what the step is and the vault gives it the value (Ahmed, 16 December).
     */
    public void waitForHim(int n, String why) {
        if (stopped) return;
        log.add(new At(n, WAITING_HIM, why == null ? "" : why));
        stopped = true;
    }

    /** The success marker was seen on the screen at the end: the run did the job and can prove it. */
    public void sawEvidence() { evidence = true; }

    public boolean stopped() { return stopped; }

    /**
     * The outcome in the schema the report uses: a finished run with no proof is <em>completed, not successful</em>,
     * which is the difference this whole file exists to keep.
     */
    public String outcome() {
        At stop = null, wait = null;
        for (int i = 0; i < log.size(); i++) {
            At a = log.get(i);
            if (STOPPED.equals(a.what)) stop = a;
            else if (WAITING_HIM.equals(a.what)) wait = a;
        }
        if (stop != null) return Proof.FAILED_AT + stop.n;
        if (wait != null) return Proof.STOPPED_AT + wait.n;
        return evidence ? Proof.SUCCESS : Proof.NO_EVIDENCE;
    }
    public int lastDone() { return log.isEmpty() ? 0 : log.get(log.size() - 1).n; }

    /** The steps that were in the sheet and were never reached, by their numbers. */
    public List<Integer> notReached(List<Sheet.Step> steps) {
        List<Integer> out = new ArrayList<Integer>();
        if (steps == null) return out;
        for (int i = 0; i < steps.size(); i++) {
            int n = steps.get(i).n;
            boolean seen = false;
            for (int j = 0; j < log.size(); j++) if (log.get(j).n == n) { seen = true; break; }
            if (!seen) out.add(n);
        }
        return out;
    }

    /**
     * The report, in his words, from the same numbers: «عملت ١ و٢ و٣، ووقفت في ٤ لأن الزرار مش موجود. ماعملتش ٥ و٦».
     */
    public String line(List<Sheet.Step> steps) {
        List<Integer> did = new ArrayList<Integer>();
        At stop = null;
        At wait = null;
        for (int i = 0; i < log.size(); i++) {
            At a = log.get(i);
            if (DONE.equals(a.what)) did.add(a.n);
            else if (STOPPED.equals(a.what)) stop = a;
            else if (WAITING_HIM.equals(a.what)) wait = a;
        }
        StringBuilder b = new StringBuilder();
        if (did.isEmpty()) b.append("ماعملتش ولا خطوة");
        else b.append("عملت ").append(numbers(did));
        if (stop != null) {
            b.append("، ووقفت في ").append(Coverage.digits(stop.n));
            if (stop.why.length() > 0) b.append(" لأن ").append(stop.why);
        } else if (wait != null) {
            b.append("، واستنيتك في ").append(Coverage.digits(wait.n));
            if (wait.why.length() > 0) b.append(" لأن ").append(wait.why);
        }
        List<Integer> left = notReached(steps);
        if (!left.isEmpty() && (stop != null || wait != null)) {
            b.append(". ماعملتش ").append(numbers(left));
        }
        return b.toString();
    }

    /** «١ و٢ و٣» — the numbers as he reads them, joined the way he says them. */
    static String numbers(List<Integer> ns) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < ns.size(); i++) {
            if (i > 0) b.append(i == ns.size() - 1 ? " و" : " و");
            b.append(Coverage.digits(ns.get(i)));
        }
        return b.toString();
    }
}
