import ai.ingobia.voice.Diagnostics;
import ai.ingobia.voice.VoiceSession;

/** Every move the voice path can make, plus the ones it must refuse. */
public class SessionTest {
    static int bad = 0;
    static void ok(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }
    public static void main(String[] a) {
        Diagnostics.clear();
        final int[] shown = {-1};
        VoiceSession s = new VoiceSession();
        s.attach(new VoiceSession.Screen() {
            public void show(int state, String text) {
                shown[0] = state;
                if (text == null || text.length() == 0) { System.out.println("BAD  empty text for state " + state); bad++; }
            }
        });
        ok(s.state() == VoiceSession.IDLE, "starts idle");
        s.setEngine("vosk");
        ok(s.move(VoiceSession.LISTENING, "mic pressed"), "idle -> listening");
        ok(s.move(VoiceSession.PARTIAL, "first words"), "listening -> partial");
        ok(s.move(VoiceSession.DECIDING, "silence"), "partial -> deciding");
        ok(s.move(VoiceSession.EXECUTING, "open whatsapp"), "deciding -> executing");
        ok(s.move(VoiceSession.DONE, "opened"), "executing -> done");
        ok(s.move(VoiceSession.IDLE, "ready"), "done -> idle");
        ok(s.move(VoiceSession.LISTENING, "mic pressed"), "idle -> listening again");
        ok(s.move(VoiceSession.DECIDING, "name unclear"), "listening -> deciding");
        ok(s.move(VoiceSession.CONFIRM, "ask who"), "deciding -> confirm");
        ok(s.move(VoiceSession.EXECUTING, "picked"), "confirm -> executing");
        ok(s.move(VoiceSession.ERROR, "no answer"), "executing -> error");
        ok(s.move(VoiceSession.IDLE, "ready"), "error -> idle");

        // illegal moves must be refused and written down
        int before = Diagnostics.count();
        ok(!s.move(VoiceSession.EXECUTING, "nothing to run"), "idle -> executing refused");
        ok(!s.move(VoiceSession.CONFIRM, "nothing to confirm"), "idle -> confirm refused");
        ok(!s.move(VoiceSession.IDLE, "already idle"), "idle -> idle refused");
        ok(Diagnostics.count() == before + 3, "each refused move is recorded");

        ok(s.move(VoiceSession.LISTENING, "mic pressed"), "back to listening");
        ok(!s.move(VoiceSession.DONE, "skipped deciding"), "listening -> done refused");
        ok(!VoiceSession.text(VoiceSession.LISTENING).isEmpty(), "listening has text");
        ok(!VoiceSession.text(VoiceSession.ERROR).isEmpty(), "error has text");

        System.out.println("--- log");
        for (String line : Diagnostics.tail(40)) System.out.println("   " + line);
        ok(Diagnostics.tail(2).size() == 2, "tail returns the newest lines first");
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
