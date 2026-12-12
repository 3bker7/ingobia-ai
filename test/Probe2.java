// not a suite test: a probe: it prints what the model says, asserts nothing
import ai.ingobia.voice.AppNames;
import ai.ingobia.voice.TextEngine;

public class Probe2 {
    public static void main(String[] a) throws Exception {
        TextEngine e = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        AppNames names = AppNames.load("assets/apps.tsv", "assets/app-ambiguous.tsv");
        String[] probes = {
                "\u0627\u0641\u062a\u062d \u0648\u0627\u062a\u0635",
                "\u0627\u062a\u062d \u0648\u0627\u062a\u0633\u0627\u0628",
                "\u0627\u0641\u062a\u062d \u0648\u0627\u062a\u0635\u0627\u0628",
                "\u0648\u0627\u0633 \u0627\u0628",
                "\u0648\u0627\u062a\u0635 \u0627\u0628",
                "\u0648\u0627\u0635 \u0628"
        };
        for (int i = 0; i < probes.length; i++) {
            String fixed = e.correct(probes[i]);
            AppNames.Answer an = names.find(fixed);
            String second = fixed.contains(" ") ? fixed.substring(fixed.lastIndexOf(' ') + 1) : fixed;
            AppNames.Answer an2 = names.find(second);
            System.out.println(probes[i] + "  ->  " + fixed + "   [whole:" + (an.found() ? an.app.pkg : "-")
                    + " last:" + (an2.found() ? an2.app.pkg : "-") + "]");
        }
    }
}
