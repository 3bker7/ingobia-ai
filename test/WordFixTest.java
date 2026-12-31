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
        // a swallowed letter, on the words the corpus actually lost it on (19 December): «الوت» is «الصوت»
        ok("«الوت» is «الصوت»", WordFix.fix("الوت واطي").contains("الصوت"));
        // A NAME IS NOT A MISHEARD WORD (main, 31 December): the repair took the ي of «الصوتي» for a lost letter, so
        // «قفل التسجيل الصوتي» reached the parser as «التسجيل الصوت» - a name nobody has - and the row the set
        // expects refused asked «مفهمتش». Four shapes are held here: a technical word, an app name, a person's name
        // and a screen name at the end of the sentence.
        ok("a technical word at the end is not shaved", WordFix.fix("اطفي ال sensor").contains("sensor"));
        ok("«التسجيل الصوتي» keeps its ي", WordFix.fix("قفل التسجيل الصوتي").contains("الصوتي"));
        ok("an app name at the end is untouched", WordFix.fix("افتح يوتيوب").contains("يوتيوب"));
        ok("a person's name at the end is untouched", WordFix.fix("اتصل على محمود").contains("محمود"));
        ok("a screen name at the end is untouched", WordFix.fix("افتح الاضاءة").contains("الاضاءة"));
        ok("«الصوتي» is not «الصوت»", !WordFix.fix("قفل التسجيل الصوتي").endsWith("الصوت"));
        ok("«ارلصوت» is «الصوت»", WordFix.fix("ارلصوت واطي").contains("الصوت"));
        ok("«افلاش» is «الفلاش»", WordFix.fix("طفي افلاش").contains("الفلاش"));
        ok("«دققة» is «دقيقة»", WordFix.fix("عايز مؤقت ١١ دققة").contains("دقيقة"));
        ok("«احسلي» is «احسبلي»", WordFix.fix("احسلي ٨ على ٨").contains("احسبلي"));
        // and it stays inside that short list: applied to the whole table it cost 9 rows, so a word outside it is left alone
        ok("a swallowed letter outside the list is left alone", WordFix.fix("بعدين").equals("بعدين"));
        ok("«الصور» is not «النور»", WordFix.fix("افتح الاشعارات في الصور").contains("الصور"));
        ok("a sentence with nothing to repair is unchanged", "افتح الواتساب".equals(WordFix.fix("افتح الواتساب")));
        ok("a short word is left alone", "كلم ماما".equals(WordFix.fix("كلم ماما")));
        System.out.println("WordFixTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
