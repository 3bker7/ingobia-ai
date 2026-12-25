import ai.ingobia.voice.Command;
import ai.ingobia.voice.PronounTarget;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Vague;

/**
 * «اتصل بيه» names nobody, so the app asks who.
 *
 * <p>Found 25 December while measuring the call path: «اتصل بيه» and «رن عليه» were read as a call to a person
 * called «بيه» / «عليه» - the pronoun went into the name and the app went looking for a contact by that spelling.
 * The app already asks «أكلم مين؟» for «كلمني» and «ابعتله رسالة», so this is the same rule reaching a place that
 * missed it, not a new preference.
 *
 * <p>The rule lives in {@code PronounTarget.isThePronoun}: the name handed back is the pronoun itself, judged by
 * whether it sits inside the pronoun phrase that matched in the sentence - so it holds for every pronoun that class
 * knows, and for any added later, without a second word list.
 */
public final class PronounCallTest {

    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static String act(String said) {
        ShippedPath.lastConfirm = false;
        return ShippedPath.act(said, true, true, new String[1]);
    }

    static Command call(String said, String target) {
        Command c = new Command();
        c.type = Command.CALL;
        c.raw = said;
        c.target = target;
        return c;
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        ai.ingobia.voice.KnownApps.load("assets/apps.tsv");
        ShippedPath.fixNow(java.time.ZonedDateTime.of(2026, 12, 23, 23, 0, 0, 0,
                java.time.ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli());

        // ---- a pronoun with no name behind it asks, and the question is the one the app already asks ----
        String[] pronouns = {"اتصل بيه", "رن عليه", "كلمها", "اتصل بيها", "كلمهم"};
        for (String said : pronouns) {
            String got = act(said);
            ok("ASK".equals(got), "«" + said + "» is not an ask: " + got + " " + ShippedPath.detail(said));
        }

        // ---- a name he said is still a call ----
        String[] named = {"اتصل بمحمود", "كلم طارق", "اتصل على هدير"};
        for (String said : named) {
            String got = act(said);
            ok("CALL".equals(got), "«" + said + "» is not a call: " + got + " " + ShippedPath.detail(said));
        }

        // ---- the rule itself, on the command, without the sentence around it ----
        ok(Vague.noObject(call("اتصل بيه", "بيه")), "a call whose whole target is «بيه» is not a sentence with no object");
        ok(!Vague.noObject(call("اتصل بمحمود", "محمود")), "«محمود» was read as a pronoun");
        ok(PronounTarget.isThePronoun("اتصل بيه", "بيه"), "«بيه» in «اتصل بيه» is not read as the pronoun");
        ok(PronounTarget.isThePronoun("رن عليها", "عليها"), "«عليها» in «رن عليها» is not read as the pronoun");
        ok(!PronounTarget.isThePronoun("اتصل بمحمود", "محمود"), "«محمود» was read as a pronoun");
        ok(!PronounTarget.isThePronoun("كلم ماما بكرة", "ماما"), "«ماما» was read as a pronoun");

        System.out.println("PronounCallTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
