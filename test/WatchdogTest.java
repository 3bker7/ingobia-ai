import ai.ingobia.voice.TurnMark;
import ai.ingobia.voice.MemoryLine;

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

        // A TURN THAT IS SLOW BUT STILL MOVING IS NOT STOPPED (main, 22 December): late() asks whether the WATCHDOG
        // ended this turn, not whether it passed a cap. A twenty-second turn that keeps marking its stages runs.
        TurnMark.reset();
        int slow = TurnMark.turn();
        long start = System.currentTimeMillis();
        TurnMark.start(start);
        t(TurnMark.watch(start, start + 19000, start + 20000).length() == 0,
                "a turn that moved a second ago is still working at twenty seconds");
        t(!TurnMark.expired(slow), "and it was never ended, so it runs");
        t(TurnMark.startedAt() == start, "and it remembers when it began, which is the memory line's time");

        // AN ENDED TURN STAYS ENDED (gate review, 22 December): asking with the number in flight would let the cut
        // turn through the moment he repeated himself.
        TurnMark.expire();
        t(TurnMark.expired(slow), "the ended turn is ended");
        TurnMark.reset();
        t(TurnMark.expired(slow), "and a new turn does not un-end it");
        t(!TurnMark.expired(TurnMark.turn()), "while the new turn is not ended");

        // A CUT TURN DOES NOT TOUCH THE TURN IN FLIGHT (gate review, 22 December): the fields are static, so the cut
        // turn's finish closed the new turn and its «ran» mark landed on it - the new turn had no watchdog at all.
        TurnMark.reset();
        int wasCut = TurnMark.turn();
        TurnMark.reset();
        int fresh = TurnMark.turn();
        TurnMark.finish(wasCut);
        t(!TurnMark.isDone(fresh), "the cut turn's finish does not close the turn in flight");
        t(TurnMark.isDone(wasCut), "while the cut turn is done by definition");
        TurnMark.ran(wasCut, "WA_MESSAGE", "someone");
        t(TurnMark.ranType().length() == 0, "and its mark does not land on the turn in flight");
        TurnMark.ran(fresh, "WA_STATUS", "theirs");
        t("WA_STATUS".equals(TurnMark.ranType()), "while the turn in flight's own mark does");
        TurnMark.finish(fresh);
        t(TurnMark.isDone(fresh), "and the turn in flight closes itself");

        // THE STORE ITSELF REFUSES A CLOSED TURN'S LINE (gate review, 22 December): the refusal used to live in the
        // calling path, so a caller nobody thought of - a background path, a feature added later - wrote the same
        // wrong line in silence.
        TurnMark.reset();
        int writing = TurnMark.turn();
        t(MemoryLine.accept(writing), "an open turn may write its line");
        TurnMark.expire();
        t(!MemoryLine.accept(writing), "a turn the watchdog ended may not");
        t(MemoryLine.closed(writing), "and the store can say why");
        TurnMark.reset();
        t(MemoryLine.accept(TurnMark.turn()), "the turn after it may write its own");
        long mine = MemoryLine.take(writing, 1000L);
        long next = MemoryLine.take(TurnMark.turn(), 2000L);
        t(next > mine, "and its line is later than the cut turn's, whatever order they are written in");

        System.out.println(bad == 0 ? "PASS WatchdogTest" : "FAIL WatchdogTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
