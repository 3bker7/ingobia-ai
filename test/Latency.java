// not a suite test: a probe: it times the engine on this machine by hand
import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.Ethics;
import ai.ingobia.voice.IngobiaModel;
import ai.ingobia.voice.Retrieve;
import ai.ingobia.voice.Understanding;

import java.util.ArrayList;
import java.util.List;

/**
 * The per-stage numbers, measured rather than estimated: what the decision costs, and what gathering costs.
 * Runs in the JVM on the build machine, so it is the decision stage and the file-parsing stage only.
 */
public class Latency {

    static final String[] SIMPLE = {
            "افتح واتساب", "اتصل على محمود", "انشر حالة صلي على النبي", "ابعت رسالة لمحمود فيها ازيك",
            "افتح يوتيوب", "شغل قرآن", "قولي الساعة كام", "نبهني بعد ساعة", "افتح الكاميرا",
            "اقفل الواي فاي", "ابعت رسالة لفاروق فيها تمام", "افتح فيسبوك"
    };

    static long pct(List<Long> xs, double p) {
        List<Long> c = new ArrayList<Long>(xs);
        java.util.Collections.sort(c);
        if (c.isEmpty()) return -1;
        int i = (int) Math.round((p / 100.0) * (c.size() - 1));
        return c.get(Math.max(0, Math.min(c.size() - 1, i)));
    }

    public static void main(String[] a) throws Exception {
        int reps = 30;
        System.out.println("== the decision stage, JVM on the build machine ==");
        long t0 = System.nanoTime();
        final IngobiaModel model = IngobiaModel.load("assets/model.bin");
        System.out.println("model load: " + ((System.nanoTime() - t0) / 1000000L) + " ms, one time");

        List<Long> guess = new ArrayList<Long>();
        List<Long> ethics = new ArrayList<Long>();
        List<Long> whole = new ArrayList<Long>();
        Understanding.Trained trained = new Understanding.Trained() {
            public boolean ready() { return true; }
            public Understanding.Guess guess(String text) {
                IngobiaModel.Guess g = model.classify(text);
                return g == null ? null : new Understanding.Guess(g.intent, g.score);
            }
        };
        int n = 0;
        for (int r = 0; r < reps; r++) {
            for (int k = 0; k < SIMPLE.length; k++) {
                String said = SIMPLE[k];
                long s1 = System.nanoTime();
                trained.guess(said);
                guess.add(Long.valueOf((System.nanoTime() - s1) / 1000L));
                long s2 = System.nanoTime();
                Ethics.check(said);
                ethics.add(Long.valueOf((System.nanoTime() - s2) / 1000L));
                long s3 = System.nanoTime();
                // the whole decision as the app makes it: the guess, then the gate that turns it into an act,
                // a question or a refusal
                Understanding.Guess gg = trained.guess(said);
                long took = (System.nanoTime() - s3) / 1000000L;
                Understanding.decide(true, true, gg, took, false);
                whole.add(Long.valueOf((System.nanoTime() - s3) / 1000L));
                n++;
            }
        }
        System.out.println("sentences: " + n + " (" + SIMPLE.length + " distinct x " + reps + ")");
        System.out.println("model guess  p50 " + pct(guess, 50) + " us  p95 " + pct(guess, 95) + " us");
        System.out.println("ethics       p50 " + pct(ethics, 50) + " us  p95 " + pct(ethics, 95) + " us");
        System.out.println("whole check  p50 " + pct(whole, 50) + " us  p95 " + pct(whole, 95) + " us");

        System.out.println();
        System.out.println("== the gathering stage: files assembled before deciding ==");
        long g1 = System.nanoTime();
        Corrector c = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
        System.out.println("corrector load (216k words + 311k bigrams): " + ((System.nanoTime() - g1) / 1000000L)
                + " ms, one time, lazily; loaded=" + (c != null));

        System.out.println();
        System.out.println("== what widening adds, per intent ==");
        String[] intents = {"CALL", "OPEN", "STATUS", "SEND", "CLOCK", "REMINDER", "NONSENSE"};
        for (int i = 0; i < intents.length; i++) {
            System.out.println(intents[i] + ": ring0 " + Retrieve.line(intents[i], 0));
            System.out.println("    ring1 " + Retrieve.line(intents[i], 1));
            System.out.println("    ring2 " + Retrieve.line(intents[i], 2)
                    + "  rings=" + Retrieve.ringsFor(intents[i]));
        }

        // the only slice item that can be timed here: the corrector, which is ring 2 of SEND and nothing else
        String[] misspelt = {"افتح وتساب", "اتصل علا محمود", "انشر حاله صلي علا النبي", "ابعت رساله لمحمود"};
        List<Long> fix = new ArrayList<Long>();
        for (int r = 0; r < reps; r++) {
            for (int k = 0; k < misspelt.length; k++) {
                long s1 = System.nanoTime();
                c.correct(misspelt[k]);
                fix.add(Long.valueOf((System.nanoTime() - s1) / 1000L));
            }
        }
        System.out.println("corrector pass on a misspelt sentence: p50 " + pct(fix, 50) + " us  p95 "
                + pct(fix, 95) + " us  (ring 2 of SEND only)");
        System.out.println("NOTE: apps, contacts and the route map need the device (PackageManager, ContactsContract,"
                + " file IO under Android), so their slice cost is not measurable here; step 6 measures them on his phone.");
    }
}
