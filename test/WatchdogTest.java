import ai.ingobia.voice.TurnMark;

/**
 * The turn watchdog: a wait has a cap, and the cap is on PROGRESS.
 *
 * <p>Main's rule, 22 December: a turn that is working must not be cut off, and a turn where nothing is happening
 * must not sit there - it says «معلش، مسمعتش. قولها تاني» and ends. Row 575 on 8.93 waited 37 seconds with nothing
 * in the log; that is the row this is for.
 */
public final class WatchdogTest {

    static int bad = 0;

    static void t(boolean ok, String what) {
        if (ok) System.out.println("ok   " + what);
        else { System.out.println("FAIL " + what); bad++; }
    }

    public static void main(String[] args) {
        long t0 = 1000000L;
        // moving: never cut off, however long it has been going
        t("".equals(TurnMark.watch(t0, t0 + 2000, t0 + 2000)), "a turn that just moved is left alone");
        t("".equals(TurnMark.watch(t0, t0 + 30000, t0 + 31000)), "and so is one that moved a second ago, after 31s");
        t("".equals(TurnMark.watch(t0, t0 + 11000, t0 + 11000)), "eleven seconds without a move is still under the cap");
        // stuck: nothing has moved for longer than the cap
        t("STUCK".equals(TurnMark.watch(t0, t0, t0 + TurnMark.STUCK_MS + 1)), "nothing moved past the cap: stuck");
        // working but never ending: the longer cap still ends it
        t("TOO_LONG".equals(TurnMark.watch(t0, t0 + TurnMark.TURN_CAP_MS - 1000, t0 + TurnMark.TURN_CAP_MS + 1)),
                "a turn that kept moving past the long cap still ends");
        // and the words it says are his words, not an error message
        t(TurnMark.STUCK_SAY.indexOf("معلش") == 0 && TurnMark.STUCK_SAY.indexOf("قولها تاني") > 0,
                "the line it says is «معلش، مسمعتش. قولها تاني»");
        t(TurnMark.STUCK_MS < TurnMark.TURN_CAP_MS, "the stuck cap is shorter than the working cap");

        // A STAGE THAT TAKES 30 SECONDS WHILE IT IS WORKING IS NOT CUT OFF (main, 22 December): it writes a marker
        // every five seconds, so the turn never stops moving.
        long t1 = 2000000L;
        boolean cut = false;
        for (long at = t1; at <= t1 + 30000; at += 1000) {
            long lastMove = at - (at % 5000);              // the last marker: never more than five seconds old
            if (!"".equals(TurnMark.watch(t1, lastMove, at))) cut = true;
        }
        t(!cut, "a 30-second stage that marks its progress every 5s is never cut off");
        // THE SAME 30 SECONDS WITH NO MARKER IS A HANG, and it is cut at the short cap.
        t("STUCK".equals(TurnMark.watch(t1, t1, t1 + 30000)), "the same 30 seconds with no marker is a hang");
        // AND A STEP THAT DECLARED ITSELF LONG IS LEFT ALONE even with no marker, because a page can take 25 seconds
        TurnMark.beginLong("page");
        t("".equals(TurnMark.watch(t1, t1, t1 + 25000)), "a step that declared itself long is not cut at 12s");
        t("TOO_LONG".equals(TurnMark.watch(t1, t1, t1 + TurnMark.TURN_CAP_MS + 1)),
                "but a long step that never comes back still ends the turn");
        TurnMark.endLong();
        t(TurnMark.longNow() == 0, "and the declaration is taken back");

        // A WATCHDOG BELONGS TO ITS TURN (gate review, 22 December): after a new turn starts, the old watchdog must
        // not judge it - two watchdogs on one turn would say «معلش مسمعتش» twice.
        TurnMark.reset();
        int first = TurnMark.turn();
        TurnMark.reset();
        int second = TurnMark.turn();
        t(second != first, "every turn has its own number: " + first + " then " + second);
        t(TurnMark.turn() == second, "and the turn in flight is the new one");

        // A NEW TURN NEVER STARTS BLIND-FOLDED (gate review, 22 December): a download that declared itself long and
        // never took it back must not leave the watchdog blind for the next turn's first 45 seconds.
        TurnMark.beginLong("download");
        t(TurnMark.longNow() == 1, "a long step is declared");
        TurnMark.reset();
        t(TurnMark.longNow() == 0, "and a new turn starts with the watchdog able to see");

        // A TURN THE WATCHDOG ENDED DOES NOTHING MORE (gate review, 22 December): the cut turn only heard «قولها تاني»
        // and went on executing - one sentence sent the message twice, and the door was told twice for one turn.
        TurnMark.reset();
        t(!TurnMark.expired(), "a fresh turn is not ended");
        TurnMark.expire();
        t(TurnMark.expired(), "a turn the watchdog ended says so, and every commit point asks");
        TurnMark.reset();
        t(!TurnMark.expired(), "and the turn after it is not ended by the one before");

        System.out.println(bad == 0 ? "PASS WatchdogTest" : "FAIL WatchdogTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
