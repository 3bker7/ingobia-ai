import ai.ingobia.voice.AppIds;

/**
 * The id catalogue: what it knows, what it is allowed to claim, and what an app update does to it.
 */
public class AppIdsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        AppIds c = AppIds.start();
        ok("the six apps he named are there", c.size() == 6);
        ok("WhatsApp is a real package", c.get("com.whatsapp") != null);
        ok("YouTube is a real package", c.get("com.google.android.youtube") != null);

        // nothing is trusted before it was confirmed: a fresh install knows where to look, not where things are
        ok("nothing is trusted at the start", c.trusted("com.whatsapp", AppIds.SEND, "2.24.1").equals(""));
        ok("and every role is waiting to be confirmed", c.trust("com.whatsapp", "2.24.1")[0] == 0);
        ok("an app nobody added has no hints", c.hints("com.example.nothing").isEmpty());
        ok("and no trusted id", c.trusted("com.example.nothing", AppIds.SEND, "1").equals(""));

        // a confirmation on this version is usable
        c.confirm("com.whatsapp", AppIds.SEND, "com.whatsapp:id/send", "2.24.1", 1000L);
        ok("a confirmed id on the installed version is trusted",
                c.trusted("com.whatsapp", AppIds.SEND, "2.24.1").equals("com.whatsapp:id/send"));
        ok("it is not trusted on a different version",
                c.trusted("com.whatsapp", AppIds.SEND, "2.24.2").equals(""));
        ok("the count reflects one confirmed of one known", c.trust("com.whatsapp", "2.24.1")[0] == 1);

        // an empty confirmation is not a confirmation
        c.confirm("com.whatsapp", AppIds.TEXT, "", "2.24.1", 1000L);
        ok("an empty id cannot be confirmed", c.get("com.whatsapp").get(AppIds.TEXT) == null);

        // an app update turns confirmations into leads
        c.appUpdated("com.whatsapp");
        ok("after an update the id is no longer trusted",
                c.trusted("com.whatsapp", AppIds.SEND, "2.24.1").equals(""));
        ok("but the id is kept as a lead to look for",
                c.get("com.whatsapp").get(AppIds.SEND) != null
                        && c.get("com.whatsapp").get(AppIds.SEND).id.equals("com.whatsapp:id/send"));
        ok("and it is counted as waiting", c.trust("com.whatsapp", "2.24.1")[1] >= 1);

        // what was confirmed survives a restart, and what was not confirmed is not invented on load
        AppIds c2 = AppIds.start();
        c2.confirm("org.telegram.messenger", AppIds.SEARCH, "org.telegram.messenger:id/search", "10.2", 5000L);
        String saved = c2.save();
        AppIds back = AppIds.load(saved);
        ok("a confirmed id survives a restart",
                back.trusted("org.telegram.messenger", AppIds.SEARCH, "10.2")
                        .equals("org.telegram.messenger:id/search"));
        ok("and an unconfirmed one is not invented by loading",
                back.trusted("com.facebook.katana", AppIds.SEND, "1").equals(""));
        ok("a malformed line is skipped rather than trusted",
                AppIds.load("junk\ncom.whatsapp\tx\ty\tz\tnotanumber\n").trusted("com.whatsapp", "x", "z").equals(""));

        // the line is honest about how much is usable
        ok("the log line shows confirmed over known",
                c2.line("10.2").contains("Telegram=1/1"));

        System.out.println("AppIdsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
