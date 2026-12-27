import ai.ingobia.voice.AiSettingsPlan;
import ai.ingobia.voice.EnginePick;
import ai.ingobia.voice.HomePlan;
import java.util.List;

/**
 * «إعدادات AI»: the six rows of the design, in the design's order, and each one tells the truth about what the
 * app can do. A row the app cannot honour is a status, not a switch he can press and nothing happens.
 */
public final class AiSettingsPlanTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static AiSettingsPlan.Row row(List<AiSettingsPlan.Row> rows, String id) {
        for (AiSettingsPlan.Row r : rows) if (r.id.equals(id)) return r;
        return null;
    }

    public static void main(String[] a) {
        AiSettingsPlan.State s = new AiSettingsPlan.State();
        s.name = "إنجوبيا";
        s.engine = EnginePick.VOSK;
        s.learn = true;
        s.speak = true;
        s.permissionsGranted = 5;
        s.permissionsAll = 12;
        List<AiSettingsPlan.Row> rows = AiSettingsPlan.rows(s);

        // main, 27 December: the two ways to be heard are two rows of their own, so the list is one longer and
        // «آخر مرة» left it for a card of its own above the settings.
        ok("seven rows: the two modes instead of one chip, and no last-turn row: " + rows.size(), rows.size() == 7);
        ok("the call name is first", AiSettingsPlan.R_NAME.equals(rows.get(0).id));
        ok("then the mode with the pack", AiSettingsPlan.R_MODE_PACK.equals(rows.get(1).id));
        ok("then the mode with no download", AiSettingsPlan.R_MODE_PHONE.equals(rows.get(2).id));
        ok("then learning from his words", AiSettingsPlan.R_LEARN.equals(rows.get(3).id));
        ok("then asking before acting", AiSettingsPlan.R_ASK.equals(rows.get(4).id));
        ok("then speaking aloud", AiSettingsPlan.R_SPEAK.equals(rows.get(5).id));
        ok("then what it may do alone", AiSettingsPlan.R_ALONE.equals(rows.get(6).id));

        ok("the first label is «اسم النداء»", "اسم النداء".equals(rows.get(0).label));
        ok("the second is the mode with the pack", "بحزمة — من غير نت".equals(rows.get(1).label));
        ok("the third is the mode with no download", "من غير تحميل — سماعة التليفون".equals(rows.get(2).label));
        ok("the fourth is «يتعلم من كلامي»", "يتعلم من كلامي".equals(rows.get(3).label));
        ok("the fifth is «يسألني قبل ما ينفذ»", "يسألني قبل ما ينفذ".equals(rows.get(4).label));
        ok("the sixth is «يتكلم بصوت»", "يتكلم بصوت".equals(rows.get(5).label));
        ok("the seventh is «المسموح له لوحده»", "المسموح له لوحده".equals(rows.get(6).label));

        // --- the switches the app really obeys
        ok("learning is a real switch", row(rows, AiSettingsPlan.R_LEARN).kind == AiSettingsPlan.TOGGLE);
        ok("speaking aloud is a real switch", row(rows, AiSettingsPlan.R_SPEAK).kind == AiSettingsPlan.TOGGLE);
        ok("the name is a chip he can change", row(rows, AiSettingsPlan.R_NAME).kind == AiSettingsPlan.CHIP);
        ok("both modes are chips he can press, side by side",
                row(rows, AiSettingsPlan.R_MODE_PACK).kind == AiSettingsPlan.CHIP
                        && row(rows, AiSettingsPlan.R_MODE_PHONE).kind == AiSettingsPlan.CHIP);
        ok("the mode that is running is marked, and the other says how to switch",
                row(rows, AiSettingsPlan.R_MODE_PACK).value.indexOf("شغال") >= 0
                        && row(rows, AiSettingsPlan.R_MODE_PHONE).value.indexOf("دوس") >= 0);

        // --- and the two the app cannot change yet say what happens instead of offering a dead switch
        ok("asking before acting shows the truth, it is not a switch",
                row(rows, AiSettingsPlan.R_ASK).kind == AiSettingsPlan.STATUS);
        ok("and it says one short word, the way the design has one chip: " + row(rows, AiSettingsPlan.R_ASK).value,
                row(rows, AiSettingsPlan.R_ASK).value.equals("دايمًا"));
        ok("and the three acts he ruled on are in the words it says when pressed",
                AiSettingsPlan.ASK_MEANING.indexOf("البعت") >= 0
                        && AiSettingsPlan.ASK_MEANING.indexOf("النشر") >= 0
                        && AiSettingsPlan.ASK_MEANING.indexOf("الاتصال") >= 0);
        ok("what it may do alone is a count, not a switch",
                row(rows, AiSettingsPlan.R_ALONE).kind == AiSettingsPlan.STATUS);
        ok("and the count carries its whole: " + row(rows, AiSettingsPlan.R_ALONE).value,
                row(rows, AiSettingsPlan.R_ALONE).value.equals("5 من 12 إذن"));

        // --- a switch shows which way it is, in his words
        ok("on says شغال", "شغال".equals(row(rows, AiSettingsPlan.R_LEARN).value));
        s.learn = false;
        s.speak = false;
        List<AiSettingsPlan.Row> off = AiSettingsPlan.rows(s);
        ok("off says مقفول", "مقفول".equals(row(off, AiSettingsPlan.R_LEARN).value));
        ok("and the same for the voice", "مقفول".equals(row(off, AiSettingsPlan.R_SPEAK).value));

        // --- the way it listens, in his words
        // main, 27 December: the row says the mode in his words, not the engine's name.
        ok("the local pack reads as the offline mode", ai.ingobia.voice.Ear.MODE_PACK.equals(AiSettingsPlan.engineWords(EnginePick.VOSK)));
        ok("google reads as the no-download mode", ai.ingobia.voice.Ear.MODE_PHONE.equals(AiSettingsPlan.engineWords(EnginePick.GOOGLE)));
        // the second engine is named in his language, not by its brand (main, 23 December: no English or jargon on
        // the screen). It was «ويسبر» - a transliteration he has no reason to know.
        ok("the second engine says it needs no internet too",
                AiSettingsPlan.engineWords(EnginePick.WHISPER).indexOf("من غير نت") >= 0);
        ok("an unknown engine is still shown as the pack, which is what really listens",
                ai.ingobia.voice.Ear.MODE_PACK.equals(AiSettingsPlan.engineWords("whatever")));

        // --- the chip cycles, and it never lands on an engine that is not one of the two
        ok("the pack goes to google", EnginePick.GOOGLE.equals(AiSettingsPlan.nextEngine(EnginePick.VOSK)));
        ok("google goes back to the pack", EnginePick.VOSK.equals(AiSettingsPlan.nextEngine(EnginePick.GOOGLE)));
        ok("and anything unknown lands on the pack", EnginePick.VOSK.equals(AiSettingsPlan.nextEngine("x")));

        // --- the name he types is cleaned, and «يا» is not part of it
        ok("«  يا إنجوبيا  » becomes «إنجوبيا»", "إنجوبيا".equals(AiSettingsPlan.cleanName("  يا إنجوبيا  ")));
        ok("a newline is not a name", "أحمد".equals(AiSettingsPlan.cleanName("أحمد\n")));
        ok("double spaces are one", "أحمد علي".equals(AiSettingsPlan.cleanName("أحمد   علي")));
        ok("an empty name stays empty, so nothing is saved", AiSettingsPlan.cleanName("   ").length() == 0);
        ok("a long name is cut to twenty letters", AiSettingsPlan.cleanName(
                "أحمدأحمدأحمدأحمدأحمدأحمدأحمدأحمد").length() == 20);

        // --- and the first screen says the name he chose
        ok("the first screen teaches the default name", "أو قول يا إنجوبيا".equals(HomePlan.callLine("إنجوبيا")));
        ok("and the chosen name instead", "أو قول يا مصطفى".equals(HomePlan.callLine(" مصطفى ")));
        ok("with no name it falls back to the design's line",
                "أو قول يا إنجوبيا".equals(HomePlan.callLine("")));

        System.out.println("AiSettingsPlanTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
