import ai.ingobia.voice.SafeLog;

/**
 * The container that makes a leak impossible rather than forbidden: it cannot hold a name or a sentence,
 * whatever a caller passes it.
 */
public class SafeLogTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, Object got, Object want) {
        ok(what + " (got " + got + ", want " + want + ")", got == null ? want == null : got.equals(want));
    }

    static String last() {
        java.util.List<String> l = SafeLog.lines(1);
        return l.isEmpty() ? "" : l.get(0);
    }

    public static void main(String[] a) throws Exception {
        SafeLog.clear();

        // ---- codes and states go in as they are ----
        SafeLog.add("CMD", "CALL");
        SafeLog.add("RUN", "WA_MESSAGE", "OK", "1200MS");
        eq("a code and tokens are kept", last(), "RUN · WA_MESSAGE · OK · 1200MS");

        // ---- a person cannot get in ----
        SafeLog.add("CMD", "محمود");
        eq("an Arabic name is refused", last(), "CMD · ?");
        SafeLog.add("CMD", "اتصل على محمود");
        eq("a whole Arabic sentence is refused", last(), "CMD · ?");
        SafeLog.add("رسالة", "CALL");
        eq("an Arabic code is refused too", last(), "? · CALL");
        SafeLog.add("CMD", "سارة ومحمود");
        ok("no Arabic reaches any line",
                SafeLog.lines(10).toString().indexOf('م') < 0);

        // ---- a token stays a token ----
        SafeLog.add("CMD", "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789");
        ok("a long token is cut to the token length", last().length() <= 6 + SafeLog.TOKEN_MAX);
        SafeLog.add("CMD", "with space");
        eq("a phrase is not a token", last(), "CMD · ?");

        // ---- the ring: oldest first, capped, and it forgets the oldest first ----
        SafeLog.clear();
        for (int i = 1; i <= 5; i++) SafeLog.add("STEP", "N" + i);
        eq("the ring keeps what fits", SafeLog.count(), 5);
        eq("lines are oldest first", SafeLog.lines(3).get(2), "STEP · N5");
        eq("the window is the last n", SafeLog.lines(2).get(0), "STEP · N4");
        SafeLog.clear();
        for (int i = 0; i < SafeLog.MAX + 10; i++) SafeLog.add("STEP", "N" + i);
        eq("the ring is capped", SafeLog.count(), SafeLog.MAX);
        ok("the oldest entries went first", SafeLog.lines(1).get(0).indexOf("N" + (SafeLog.MAX + 9)) >= 0);

        System.out.println("SafeLogTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
