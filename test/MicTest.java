import ai.ingobia.voice.Mic;

/**
 * Nothing is heard unless he presses: the microphone is closed by default, open while he holds «اتكلم», and open all
 * the time only when he turned that on himself and read what it costs.
 *
 * <p>Why it matters, 16 December: the engine produced a command on 48 of 80 clips of ordinary speech, so an open
 * microphone takes an order out of the television.
 */
public class MicTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) {
        // the default: closed, with nothing pressed
        t(Mic.OFF.equals(Mic.mode(false, false)), "with nothing pressed the microphone is closed");
        t(!Mic.listening(false, false), "and it is not listening");
        t(!Mic.listening(false, false), "the app does not listen on its own");

        // he presses: open for that one thing, and closed again when he lets go
        t(Mic.ONCE.equals(Mic.mode(false, true)), "pressing «اتكلم» opens it once");
        t(Mic.listening(false, true), "and then it listens");
        t(Mic.OFF.equals(Mic.mode(false, false)), "letting go closes it again");

        // always-on is his choice, and it wins while it is on
        t(Mic.CONTINUOUS.equals(Mic.mode(true, false)), "always-on listens without a press");
        t(Mic.CONTINUOUS.equals(Mic.mode(true, true)), "and it is still the same thing while he presses");

        // the price is on the screen, in his words
        t(Mic.WARN.indexOf("بيغلط") > 0, "the warning says it gets it wrong more");
        t(Mic.WARN.indexOf("بيسخّن") > 0, "and that it heats the phone");
        t(Mic.continuousLabel(false).indexOf("مقفول") > 0, "the always-on button says it is off to begin with");
        t(Mic.continuousLabel(true).indexOf("شغال") > 0, "and says so when it is on");
        t(Mic.openLine(false, false).indexOf("مش سامع") >= 0, "when it is closed the screen says it is not listening");
        t(Mic.openLine(false, true).indexOf("اتكلم") > 0, "and when he presses it tells him to speak and let go");
        System.out.println(bad == 0 ? "MIC: PASS" : "MIC: FAIL " + bad);
        if (bad > 0) System.exit(1);
    }
}
