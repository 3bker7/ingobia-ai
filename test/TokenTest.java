import ai.ingobia.voice.Token;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;

/**
 * One press, one action: a token is taken once, expires, and a recreated screen finds nothing to run.
 */
public class TokenTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static File root() {
        File d = new File(".").getAbsoluteFile();
        for (int i = 0; i < 3 && d != null; i++) {
            if (new File(d, "AndroidManifest.xml").exists()) return d;
            d = d.getParentFile();
        }
        return new File(".");
    }

    static String read(String rel) {
        try {
            return new String(Files.readAllBytes(new File(root(), rel).toPath()), Charset.forName("UTF-8"));
        } catch (Throwable t) {
            return "";
        }
    }

    public static void main(String[] a) {
        long t = 9000000L;
        Token.clearAll();

        // the normal press
        String id = Token.put("status", "صلي على النبي", t);
        ok("the payload comes back once", "صلي على النبي".equals(Token.take("status", id, t + 1000)));
        ok("and never twice", Token.take("status", id, t + 1001) == null);
        ok("the second press is told it was used", Token.said(id).equals(Token.SAID_USED));

        // a recreated activity with the same intent: the id is the same, the token is gone
        String id2 = Token.put("route", "{\"steps\":[]}", t);
        ok("the first screen takes it", Token.take("route", id2, t + 500) != null);
        ok("a recreated screen with the same id finds nothing", Token.take("route", id2, t + 600) == null);

        // expiry
        String id3 = Token.put("call", "01000000000", t);
        ok("an expired token is refused", Token.take("call", id3, t + Token.LIFE_MS + 1) == null);
        ok("and it says the screen is old", Token.said(id3).equals(Token.SAID_EXPIRED));

        // a token is not transferable between screens
        String id4 = Token.put("status", "x", t);
        ok("the wrong kind cannot take it", Token.take("call", id4, t + 100) == null);

        // unknown ids
        ok("an unknown id takes nothing", Token.take("status", "nope", t) == null);
        ok("a null id takes nothing", Token.take("status", null, t) == null);

        // cancel
        String id5 = Token.put("status", "x", t);
        Token.cancel(id5);
        ok("a cancelled token is gone", Token.take("status", id5, t + 100) == null);

        // the same payload twice is two different actions, each taken once
        String a1 = Token.put("call", "0100", t);
        String a2 = Token.put("call", "0100", t);
        ok("two confirmations are two tokens", !a1.equals(a2));
        ok("each taken once", Token.take("call", a1, t + 100) != null && Token.take("call", a2, t + 100) != null);
        ok("and neither again", Token.take("call", a1, t + 200) == null && Token.take("call", a2, t + 200) == null);

        // --- one case per confirmation screen, shaped the way Android recreates it: the same intent, the same
        // id, and a fresh activity whose guard field starts false again
        String statusId = Token.put("status", "صلي على النبي", t);
        String firstScreen = Token.take("status", statusId, t + 100);
        String recreatedScreen = Token.take("status", statusId, t + 200);
        ok("the status screen runs once", firstScreen != null);
        ok("a recreated status screen is refused", recreatedScreen == null);

        String routeId = Token.put("route", "{\"pkg\":\"com.whatsapp\",\"steps\":[]}", t);
        ok("the route screen runs once", Token.take("route", routeId, t + 100) != null);
        ok("a recreated route screen is refused", Token.take("route", routeId, t + 200) == null);

        String callId = Token.put("call", "محمود\u0001" + "01000000000", t);
        ok("the call screen runs once", Token.take("call", callId, t + 100) != null);
        ok("a recreated call screen is refused", Token.take("call", callId, t + 200) == null);

        // --- and the three screens actually use the token rather than a field
        String[] screens = {"ConfirmStatus.java", "ConfirmRoute.java", "ConfirmCall.java"};
        for (int i = 0; i < screens.length; i++) {
            String src = read("src/ai/ingobia/voice/" + screens[i]);
            ok(screens[i] + " takes a one-shot token", src.indexOf("Token.take(") > 0);
            ok(screens[i] + " no longer reads its payload from the intent",
                    src.indexOf("getStringExtra(EXTRA_TEXT)") < 0 && src.indexOf("getStringExtra(EXTRA_PLAN)") < 0
                            && src.indexOf("getStringExtra(EXTRA_NUMBER)") < 0);
        }

        System.out.println("TokenTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
