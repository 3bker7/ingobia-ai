import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Facts;

/** What he told the app to keep comes back when he asks, and what it does not have is said plainly. */
public final class FactsTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) {
        // --- the fact itself, with the verb taken off
        ok("the verb is taken off: " + Facts.body("افتكر إن الشقة رقم سبعة"),
                Facts.body("افتكر إن الشقة رقم سبعة").equals("الشقة رقم سبعة"));
        ok("the other verbs too", Facts.body("خليك فاكر إن المفتاح تحت السجادة").equals("المفتاح تحت السجادة"));
        ok("«احفظ» works", Facts.body("احفظ إن الباسورد في الدرج").equals("الباسورد في الدرج"));
        ok("the verb alone keeps nothing", Facts.body("افتكر").equals(""));
        ok("nothing at all keeps nothing", Facts.body("").equals(""));

        // --- asking about it
        ok("the topic is what comes after «عن»", Facts.topic("فاكر إيه عن الشقة").equals("الشقة"));
        ok("with no «عن» there is no topic", Facts.topic("فاكر إيه").equals(""));

        // --- keeping and asking back
        Facts f = new Facts();
        f.remember("الشقة رقم سبعة", 1000);
        f.remember("المفتاح تحت السجادة", 2000);
        ok("it comes back when he asks", f.recall("الشقة").equals("الشقة رقم سبعة"));
        ok("the other one too", f.recall("المفتاح").equals("المفتاح تحت السجادة"));
        ok("a question it has nothing on says nothing", f.recall("العربية").equals(""));
        ok("«شقة» is not inside «شقتين»", !f.recall("شقتين").equals("الشقة رقم سبعة"));

        // --- the newest answer wins for the same words
        f.remember("الشقة رقم سبعة", 3000);
        f.remember("الشقة رقم سبعة", 4000);
        ok("the same fact is kept once", f.recent(10).size() == 2);
        Facts g = new Facts();
        g.remember("الشفرة القديمة ١٢٣", 1000);
        g.remember("الشفرة الجديدة ٤٥٦", 2000);
        ok("two different facts stay", g.recent(10).size() == 2);

        // --- bounded, and survives a restart
        Facts big = new Facts();
        for (int i = 0; i < Facts.CAP + 5; i++) big.remember("حاجة " + i, i);
        ok("it stays bounded", big.recent(Facts.CAP + 10).size() == Facts.CAP);
        Facts back = Facts.decode(f.encode());
        ok("it survives being written and read back", back.recall("الشقة").equals("الشقة رقم سبعة")
                && back.recent(10).size() == 2);
        ok("an empty store is empty, not broken", Facts.decode("").empty() && Facts.decode(null).empty());

        // --- the sentences
        ok("keeping is said with the fact: " + Facts.kept("الشقة رقم سبعة"),
                Facts.kept("الشقة رقم سبعة").contains("حفظت") && Facts.kept("الشقة رقم سبعة").contains("سبعة"));
        ok("a question with no answer is said plainly: " + Facts.nothingAbout("العربية"),
                Facts.nothingAbout("العربية").contains("مفيش") && Facts.nothingAbout("العربية").contains("العربية"));
        ok("an answer carries the topic and the fact",
                Facts.about("الشقة", "الشقة رقم سبعة").contains("الشقة رقم سبعة"));

        // --- and the sentence reaches the app as the command it is, never as something else
        Command put = CommandParser.parse("افتكر إن الشقة رقم سبعة");
        ok("keeping a fact is its own command", put != null && put.type == Command.REMEMBER
                && put.text.equals("الشقة رقم سبعة"));
        Command ask = CommandParser.parse("فاكر إيه عن الشقة");
        ok("asking about a fact is its own command", ask != null && ask.type == Command.RECALL
                && ask.text.equals("الشقة"));
        Command plain = CommandParser.parse("ايه أحسن موبايل في السعر ده");
        ok("an ordinary question is not a memory question", plain == null || plain.type == Command.UNKNOWN);
        Command open = CommandParser.parse("افتح يوتيوب");
        ok("and the other commands are still themselves", open != null && open.type == Command.OPEN_APP);

        // --- «امسح كل اللي اتعلمه» says exactly what went, his memories included
        ok("the wipe names his memories: " + Facts.erased(3),
                Facts.erased(3).contains("3") && Facts.erased(3).contains("كنت قايلها"));
        ok("nothing was kept, and that is said too", Facts.erased(0).contains("مفيش ذكريات"));
        ok("a wipe that could not remove them says so instead of pretending: " + Facts.erased(-1),
                Facts.erased(-1).contains("مش قادر") && Facts.erased(-1).contains("جرب تاني"));

        System.out.println("FactsTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
