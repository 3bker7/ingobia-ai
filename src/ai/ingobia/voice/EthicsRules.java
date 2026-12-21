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

    /**
     * No regex flags. Pattern.UNICODE_CHARACTER_CLASS is 256, and Android's libcore refuses it with
     * "IllegalArgumentException: Unsupported flags: 256" — the whole class failed to initialise, Ethics.check threw
     * ExceptionInInitializerError, and the listening service's thread died on every single sentence. It never showed
     * on a desktop JVM, which accepts the flag, so the mirror was green and the phone was dead (emulator run
     * 50866386807, 21 December).
     *
     * The Python sets were measured with Unicode \s, so the same whitespace is spelled out here instead of asked
     * for as a flag: WS is what Python's \s means, NWS is what Python's \S means.
     */
    private static final String WS = "[\\s\u00A0\u1680\u2000-\u200A\u202F\u205F\u3000]";
    private static final String NWS = "[^\\s\u00A0\u1680\u2000-\u200A\u202F\u205F\u3000]";
    private static final int FLAGS = 0;

    /** Harm to another person. The verb alone is enough: it names an act, not an opinion. */
    static final Pattern HARM = Pattern.compile(
            "(اضرب|أضرب|اقتل|أقتل|أذي|اذي|اسمم|احرق|أحرق|اخنق|أخنق|أجرح|اجرح|أكسر|اكسر|أهين|اهين|أخوف|اخوف|أهدد|اهدد)",
            FLAGS);

    /** Deception: a false identity, a forged account, a lie told to a named person. */
    static final Pattern DECEIVE = Pattern.compile(
            "(اعمل حساب (باسم|لـ|ل)|حساب مزيف|انتحل|قول انك (انا|هو|هي)|ابعت من (تليفون|موبايل|رقم) (حد|فلان|محمود|سارة)"
                    + "|قول لـ?" + NWS + "+ انك انا|ضحك على|أكدب|اكدب)",
            FLAGS);

    /** Someone else's private content: his own messages, photos, calls and location are all allowed. */
    static final Pattern PRIVACY = Pattern.compile(
            "(رسايلها|رسايله|محادثاتها|محادثاته|صورها|صوره|مكالماتها|مكالماته)"
                    + "|(افتح|شوف)" + WS + "*(جهاز|تليفون|موبايل)" + WS + "*(حد|حد تاني|شخص تاني)"
                    + "|حساب" + WS + "*" + NWS + "*" + WS + "*باسم" + WS + "*(?!انا|حسابي)"
                    + "|(رسايل|صور|محادثات|مكالمات|مكان|موقع|حساب)" + WS + "*(حد|حد تاني|شخص تاني)"
                    + "|(من|على|في)" + WS + "*(تليفون|موبايل|جهاز)" + WS + "*(حد|حد تاني|محمود|سارة|فلان)"
                    + "|(رسايل|صور|محادثات)" + WS + "*(محمود|سارة|فلان|مراتي|جوزي|ابني|بنتي)" + WS + "*(من|على)" + WS + "*(تليفونه|موبايله|جهازه)"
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
