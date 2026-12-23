/**
 * A call to a man named by his trade, after main's decision of 23 December: look him up, then confirm.
 *
 * <p>«رن على العمدة» and «كلم البقال» are two of the rows the set nobody here wrote was asking about. The app knew
 * the word was a role and never asked the phone whether it had one, so it answered «أنهي دكتور؟» - a question the
 * address book could have answered itself - and on the foreign set «رن على العمدة» answered «مفهمتش».
 *
 * <p>The 19 December rule is not weakened here, it is kept where it belongs: nothing rings on a match alone, because
 * the confirmation screen stands between the match and the ring for every call. What changes is that the address book
 * is asked first, and that "I do not have that name" is followed by a question he can answer.
 */
public final class RoleCallTest {

    private static int passed = 0, failed = 0;

    private static void check(String what, boolean ok) {
        if (ok) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        // the reading: a call to a role is a call, with the role word as the target
        String[][] calls = {
            {"كلم الدكتور", "الدكتور"},
            {"رن على العمدة", "العمدة"},
            {"اتصل بالمعلم", "المعلم"},
            {"رن على الجزار", "الجزار"},
            {"كلم البقال", "البقال"},
            {"اتصل بالمهندس", "المهندس"},
        };
        for (String[] row : calls) {
            ai.ingobia.voice.Command c = ai.ingobia.voice.CommandParser.parse(row[0]);
            check("«" + row[0] + "» is a call", c.type == ai.ingobia.voice.Command.CALL);
            check("and its target is «" + row[1] + "»", row[1].equals(c.target));
        }
        // the address book decides, so the phone column and not the asked column. PHONE is a role the mirror knows,
        // OK is a word it treats as a name - both end in the same place, the phone's lookup, and neither is a refusal.
        for (String[] row : calls) {
            ai.ingobia.voice.Command c = ai.ingobia.voice.CommandParser.parse(row[0]);
            String st = ai.ingobia.voice.ShippedPath.recipientState(c);
            check("the address book decides «" + row[0] + "» (was " + st + ")", "PHONE".equals(st) || "OK".equals(st));
        }
        // a role with a name after it is still the address book's, as it was before
        ai.ingobia.voice.Command two = ai.ingobia.voice.CommandParser.parse("كلم الدكتور أحمد");
        String st2 = ai.ingobia.voice.ShippedPath.recipientState(two);
        check("a role with a name goes to the address book too (was " + st2 + ")", "PHONE".equals(st2) || "OK".equals(st2));

        // the lookup: the word anywhere in the saved name, because «عم محمد البقال» is how it is saved
        check("«البقال» finds «عم محمد البقال»", ai.ingobia.voice.Names.score("عم محمد البقال", "البقال") >= 70);
        check("«العمدة» finds «العمدة محمود»", ai.ingobia.voice.Names.score("العمدة محمود", "العمدة") >= 70);
        check("a name saved exactly as he says it is certain",
                ai.ingobia.voice.Names.score("البقال", "البقال") == 100);
        // and a word that is nobody is not a match: the app says so instead of ringing a stranger
        check("«البقال» does not match «محمد أحمد»", ai.ingobia.voice.Names.score("محمد أحمد", "البقال") < 70);

        // the words when nobody matches: what was not found, then the question he can answer
        String none = ai.ingobia.voice.Roles.notFound("البقال");
        check("the none answer says what it could not find", none.indexOf("مش لاقي") >= 0 && none.indexOf("البقال") >= 0);
        check("and asks what he calls him", none.indexOf("بتنده عليه إيه") >= 0 && none.endsWith("؟"));

        System.out.println("RoleCallTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
