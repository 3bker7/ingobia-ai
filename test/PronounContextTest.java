import ai.ingobia.voice.PronounTarget;
import ai.ingobia.voice.TaskState;

/**
 * A pronoun is a name he said earlier in the same conversation - and nothing else.
 *
 * Owner's correction, 17 December: not the call log, not a guess. Four cases must ask and never send: a name older
 * than the window, a name from another channel, a plural, and a name whose context was cleared.
 */
public final class PronounContextTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; System.out.println("OK   " + what); return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        long now = 1_000_000L;
        String voice = "voice";

        // the four cases that must ask
        ok("a name older than the window asks", "".equals(
                PronounTarget.resolve("ابعتلها اني جاي", "سارة", now - PronounTarget.WINDOW_MS - 1, now, voice, voice)));
        ok("a name from another channel asks", "".equals(
                PronounTarget.resolve("ابعتلها اني جاي", "سارة", now - 1000, now, "whatsapp", voice)));
        ok("«هم» is never one person", "".equals(
                PronounTarget.resolve("قولهم اني جاي", "سارة", now - 1000, now, voice, voice)));
        ok("a cleared context asks", "".equals(
                PronounTarget.resolve("ابعتلها اني جاي", "", 0, now, voice, voice)));

        // and the case that may go ahead: the same name, just said, on this channel
        ok("a name said a moment ago on this channel is the pronoun", "سارة".equals(
                PronounTarget.resolve("ابعتلها اني جاي", "سارة", now - 1000, now, voice, voice)));
        ok("«ابعتلي» is him, so it names nobody", "".equals(
                PronounTarget.resolve("ابعتلي رسالة", "سارة", now - 1000, now, voice, voice)));

        // the words are said back before anything leaves
        ok("the confirmation names the person and the words",
                "هبعت لـسارة: جاي بكرة، تمام؟".equals(PronounTarget.line("سارة", "جاي بكرة")));
        ok("with no name it asks who", PronounTarget.line("", "جاي بكرة").indexOf("مين") >= 0);

        // a named person is not a pronoun: the normaliser splits «لمحمود» into «ل محمود»
        System.out.println("     debug: «ابعت لمحمود» reads as [" + PronounTarget.of("ابعت لمحمود")
                + "] tokens=[" + PronounTarget.debugTokens("ابعت لمحمود") + "]");
        ok("«ابعت لمحمود» is not a pronoun", PronounTarget.NONE.equals(PronounTarget.of("ابعت لمحمود")));
        ok("«ابعتله» is him", PronounTarget.HIM.equals(PronounTarget.of("ابعتله الرسالة")));
        ok("«قولها» is her", PronounTarget.HER.equals(PronounTarget.of("قولها اني جاي")));
        ok("«كلمهم» is a plural", PronounTarget.THEM.equals(PronounTarget.of("كلمهم بكرة")));

        // the same rule on the path the app actually runs: TaskState is what turns a pronoun into a person
        TaskState st = new TaskState();
        st.ran("SEND", "سارة", "سارة", "0100", "p1", 1_000_000L);
        ok("the path sends «ابعتله كمان» to the name just used",
                "سارة".equals(st.recipientFor("ابعتله كمان", 1_000_000L + 60_000L)));
        ok("the path asks for «كلمهم» even with a fresh name",
                st.recipientFor("كلمهم", 1_000_000L + 60_000L).length() == 0);
        ok("the path does not turn «ابعت لمحمود» into the last person",
                st.recipientFor("ابعت لمحمود جاي بكرة", 1_000_000L + 60_000L).length() == 0);
        ok("the path asks once the window has passed",
                st.recipientFor("ابعتله كمان", 1_000_000L + TaskState.RECIPIENT_TTL_MS + 1).length() == 0);
        TaskState cleared = new TaskState();
        cleared.ran("SEND", "سارة", "سارة", "0100", "p1", 1_000_000L);
        cleared.failed("مش لاقي", 1_000_000L + 1000L);
        ok("the path asks after the task was cleared",
                cleared.recipientFor("ابعتله كمان", 1_000_000L + 60_000L).length() == 0);

        System.out.println("PronounContextTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
