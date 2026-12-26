import ai.ingobia.voice.Needs;

/**
 * A bare name is a program the app could not find, and it says which one.
 *
 * <p>BUILD DECISION, 23 December: «سي أي بي» and «كول اوف ديوتي» - a program name alone, with no verb - were answered
 * «مفهمتش — قولها تاني بكلامك», which tells him nothing he can act on and asks him to repeat a sentence the app heard
 * perfectly. The line now names what it looked for, in the same words the open path uses, so he knows whether to say
 * the name differently or stop asking for that program.
 *
 * <p>The other end matters as much: a sentence with a verb keeps its own question, a word that stands in for a name
 * («البرنامج»، «حاجة») is not a program, and an app the phone knows never reaches this line at all - it opens.
 */
public class BareNameTest {
    static int pass = 0, fail = 0;

    static void ok(boolean c, String what) {
        if (c) { pass++; System.out.println("ok   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) {
        String cp = Needs.ask("سي أي بي");
        // A QUESTION, NOT A CLAIM (main, 25 December): the phrase is name-shaped, so the app asks about it and keeps
        // the name for the yes - «مش لاقي برنامج اسمه …» said before he answered tells him the app already searched.
        ok(cp.contains("تقصد برنامج اسمه") && cp.contains("سي أي بي"), "«سي أي بي» is asked about by name: " + cp);
        String cod = Needs.ask("كول اوف ديوتي");
        ok(cod.contains("تقصد برنامج اسمه") && cod.contains("كول اوف ديوتي"), "and «كول اوف ديوتي»: " + cod);
        ok(!Needs.ask("ابعت رسالة").contains("تقصد برنامج"), "a sentence with a verb keeps its own question: " + Needs.ask("ابعت رسالة"));
        ok(!Needs.ask("البرنامج").contains("تقصد برنامج"), "a word that stands in for a name is not a program: " + Needs.ask("البرنامج"));
        ok(!Needs.ask("حاجة").contains("تقصد برنامج"), "and «حاجة» neither: " + Needs.ask("حاجة"));
        ok(Needs.GENERIC.equals(Needs.ask("الجو حر النهاردة")), "a sentence that is not a name still gets the plain question: " + Needs.ask("الجو حر النهاردة"));
        ok("".equals(Needs.bareName("افتح يوتيوب")), "a name inside a verb is not a bare name");
        ok("سي أي بي".equals(Needs.bareName("سي أي بي")), "and the name on its own is");
        // A COMMAND VERB IS NOT A NAME (main, 26 December): «اطفي الوضع الصامت» was answered «تقصد برنامج اسمه «اطفي
        // الوضع الصامت»؟» - 120 of the 163 name questions the sweep found. The rule is the app's own verb tables.
        String[] commands = {"اطفي الوضع الصامت", "شغل الوضع الصامت", "قفل البيانات", "طفي البلوتوث",
                "شغل الواي فاي", "اقفل الصوت", "زود الصوت", "شغل الصوت"};
        for (int i = 0; i < commands.length; i++) {
            ok("".equals(Needs.bareName(commands[i])), "a command is not a program name: " + commands[i]);
            ok(!Needs.ask(commands[i]).contains("تقصد برنامج"), "and it is not asked about as a program: " + Needs.ask(commands[i]));
        }
        ok("سي أي بي".equals(Needs.bareName("سي أي بي")), "a name that is only a name still is");

        // A WORD THE APP ALREADY READS IS NOT A NAME (main, 26 December). The readers are asked, and every word in
        // the tables is tried, so a pronoun or a day added later is covered without a new line here.
        String[] pronouns = {"اكلمه", "اكلمها", "اكلمهم", "اقوله", "اقولها", "اقولهم", "تكلمه", "تكلمها", "تكلميني"};
        for (int i = 0; i < pronouns.length; i++) {
            ok("".equals(Needs.bareName(pronouns[i])), "a pronoun is not a program name: " + pronouns[i]);
            ok(!Needs.ask(pronouns[i]).contains("تقصد برنامج"), "and it is not asked about as one: " + Needs.ask(pronouns[i]));
        }
        String[] times = {"نص ساعة", "ساعتين", "ربع ساعة", "يوم الحد", "الخميس الجاي", "الأحد الجاي", "بكرة"};
        for (int i = 0; i < times.length; i++) {
            ok("".equals(Needs.bareName(times[i])), "a time is not a program name: " + times[i]);
        }
        String[] english = {"open", "search", "send", "call"};
        for (int i = 0; i < english.length; i++) {
            ok("".equals(Needs.bareName(english[i])), "an English command is not a program name: " + english[i]);
        }
        String[][] table = {ai.ingobia.voice.PronounTarget.ME_WORDS, ai.ingobia.voice.PronounTarget.HIM_WORDS,
                ai.ingobia.voice.PronounTarget.HER_WORDS, ai.ingobia.voice.PronounTarget.THEM_WORDS};
        int seen = 0;
        for (int i = 0; i < table.length; i++) {
            for (int k = 0; k < table[i].length; k++) {
                seen++;
                ok(ai.ingobia.voice.PronounTarget.isPronounWord(table[i][k]), "the table's own pronoun is read as one: " + table[i][k]);
            }
        }
        ok(seen > 15, "the pronoun rule ran over the app's own tables (" + seen + ")");
        ok(!ai.ingobia.voice.PronounTarget.isPronounWord("سي أي بي"), "and a name is not a pronoun");

        // AND A SENTENCE THE APP READS AS TALK IS NOT A NAME (main, 26 December: «جملة مش أمر» gets a reply or «مش
        // فاهم»، ومش سؤال برنامج). The reader is the app's own Talk, and the guard says so: every sentence here is
        // declarative first, and only then not a name.
        String[] talk = {"ماما قالتلي أكلمك", "نسيت اكلم محمود", "افتكرت أكلم المدير", "كنت بكلم ماما"};
        for (int i = 0; i < talk.length; i++) {
            ok(ai.ingobia.voice.Talk.declarative(talk[i]), "the talk reader knows it is a sentence: " + talk[i]);
            ok("".equals(Needs.bareName(talk[i])), "so it is not a program name: " + talk[i]);
            ok(!Needs.ask(talk[i]).contains("تقصد برنامج"), "and it is not asked about as a program: " + talk[i]);
        }

        System.out.println("BareNameTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
