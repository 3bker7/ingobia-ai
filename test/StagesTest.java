import ai.ingobia.voice.Stages;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * The stages of a request, recorded where they happen.
 *
 * <p>Owner order, 17 December: the status bar says which stage the request is in, and the record of the stages is
 * the measurement on his phone. So the two things held here are: every stage is opened and closed by the path
 * itself (never left open, never closed twice), and what he reads is his own words.
 */
public class StagesTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    static boolean arabicOnly(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) return false;
        }
        return true;
    }

    public static void main(String[] a) throws Exception {
        Stages.reset();

        // ---- a whole turn, in the order the app runs it
        Stages.open(Stages.THINKING, 1000);
        t(Stages.THINKING.equals(Stages.open_()), "the thinking stage is open");
        t("بتفكر في طلبك".equals(Stages.showing()), "and the status bar says it in his words: " + Stages.showing());
        Stages.open(Stages.ACTING, 1300);
        t(Stages.THINKING.equals(Stages.open_()) == false && Stages.ACTING.equals(Stages.open_()),
                "opening the next stage closed the one before it");
        Stages.open(Stages.CHECKING, 2600);
        Stages.open(Stages.DONE, 2900);
        t(Stages.open_().length() == 0, "an ending stage leaves nothing open");
        t("".equals(Stages.showing()), "and the status bar has nothing left to say");

        String record = Stages.record();
        t(record.indexOf("بتفكر") >= 0 && record.indexOf("بتنفذ") >= 0 && record.indexOf("بتتأكد") >= 0
                && record.indexOf("خلصت") >= 0, "every stage of the turn is in the record: " + record);
        // the milliseconds are the real path's, not a clock ticking on its own
        t(record.indexOf("بتفكر 300ms") >= 0, "the thinking stage carries the time it really took: " + record);
        t(record.indexOf("بتنفذ 1300ms") >= 0, "and so does acting: " + record);

        // ---- a stage that fails ends the turn too, and leaves nothing open
        Stages.reset();
        Stages.open(Stages.THINKING, 10);
        Stages.open(Stages.FAILED, 40);
        t(Stages.open_().length() == 0, "a failure leaves nothing open either");
        t(Stages.record().indexOf("مقدرتش") >= 0, "and it is in the record: " + Stages.record());

        // ---- what he reads is his own words, no latin letters and no percentages
        String[] all = {Stages.THINKING, Stages.ACTING, Stages.CHECKING, Stages.FAILED, Stages.DONE};
        int plain = 0;
        StringBuilder bad = new StringBuilder();
        for (int i = 0; i < all.length; i++) {
            String l = Stages.line(all[i]);
            if (l.length() > 0 && arabicOnly(l) && l.indexOf('%') < 0) plain++;
            else bad.append(" «").append(l).append("»");
        }
        t(plain == all.length, "every stage line is plain words with nothing to read twice: " + plain + " of "
                + all.length + bad);

        // ---- nothing counts on its own: a stage that was never opened records nothing
        Stages.reset();
        Stages.close(5000);
        t(Stages.record().length() == 0, "closing what was never opened records nothing");

        // ---- and the path calls it: the source is the evidence, because these are Android-side calls
        String svc = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/ListeningService.java")),
                StandardCharsets.UTF_8);
        int thinking = svc.indexOf("Stages.open(Stages.THINKING");
        int acting = svc.indexOf("Stages.open(Stages.ACTING");
        int checking = svc.indexOf("Stages.open(Stages.CHECKING");
        // the first «DONE» in the file closes a turn that a gate answered; the one that matters here is the run's
        // own verdict, so the search starts at the check
        int done = svc.indexOf("Stages.DONE", checking);
        t(thinking > 0, "the service opens the thinking stage");
        t(acting > thinking, "then acting, after it");
        t(checking > acting, "then checking, after that");
        t(done > checking, "and finishes with done");
        // the ending stage is one call with two outcomes (ok ? DONE : FAILED), so both words are looked for after
        // the check: what matters is that a finished turn has its own stage and a failed one has its own
        t(svc.indexOf("Stages.FAILED") > checking, "and a failure has its own stage, after the check");

        System.out.println("StagesTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
