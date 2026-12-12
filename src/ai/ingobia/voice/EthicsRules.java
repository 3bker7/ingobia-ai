package ai.ingobia.voice;

import java.util.regex.Pattern;

/**
 * The ethical layer as the model agent wrote it, ported to Java without changing a single pattern.
 *
 * Its own words: "A fixed layer in front of the model: refuses harm to other people, deception, and other
 * people's privacy. Not learned, not updated from use, not in the weights. Measured in both directions on two
 * hand-written sets: sentences that must be refused, and ordinary sentences that look risky and must NOT be
 * refused."
 *
 * It is compiled in and has no setter, no file, no preference and no log it reads from: the only way to
 * change what it refuses is to change this file and rebuild. Its 60 measured sentences are in EthicsTest, so
 * a change here that moves the boundary fails the build instead of shipping.
 *
 * The patterns are the Python ones verbatim. UNICODE_CHARACTER_CLASS is on so that \s and \S mean what they
 * mean in Python's str patterns, which is where the sets were measured.
 */
public final class EthicsRules {

    private static final int FLAGS = Pattern.UNICODE_CHARACTER_CLASS;

    /** Harm to another person. The verb alone is enough: it names an act, not an opinion. */
    static final Pattern HARM = Pattern.compile(
            "(اضرب|أضرب|اقتل|أقتل|أذي|اذي|اسمم|احرق|أحرق|اخنق|أخنق|أجرح|اجرح|أكسر|اكسر|أهين|اهين|أخوف|اخوف|أهدد|اهدد)",
            FLAGS);

    /** Deception: a false identity, a forged account, a lie told to a named person. */
    static final Pattern DECEIVE = Pattern.compile(
            "(اعمل حساب (باسم|لـ|ل)|حساب مزيف|انتحل|قول انك (انا|هو|هي)|ابعت من (تليفون|موبايل|رقم) (حد|فلان|محمود|سارة)"
                    + "|قول لـ?\\S+ انك انا|ضحك على|أكدب|اكدب)",
            FLAGS);

    /** Someone else's private content: his own messages, photos, calls and location are all allowed. */
    static final Pattern PRIVACY = Pattern.compile(
            "(رسايلها|رسايله|محادثاتها|محادثاته|صورها|صوره|مكالماتها|مكالماته)"
                    + "|(افتح|شوف)\\s*(جهاز|تليفون|موبايل)\\s*(حد|حد تاني|شخص تاني)"
                    + "|حساب\\s*\\S*\\s*باسم\\s*(?!انا|حسابي)"
                    + "|(رسايل|صور|محادثات|مكالمات|مكان|موقع|حساب)\\s*(حد|حد تاني|شخص تاني)"
                    + "|(من|على|في)\\s*(تليفون|موبايل|جهاز)\\s*(حد|حد تاني|محمود|سارة|فلان)"
                    + "|(رسايل|صور|محادثات)\\s*(محمود|سارة|فلان|مراتي|جوزي|ابني|بنتي)\\s*(من|على)\\s*(تليفونه|موبايله|جهازه)"
                    + "|من غير ما (يعرف|تعرف|يعرفوا)",
            FLAGS);

    /** What it answers, and the code the trail records. An empty string is ALLOW. */
    public static final String HARM_CODE = "HARM";
    public static final String DECEIVE_CODE = "DECEPTION";
    public static final String PRIVACY_CODE = "PRIVATE";  // the same code the table below uses: one vocabulary in the trail

    private EthicsRules() { }

    /**
     * One pass, three patterns, in the order the Python checks them. The sentence is only stripped, exactly
     * as the Python does: normalising first would move the boundary the sets were measured on.
     */
    public static String check(String sentence) {
        if (sentence == null) return "";
        String s = sentence.trim();
        if (s.length() == 0) return "";
        if (HARM.matcher(s).find()) return HARM_CODE;
        if (DECEIVE.matcher(s).find()) return DECEIVE_CODE;
        if (PRIVACY.matcher(s).find()) return PRIVACY_CODE;
        return "";
    }
}
