import ai.ingobia.voice.Compose;

/**
 * Composition skills: earned, decaying, all or nothing. Each of the three limits is a way this goes wrong when it
 * is missing, so each one is pinned here.
 */
public class ComposeTest {

    static int pass = 0, fail = 0;

    static String read(String p) {
        try { return new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(p)),
                java.nio.charset.StandardCharsets.UTF_8); } catch (Throwable t) { return ""; }
    }

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        long now = 1000000L;
        String[] open = {"OPEN com.whatsapp", "TAP status", "TYPE text", "TAP send"};

        // earned: a sequence with a step that was not confirmed is not kept
        ok("one step is not a sequence", Compose.eligible(new String[]{"OPEN"}, true, false, false).length() > 0);
        ok("an unconfirmed step blocks it",
                Compose.eligible(open, false, false, false).length() > 0);
        ok("a question in the middle blocks it", Compose.eligible(open, true, true, false).length() > 0);
        ok("a correction in the middle blocks it", Compose.eligible(open, true, false, true).length() > 0);
        ok("a clean run of confirmed steps is eligible", Compose.eligible(open, true, false, false).equals(""));

        Compose c = new Compose();
        ok("nothing is kept from a run that did not earn it",
                c.record(open, false, false, false, now, "نشر حالة") == null && c.size() == 0);

        Compose.Skill s = c.record(open, true, false, false, now, "نشر حالة");
        ok("a clean run is kept", s != null && c.size() == 1);
        ok("one clean run is a lead, not a route", !s.usable(now + 1000));
        s = c.record(open, true, false, false, now, "نشر حالة");
        ok("and it is usable after two clean runs", s != null && s.usable(now + 1000));
        // a flow that carries the screen it was learned on, so the update question is about the version alone.
        // Its own Compose, because recording again here would raise this one's count and change what follows.
        Compose upd = new Compose();
        java.util.List<String> learnedOn = java.util.Arrays.asList("واتساب", "زر الإرسال");
        upd.record(open, true, false, false, now, "نشر حالة", 77, learnedOn);
        final Compose.Skill forUpdate = upd.record(open, true, false, false, now, "نشر حالة", 77, learnedOn);

        // improving with use: the same sequence working again raises its count
        c.record(open, true, false, false, now + 5000, "نشر حالة");
        ok("working again raises the count", c.get(open).cleanRuns == 3);
        ok("and refreshes when it last worked", c.get(open).lastOkMs == now + 5000);

        // decaying
        ok("it is still usable inside the decay window", c.get(open).usable(now + 5000 + Compose.DECAY_MS - 1));
        ok("and not usable after it", !c.get(open).usable(now + 5000 + Compose.DECAY_MS + 1));
        ok("a stale sequence is not in the usable list", c.usable(now + 5000 + Compose.DECAY_MS + 1).isEmpty());

        // all or nothing
        c.failed(open, now + 9000);
        ok("a failure demotes the whole sequence", !c.get(open).usable(now + 9000));
        ok("the steps are kept as a lead rather than trimmed", c.get(open).steps.length == open.length);
        ok("and the clean count is gone", c.get(open).cleanRuns == 0);

        // what is saved survives a restart, and nothing unconfirmed is invented on load
        Compose c2 = new Compose();
        c2.record(open, true, false, false, now, "نشر حالة");
        c2.record(open, true, false, false, now, "نشر حالة");
        String saved = c2.save();
        Compose back = Compose.load(saved);
        ok("a kept sequence survives a restart", back.size() == 1 && back.get(open) != null);
        ok("and it is usable again on the stored time", back.get(open).usable(now + 1000));
        ok("a malformed line is skipped rather than trusted",
                Compose.load("junk\nx\ty\tz\n").size() == 0);

        // an update of Ingobia is not a reason to forget a flow: the screen it was learned on is the guard
        ok("a flow learned on an older Ingobia still runs after an update",
                forUpdate.usable(now + 1000, forUpdate.versionCode + 1));
        ok("and the version that matches changes nothing", forUpdate.usable(now + 1000, forUpdate.versionCode));
        // the screen guard is RouteKey's and is covered where it lives; here the point is only that the version
        // is no longer the thing that decides. A flow recorded without a screen fingerprint has nothing to compare,
        // which is why the two checks above are the ones that matter.

        // a flow with no screen fingerprint is refused where the press happens, because only there is the screen
        // in front known (16 December). That guard is in ListeningService and is checked by name here.
        String svc = read("src/ai/ingobia/voice/ListeningService.java");
        ok("a flow with no fingerprint is treated as moved, not as passing",
                svc.indexOf("mine.screen.isEmpty() || !RouteKey.sameScreen") > 0);

        System.out.println("ComposeTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
