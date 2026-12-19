import ai.ingobia.voice.WordFix;

/**
 * The everyday words heard with a letter twice (19 December). Measured on the held-out slice: this rule is worth 9 rows
 * and must not cost any - the first, wider version cost 8 and is written down in the class.
 */
public final class WordFixTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    public static void main(String[] a) throws Exception {
        ok("«الفللاش» is «الفلاش»", WordFix.fix("طفي الفللاش").contains("الفلاش"));
        ok("«الصصوت» is «الصوت»", WordFix.fix("الصصوت واطي").contains("الصوت"));
        ok("«دققيقة» is «دقيقة»", WordFix.fix("عايز مؤقت ٤ دققيقة").contains("دقيقة"));
        ok("«الممغرب» is «المغرب»", WordFix.fix("حط منبه ٦ الممغرب").contains("المغرب"));
        ok("«احسبللي» is «احسبلي»", WordFix.fix("احسبللي ٨ على ٨").contains("احسبلي"));
        // a swap of two neighbours is the same kind of mishearing
        ok("a swapped pair is repaired", WordFix.fix("الوصت واطي").contains("الصوت"));
        // and the rule stays off what it must not touch: a plain substitution is not this rule
        ok("«اكلم» is not «اكتم»", WordFix.fix("محتاج اكلم هدير حالا").contains("اكلم"));
        ok("«الصور» is not «النور»", WordFix.fix("افتح الاشعارات في الصور").contains("الصور"));
        ok("a sentence with nothing to repair is unchanged", "افتح الواتساب".equals(WordFix.fix("افتح الواتساب")));
        ok("a short word is left alone", "كلم ماما".equals(WordFix.fix("كلم ماما")));
        System.out.println("WordFixTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
