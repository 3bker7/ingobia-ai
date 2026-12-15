package ai.ingobia.voice;

/**
 * How many pages, said the way a person says it.
 *
 * <p>His rule, 15 December: everything he reads is plain Egyptian Arabic. «فتحت 5 صفحة» is not Arabic - one page is
 * «صفحة واحدة», two are «صفحتين», three to ten take the plural, and eleven and up go back to the singular. The screen
 * he photographs should read like a sentence, not like a counter.
 *
 * <p>Pure, so the words are tested without a phone.
 */
public final class Pages {

    private Pages() { }

    /** «صفحة واحدة», «صفحتين», «٥ صفحات», «١١ صفحة». */
    public static String count(int n) {
        if (n <= 0) return "ولا صفحة";
        if (n == 1) return "صفحة واحدة";
        if (n == 2) return "صفحتين";
        if (n <= 10) return Records.arabic(n) + " صفحات";
        return Records.arabic(n) + " صفحة";
    }
}
