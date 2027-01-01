import ai.ingobia.voice.Clock;
import ai.ingobia.voice.ReasonHour;

/**
 * The reason word is compared on its bare form, so the way people actually type it reaches the same hour.
 *
 * <p>Found 2 January 2027 by mutation M10, which removes the trailing-letter strip in {@link ReasonHour#bare} and
 * survived the whole suite: nothing measured what the strip does. With it, «حط منبه النومه» is ten at night, because
 * «النومه» and «النوم» are one word in speech. Without it the word is not in the table at all, so the app asks
 * «الساعة ٨ الصبح؟» for a bedtime, or leaves the reminder with no time - a guess offered where the table had the
 * answer. The two spellings are the same sentence to the person typing it.
 *
 * <p>What this does NOT say: a word that merely contains a table word is not that word. «النملة» is not «نوم», and the
 * table is asked word by word, never by substring.
 */
public final class ReasonFormTest {

    static final long NOW = 1797685200000L;   // Saturday 19 December 2026, 15:00 Cairo
    static int pass = 0, fail = 0;

    static void ok(boolean cond, String what) {
        if (cond) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // the hour the table gives the bare word, for both spellings of the last letter
        ok(ReasonHour.hour("النوم") == 22, "the table's own word is ten at night: " + ReasonHour.hour("النوم"));
        ok(ReasonHour.hour("النومه") == 22, "«النومه» with ه is the same word: " + ReasonHour.hour("النومه"));
        ok(ReasonHour.hour("النومة") == 22, "«النومة» with ة is the same word: " + ReasonHour.hour("النومة"));
        ok(ReasonHour.known("النومه"), "«النومه» is a reason the table knows");
        ok(ReasonHour.known("بالنومه"), "«بالنومه» is a reason the table knows");

        // and the sentence end to end, both families: a bedtime sets ten at night, it does not ask for an hour
        Clock.Alarm al = Clock.alarm("حط منبه النومه", NOW);
        ok(al.at > NOW && al.say.contains("١٠:٠٠ م"), "«حط منبه النومه» is ten at night: " + al.say);
        Clock.Timer tm = Clock.reminder("فكرني بالنومه", NOW);
        ok(tm.ms > 0 && tm.say.contains("١٠:٠٠ م"), "«فكرني بالنومه» is ten at night: " + tm.say);

        // a word that is not the reason is not reached by substring: the table is asked word by word
        ok(!ReasonHour.known("النمله"), "«النمله» is not a reason in the table");
        ok(ReasonHour.hour("النمله") == ReasonHour.DEFAULT,
                "a word that is not in the table falls to the one default: " + ReasonHour.hour("النمله"));

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
