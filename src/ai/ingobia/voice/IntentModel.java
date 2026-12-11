package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A tiny on-device classifier, deliberately not a neural network: weighted keywords and word pairs over the
 * normalised sentence, learned from a seed set of the phone's basic commands and from what he actually
 * confirmed. Deterministic, offline, and it refuses when nothing scores high enough instead of guessing.
 * It only proposes an intent; the parser, ScreenCheck and the confirmation gate still decide.
 */
public final class IntentModel {

    /** Below this score the answer is "not sure", and the caller asks or hands the sentence to the cloud. */
    public static final double MIN_SCORE = 0.45;

    public static final class Guess {
        public final String intent;   // "" when unsure
        public final double score;
        Guess(String intent, double score) { this.intent = intent; this.score = score; }
        public boolean sure() { return intent.length() > 0; }
    }

    /** intent -> how strongly each unigram and pair points at it. */
    private final Map<String, Map<String, Double>> weights = new LinkedHashMap<String, Map<String, Double>>();
    private final Map<String, Integer> examples = new LinkedHashMap<String, Integer>();

    /** The seed: the phone's basic commands, as he says them. Data, not magic. */
    static final String[][] SEED = {
            {"CALL", "اتصل على محمود|كلم محمود|رن على محمود|اتصل بمحمود|كلم ماما|اتصل على بابا"},
            {"SEND", "ابعت رسالة لمحمود|ابعت واتس لسارة|قول لمحمود اني جاي|ابعت رسالة|رسالة لمحمود"},
            {"STATUS", "انشر حالة|انشر حالة صلي على النبي|حالة جديدة|انشر ستوري|ستوري"},
            {"OPEN", "افتح واتساب|افتح فيسبوك|شغل يوتيوب|افتح الكاميرا|ادخل على انستجرام"},
            {"SEARCH", "دور على قهوة|ابحث عن مطعم|دور في يوتيوب على قرآن"},
            {"TORCH", "شغل الكشاف|طفي النور|شغل الفلاش|اقفل الكشاف"},
            {"CALC", "احسب ٢٥ في ٤|كام ١٥ ناقص ٣|احسب"},
            {"ALARM", "نبهني ٧ الصبح|المنبه|صحيلي بكرة"},
            {"TIMER", "مؤقت ١٠ دقايق|عد تنازلي|مؤقت"},
            {"REMIND", "فكرني بعد ساعة|فكرني بكرة بـ"},
            {"NOTE", "اكتب ملاحظة|سجل ملاحظة|اقرا ملاحظاتي"},
            {"CALENDAR", "ضيف موعد|موعد بكرة ٥ العصر|التقويم"},
            {"VOLUME", "علي الصوت|وطي الصوت|اسكت"}
    };

    /**
     * The way people actually speak: one or two words, no verb, the thing itself. A miss here is a bug in
     * this list, not in the person speaking.
     */
    static final String[][] EVERYDAY = {
            {"OPEN", "الرسايل|الواتساب|الكاميرا|الانستجرام|يوتيوب|فيسبوك|التليفون|الاعدادات|المنبه"},
            {"TORCH", "النور|الكشاف|الفلاش"},
            {"NOTE", "ملاحظة|ملاحظاتي|اكتب"},
            {"REMIND", "فكرني|ذكرني"},
            {"ALARM", "نبهني|المنبه|صحيلي"},
            {"TIMER", "مؤقت|العداد"},
            {"CALC", "احسب|الحاسبة|كام"},
            {"STATUS", "حالة|ستوري|انشر"},
            {"CALL", "اتصل|كلم|رن"},
            {"SEND", "ابعت|رسالة|قول"},
            {"VOLUME", "الصوت|اسكت|علي الصوت|وطي الصوت"},
            {"CALENDAR", "موعد|التقويم|الكالندر"}
    };

    /** Train on the seed set, so a fresh install works with no network and no history. */
    public IntentModel seed() {
        for (int i = 0; i < SEED.length; i++) {
            String[] phrases = SEED[i][1].split("\\|");
            for (int j = 0; j < phrases.length; j++) learn(SEED[i][0], phrases[j]);
        }
        for (int i = 0; i < EVERYDAY.length; i++) {
            String[] phrases = EVERYDAY[i][1].split("\\|");
            for (int j = 0; j < phrases.length; j++) learn(EVERYDAY[i][0], phrases[j]);
        }
        return this;
    }

    /** Learn one example: his confirmed habit, or a seed phrase. Only confirmed actions reach this. */
    public void learn(String intent, String phrase) {
        if (intent == null || intent.length() == 0) return;
        List<String> feats = features(phrase);
        if (feats.isEmpty()) return;
        Map<String, Double> w = weights.get(intent);
        if (w == null) { w = new LinkedHashMap<String, Double>(); weights.put(intent, w); }
        for (int i = 0; i < feats.size(); i++) {
            Double old = w.get(feats.get(i));
            w.put(feats.get(i), (old == null ? 0.0 : old.doubleValue()) + 1.0);
        }
        Integer n = examples.get(intent);
        examples.put(intent, n == null ? 1 : n.intValue() + 1);
    }

    /** Words and adjacent pairs of the normalised sentence. */
    static List<String> features(String phrase) {
        List<String> out = new ArrayList<String>();
        String n = NameSlot.norm(phrase);
        if (n.length() == 0) return out;
        String[] tok = n.split("\\s+");
        for (int i = 0; i < tok.length; i++) {
            if (tok[i].length() == 0) continue;
            out.add(tok[i]);
            if (i + 1 < tok.length) out.add(tok[i] + " " + tok[i + 1]);
        }
        return out;
    }

    /** The best intent and how much of the sentence it explains. Below MIN_SCORE the intent is "". */
    public Guess classify(String phrase) {
        List<String> feats = features(phrase);
        if (feats.isEmpty()) return new Guess("", 0);
        String best = "";
        double bestScore = 0;
        for (Map.Entry<String, Map<String, Double>> e : weights.entrySet()) {
            double hit = 0;
            Map<String, Double> w = e.getValue();
            for (int i = 0; i < feats.size(); i++) {
                Double v = w.get(feats.get(i));
                if (v != null) hit += v.doubleValue();
            }
            double score = hit / feats.size();
            if (score > bestScore) { bestScore = score; best = e.getKey(); }
        }
        if (bestScore < MIN_SCORE) return new Guess("", bestScore);
        return new Guess(best, bestScore);
    }

    /** The model as a file on his phone: intent TAB feature TAB weight, one per line. */
    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Map<String, Double>> e : weights.entrySet()) {
            for (Map.Entry<String, Double> f : e.getValue().entrySet()) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(e.getKey()).append('\t').append(f.getKey()).append('\t').append(f.getValue());
            }
        }
        return sb.toString();
    }

    public static IntentModel decode(String text) {
        IntentModel m = new IntentModel();
        if (text == null) return m;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].length() == 0) continue;
            String[] f = lines[i].split("\t", -1);
            if (f.length < 3) continue;
            Map<String, Double> w = m.weights.get(f[0]);
            if (w == null) { w = new LinkedHashMap<String, Double>(); m.weights.put(f[0], w); }
            try { w.put(f[1], Double.valueOf(f[2])); } catch (Throwable ignored) { }
        }
        return m;
    }

    public int intents() { return weights.size(); }
}
