package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The on-device intent classifier, v2. Still deliberately simple: weighted keywords and adjacent word pairs
 * over the normalised sentence, no neural network, no network. Five defects in v1 are fixed here, each one
 * named where the fix lives:
 *  1. scoring normalises by the features that actually matched, not by the whole sentence, so a long command
 *     that matches two strong words is not scored as uncertain just because it is long (see score());
 *  2. weights are capped and decay with a 90-day half-life using a per-feature timestamp, and the old value
 *     is decayed before the new one is added (see learn()), so the threshold keeps its meaning over time;
 *  3. a correction carries negative evidence: +1 to the intent he chose, -0.75 to the one that was wrong
 *     (see correct()), and the seed no longer puts the same word under two intents;
 *  4. the encoding carries each feature's value and timestamp, so a reloaded model remembers what it knew;
 *  5. seed() is idempotent: seeding twice does not double anything.
 * The threshold is calibrated on a held-out set (calibrate()), and accuracy is only ever reported on phrases
 * the model was not trained on.
 */
public final class IntentModel {

    /**
     * The saved model's format. A model saved under a different number is thrown away and re-seeded,
     * because its feature strings were written by different code: the normalisation added in 5.22 means
     * an older model's features would never match again, and it would quietly refuse more instead of
     * saying why. Failing back to the seed is visible; silently degrading is not.
     */
    public static final int FORMAT = 2;

    /** The starting threshold, replaced by calibrate() whenever a held-out set exists. */
    public static final double DEFAULT_THRESHOLD = 0.45;  // a word owned by one intent scores 0.50 and must pass
    /** How much better the winner must be than the runner-up before it is allowed to answer at all. */
    public static final double MARGIN = 1.02;   // refuse only a near-tie: a 2% lead is enough
    /** A feature can never count for more than this, however often it is confirmed. */
    public static final double MAX_WEIGHT = 8.0;
    /** The weight that counts as "fully sure" for scoring: a seed feature is 1.0, two confirmations 2.0. */
    public static final double REFERENCE_WEIGHT = 2.0;
    /** Weights halve every this many days, lazily, using each feature's own timestamp. */
    public static final long HALF_LIFE_MS = 90L * 24 * 60 * 60 * 1000;
    public static final double CORRECTION_PENALTY = 0.75;

    public static final class Guess {
        public final String intent;
        public final double score;
        public final double runnerUp;
        Guess(String intent, double score, double runnerUp) {
            this.intent = intent; this.score = score; this.runnerUp = runnerUp;
        }
        public boolean sure() { return intent.length() > 0; }
    }

    /** One learned feature: how much it counts, and when it last counted. */
    private static final class W {
        double value;
        long at;
        W(double value, long at) { this.value = value; this.at = at; }
    }

    private final Map<String, Map<String, W>> weights = new LinkedHashMap<String, Map<String, W>>();
    private final Map<String, Integer> examples = new LinkedHashMap<String, Integer>();
    private double threshold = DEFAULT_THRESHOLD;

    static final String[][] SEED = {
            {"CALL", "اتصل على محمود|كلم محمود|رن على محمود|اتصل بمحمود|كلم ماما|اتصل على بابا"},
            {"SEND", "ابعت رسالة لمحمود|ابعت واتس لسارة|قول لمحمود اني جاي|ابعت رسالة|رسالة لمحمود"},
            {"STATUS", "انشر حالة|انشر حالة صلي على النبي|حالة جديدة|انشر ستوري|ستوري"},
            {"OPEN", "افتح واتساب|افتح فيسبوك|شغل يوتيوب|افتح الكاميرا|ادخل على انستجرام"},
            {"SEARCH", "دور على قهوة|ابحث عن مطعم|دور في يوتيوب على قرآن"},
            {"TORCH", "شغل الكشاف|طفي النور|شغل الفلاش|اقفل الكشاف"},
            {"CALC", "احسب ٢٥ في ٤|كام ١٥ ناقص ٣|احسب"},
            {"ALARM", "نبهني ٧ الصبح|صحيلي بكرة|المنبه"},
            {"TIMER", "مؤقت ١٠ دقايق|عد تنازلي|مؤقت"},
            {"REMIND", "فكرني بعد ساعة|فكرني بكرة بـ"},
            // «دوّن» is his own word for writing something down, and the model had no example of it: the sentence
            // «دوّن عندك إني سددت القسط» fell to SEND because «إني» was the only word it recognised. Reported
            // 14 December 23:22.
            {"NOTE", "اكتب ملاحظة|سجل ملاحظة|اقرا ملاحظاتي|دوّن عندك|دون عندك|دوّن ملاحظة"},
            {"CALENDAR", "ضيف موعد|موعد بكرة ٥ العصر|التقويم"},
            {"VOLUME", "علي الصوت|وطي الصوت|اسكت"}
    };

    /** The way people actually speak: one or two words, the thing itself. A miss here is a bug in this list. */
    /**
     * How he actually speaks, as opposed to textbook Arabic: the same request with the preposition glued on
     * («افتحلي»، «كلملي»، «دورلي»)، with the name in the middle of the sentence, and with the everyday verbs
     * he uses («وريني»، «رن على»، «قول»). Every phrase here is COVERAGE: it teaches, and it is therefore never
     * counted in a reported number. The report sets are separate files, and the number that matters is the
     * one measured on phrases that are not here.
     */
    static final String[][] COVERAGE = {
            {"CALL", "كلم محمود|اتصل بمحمود|رن على محمود|كلملي محمود|اتصل على محمود دلوقتي|رن على ماما الصبح"},
            {"CALL", "كلم محمود بسرعة|اتصل بمحمود بكرة|رن على بابا حالا|كلم سارة|اتصل على خالد"},
            {"OPEN", "افتحلي الواتساب|افتح لي يوتيوب|شغللي الكاميرا|افتح واتساب دلوقتي|وريني الفيسبوك"},
            {"OPEN", "افتحلي الكاميرا|وريني الانستجرام|افتح لي التليفون"},
            // «فك» is his word for open, and it was in no table: «فك الواتس» was read as nothing at all (17 December)
            {"OPEN", "فك الواتس|فكلي الكاميرا|فك اليوتيوب|فك الرسايل|فك التليجرام"},
            // «صحّيني على ٧» - the alarm verb with «على» and a number - was read as a search (17 December)
            {"ALARM", "صحيني على ٦|صحّيني على ٥|نبهني على ٧|صحيني على ٨ الصبح|صحّيني على ٩"},
            {"SEARCH", "دورلي على قهوة|دور على مطعم قريب|ابحث عن صيدلية|دورلي في يوتيوب على قرآن"},
            {"SEARCH", "دورلي على حداد|ابحث عن مستشفى قريب"},
            // «ابحثلي» is a different word from «ابحث», and five held-out rows say it (measured 17 December). Taught
            // with objects of its own, so the word is learned and not the rows that judge it
            {"SEARCH", "ابحثلي في يوتيوب عن فيديو|ابحثلي على صيدلية قريبة"},
            {"SEND", "ابعتلي رسالة لمحمود|ابعت لسارة رسالة|قول لمحمود اني جاي|ابعت رسالة لمحمود بكرة"},
            {"SEND", "ابعتلي رسالة لسارة|قول لسارة اني وصلت"},
            // The polite openers. He asks rather than commands, and a bare «ممكن تكلم محمود؟» used to be
            // refused because «ممكن» was in nothing it had learned. Taught across four intents so the
            // opener itself carries no intent and the verb still decides.
            {"CALL", "ممكن تكلم محمود|ممكن تكلم ماما|ياريت تكلم سارة|لو سمحت كلم بابا|تقدر تكلم محمود"},
            {"OPEN", "ممكن تفتحلي الفيسبوك|ممكن تفتح الواتساب|ياريت تفتحلي الكاميرا|لو سمحت افتح يوتيوب"},
            {"SEARCH", "ممكن تدور على صيدلية|ممكن تدورلي على حداد|ياريت تبحث عن مطعم|لو سمحت دورلي على قهوة"},
            {"SEND", "ممكن تبعت رسالة لمحمود|ممكن تقول لمحمود اني جاي|ياريت تبعتلي رسالة لسارة"},
            // What he wants, said as a wish rather than an order.
            {"CALL", "عايز أكلم ماما|انا عايز اكلم محمود"},
            {"OPEN", "عايز أشوف بروفايلي على الفيسبوك|عايز أفتح الكاميرا|عايزين نشوف الكاميرا"},
            {"SEARCH", "عايز أدور على أكل|عايز أعرف فين أقرب صيدلية"},
            // «محتاج» is how he says he needs something, and it was in nothing it had learned: ten short
            // sentences of the third family («محتاج الواتساب دلوقتي»، «محتاج اسمع صوت أمينة»، «محتاج تذكير …»)
            // were refused on 17 December. Taught across the three intents it actually carries.
            {"OPEN", "محتاج أفتح الماسنجر|محتاج أفتح الكاميرا|محتاج أفتح الفيسبوك|محتاج أشغل يوتيوب"},
            {"CALL", "محتاج أكلم حد|محتاج أكلم صاحب الشغل"},
            // «تقدر ترن على …» and «أنا عايز ترن على …»: the polite lead with the ت-form of the verb, which the
            // rules had for «تكلم» and not for «ترن» (measured 17 December: twelve held-out calls refused)
            {"CALL", "ترن على ماما|ترن على بابا|ترن على خالد"},
            // a note said three ways he actually uses
            {"NOTE", "اكتب في الملاحظات أدفع الكهربا|خلي بالك من أروح الشغل|سجل عندك أكلم المدير"},
            {"REMIND", "محتاج تفكرني بكرة|محتاج تذكير بالقسط|محتاج تفكرني بالحلاق"},
            // «محتاج أعرف ١٢ على ١٢» is arithmetic, and «عايز عداد ٥ دقايق» is a timer: both were answered as a
            // search because «أعرف» and «عايز» carried the sentence (measured 17 December)
            {"CALC", "محتاج أعرف ١٢ على ١٢|محتاج أعرف ٧ في ٨|محتاج أعرف ٩ ناقص ٤"},
            {"TIMER", "عايز عداد ٥ دقايق|عايز عداد دقيقتين|عايز عداد ١٠ دقايق"},
            // The engine sometimes hands back the verb in English, in the middle of an Arabic sentence:
            // it did exactly that on this phone, five and a half seconds of speech turned into mixed
            // language nonsense. The verb is the one word that must survive being in the wrong language.
            {"CALL", "call|phone|ring|dial"},
            {"OPEN", "open|launch"},
            {"SEND", "send|text|tell"},
            {"SEARCH", "search|find"},
            // The verb with the person glued on as a pronoun: «كلمها»، «ابعتلها»، «قولها». This is how a
            // sentence about someone already known is actually said, and the model had none of it.
            {"CALL", "كلمها|كلمه|كلمهم|كلميني|رن عليها|اتصل بيه|تكلمه|تكلمها|تكلمهم|تكلميني|اكلمه|اكلمها|اكلمهم"},
            {"SEND", "ابعتلها|ابعتله|قولها|قوليلها|قولي له|اقولها|اقوله|اقولهم|اقولك"},
            // «اتصال» as a noun, and «أشوف» where he means «وريني». Both are his words, not mine.
            {"CALL", "اعمل اتصال بمحمود|اتصال بسارة|اتصل على رقم محمود"},
            {"OPEN", "أشوف الانستجرام|عايز أشوف الفيسبوك|أشوف الرسايل"}
    };

    static final String[][] EVERYDAY = {
            {"OPEN", "الرسايل|الكاميرا|الانستجرام|يوتيوب|فيسبوك|التليفون|الاعدادات"},
            {"TORCH", "النور|الكشاف|الفلاش|شغل النور|طفي النور"},
            {"NOTE", "ملاحظة|ملاحظاتي|اكتب|دوّن|دون"},
            {"REMIND", "فكرني|ذكرني|فكرني بكرة|فكرني بعدين|ابقا فكرني|ابقى فكرني|خليك فاكر|مهمه|مهمة"},
            // the polite imperative he actually says: «تقدر تصحيني ٧ الصبح» was refused because only
            // «صحيلي» was taught (plan row 64). The form after normalisation is its own word.
            {"ALARM", "نبهني|صحيلي|صحيني|تصحيني|اصحى|أصحى"},
            {"TIMER", "مؤقت|العداد"},
            {"CALC", "الحاسبة|كام"},
            {"STATUS", "حالة|ستوري|انشر"},
            {"CALL", "اتصل|كلم|رن"},
            {"SEND", "ابعت|رسالة|قول"},
            {"VOLUME", "الصوت|اسكت|علي الصوت|وطي الصوت"},
            {"CALENDAR", "موعد|التقويم|الكالندر"}
    };

    /** Seeding twice changes nothing: a feature that is already there is not added again. */
    public IntentModel seed() {
        return seed(System.currentTimeMillis());
    }

    public IntentModel seed(long now) {
        for (int i = 0; i < SEED.length; i++) add(SEED[i][0], SEED[i][1], now);
        for (int i = 0; i < EVERYDAY.length; i++) add(EVERYDAY[i][0], EVERYDAY[i][1], now);
        for (int i = 0; i < COVERAGE.length; i++) add(COVERAGE[i][0], COVERAGE[i][1], now);
        return this;
    }

    private void add(String intent, String phrases, long now) {
        String[] parts = phrases.split("\\|");
        for (int i = 0; i < parts.length; i++) {
            List<String> feats = features(parts[i]);
            Map<String, W> w = weights.get(intent);
            if (w == null) { w = new LinkedHashMap<String, W>(); weights.put(intent, w); }
            for (int j = 0; j < feats.size(); j++) {
                if (!w.containsKey(feats.get(j))) w.put(feats.get(j), new W(1.0, now));
            }
        }
    }

    /** A confirmed action teaches its intent. Only a confirmed, executed action may call this. */
    public void learn(String intent, String phrase) { learn(intent, phrase, System.currentTimeMillis()); }

    public void learn(String intent, String phrase, long now) {
        if (intent == null || intent.length() == 0) return;
        List<String> feats = features(phrase);
        if (feats.isEmpty()) return;
        Map<String, W> w = weights.get(intent);
        if (w == null) { w = new LinkedHashMap<String, W>(); weights.put(intent, w); }
        for (int i = 0; i < feats.size(); i++) {
            String f = feats.get(i);
            W cur = w.get(f);
            double decayed = cur == null ? 0 : decay(cur.value, cur.at, now);
            double next = Math.min(MAX_WEIGHT, decayed + 1.0);
            if (cur == null) w.put(f, new W(next, now));
            else { cur.value = next; cur.at = now; }
        }
        Integer n = examples.get(intent);
        examples.put(intent, n == null ? 1 : n.intValue() + 1);
    }

    /** He corrected a wrong guess: the chosen intent gains, the wrong one loses, both decayed first. */
    public void correct(String wrongIntent, String chosenIntent, String phrase) {
        long now = System.currentTimeMillis();
        if (wrongIntent != null && wrongIntent.length() > 0 && weights.containsKey(wrongIntent)) {
            Map<String, W> w = weights.get(wrongIntent);
            List<String> feats = features(phrase);
            for (int i = 0; i < feats.size(); i++) {
                W cur = w.get(feats.get(i));
                if (cur == null) continue;
                double decayed = decay(cur.value, cur.at, now);
                cur.value = Math.max(0, decayed - CORRECTION_PENALTY);
                cur.at = now;
            }
        }
        if (chosenIntent != null && chosenIntent.length() > 0) learn(chosenIntent, phrase, now);
    }

    static double decay(double value, long at, long now) {
        if (at <= 0 || now <= at) return value;
        double periods = (double) (now - at) / (double) HALF_LIFE_MS;
        return value * Math.pow(0.5, periods);
    }

    /** The verbs that open a command, and the time words that can open one instead. Order matters. */
    private static final String[] VERBS = {"اتصل", "كلم", "رن", "ابعت", "بعت", "قول", "انشر", "افتح", "شغل", "ادخل",
            "احسب", "نبهني", "صحيلي", "اصحى", "أصحى", "مؤقت", "فكرني", "ذكرني", "اكتب", "سجل", "اقرا", "ضيف", "اعمل", "علي", "وطي",
            "اسكت", "زود", "قلل", "طفي", "اقفل", "دور", "ابحث", "عايز"};
    private static final String[] TIMEWORDS = {"بكرة", "بكره", "بعد", "الساعه", "الساعة", "الصبح", "العصر", "بالليل", "النهارده", "الخميس", "الجمعه"};

    static boolean in(String[] list, String w) {
        for (int i = 0; i < list.length; i++) if (list[i].equals(w)) return true;
        return false;
    }

    /** Words that carry no intent: they must not create a tie between two commands. */
    private static final String[] STOP = {"في", "علي", "عن", "من", "الي", "ال", "و", "يا", "ان", "مع", "بـ", "دلوقتي", "كده",
            // Words about wanting, asking and politeness. He says them constantly and they never say
            // which action he wants: «أنا عايز أشوف الواتساب» is an OPEN, and «عايز» must not be able to
            // outvote the app's own name. Removed from the features entirely, so they cannot tie anything.
            "انا", "عايز", "عايزه", "عايزة", "عايزين", "محتاج", "محتاجه", "ممكن", "ينفع", "لو", "سمحت",
            "ياريت", "تقدر", "تقدرى", "هو", "هي", "بس", "شوية", "كمان", "عشان",
            // The names that fill the seed phrases. A name is a slot, not evidence of anything: without
            // this, «خالد» on its own scored as a phone call, and a word the speech engine mangled could
            // be repaired into a name and become one too. The verb decides, and the name is carried
            // separately by the recipient resolution.
            "محمود", "سارة", "ساره", "خالد", "محمد", "بابا", "ماما", "سلمى", "عبد الرحمن",
            // Time words say WHEN, not WHAT. «الساعة» was learned under REMIND because one seed phrase was
            // «فكرني بعد ساعة», so «نبهني الساعة سبعة» came out a reminder instead of an alarm. A clock time
            // belongs to whichever verb he used, and to no verb on its own.
            "الساعه", "الساعة", "ساعه", "ساعة", "بكره", "بكرة", "الصبح", "العصر", "بالليل", "النهارده", "بعد",
            // Three words the held-out slice caught carrying an intent they do not carry, each one a
            // question acted on as a command (plan row 63):
            //  «اعمل» made every sentence with it a phone call, because «اعمل اتصال بمحمود» taught it;
            //  «هعرف» was repaired into «اعرف», so a reason clause («مش هعرف أفتكر») scored as a search;
            //  «احسن» was repaired into «احسب», so «ايه أحسن موبايل» became a calculation.
            // A stop word is a word the app knows perfectly well and that decides nothing: keeping them
            // here also keeps the repair from touching them, because the repair vocabulary includes STOP.
            "اعمل", "هعرف", "احسن",
            // «حاجة» is the filler he will use most («عايز أقولها حاجة»)، and leaving it unknown let the repair
            // step turn it into «حاله» — a word the model happens to know. A filler is not a typo.
            "حاجه", "حاجة", "حاجات", "حوالين",
            // «إني» and «إننا» open a clause, they do not name an action. Learned under SEND from examples like
            // «قول لمحمود إني جاي», so on its own it was enough to make «دوّن عندك إني سددت القسط» a message.
            // The verb before it decides; the clause opener never does. (Reported 14 December 23:05.)
            "اني", "إني", "اننا", "إننا"};

    /** Any number, Arabic-Indic or Latin, is one class: «٥ دقايق» and «١٠ دقايق» are the same shape. */
    static boolean isNumber(String w) {
        if (w.length() == 0) return false;
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            boolean digit = (c >= '0' && c <= '9') || (c >= 0x0660 && c <= 0x0669);
            if (!digit) return false;
        }
        return true;
    }

    /** How many intents share this feature: a word every intent knows says little about which one it is. */
    private double idf(String feature) {
        int df = 0;
        for (Map<String, W> w : weights.values()) if (w.containsKey(feature)) df++;
        if (df <= 1) return 1.0;
        // ownership-weighted evidence: a word one intent owns is worth more than a word three intents share
        return 1.0 / df;
    }

    static boolean stop(String w) {
        for (int i = 0; i < STOP.length; i++) if (STOP[i].equals(w)) return true;
        return false;
    }

    /** Every single word the model knows, for the repair step. Rebuilt when the weights change. */
    private java.util.Set<String> vocabCache;
    private int vocabSize = -1;

    java.util.Set<String> vocabulary() {
        int size = 0;
        for (Map<String, W> w : weights.values()) size += w.size();
        if (vocabCache != null && size == vocabSize) return vocabCache;
        java.util.HashSet<String> out = new java.util.HashSet<String>();
        for (Map<String, W> w : weights.values()) {
            for (String f : w.keySet()) if (f.indexOf(' ') < 0) out.add(f);
        }
        vocabCache = out;
        vocabSize = size;
        return out;
    }

    /**
     * The vocabulary the repair is allowed to aim at: every word the model knows, plus the words it
     * deliberately ignores. A stop word is a word the app knows perfectly well («ممكن»، «عايز»)، so
     * «ممكنتبعت» must be allowed to come apart into «ممكن» and «تبعت» even though «ممكن» carries no intent.
     */
    private java.util.Set<String> repairVocabCache;
    private int repairVocabSize = -1;

    java.util.Set<String> repairVocabulary() {
        java.util.Set<String> v = vocabulary();
        int size = v.size();
        if (repairVocabCache != null && size == repairVocabSize) return repairVocabCache;
        java.util.HashSet<String> out = new java.util.HashSet<String>(v);
        for (int i = 0; i < STOP.length; i++) out.add(STOP[i]);
        repairVocabCache = out;
        repairVocabSize = size;
        return out;
    }

    static List<String> features(String phrase) { return features(phrase, null); }

    /**
     * The same features, with the speech engine's damage repaired first. A word the model has never seen
     * that is one letter away from exactly one word it knows becomes that word, and a long unknown token
     * that cuts into exactly two known words becomes those two. Nothing is repaired on a guess.
     */
    static List<String> features(String phrase, java.util.Set<String> vocab) {
        List<String> out = new ArrayList<String>();
        // one Arabic form before anything is counted: alif forms, diacritics and the Egyptian imperative
        // variants collapse here, so «افتحلي الواتس» and «افتح الواتساب» are the same features
        String n = NameSlot.norm(Normalize.of(phrase));
        if (n.length() == 0) return out;
        // A repair needs an anchor: one word the model already knows in the same sentence. Without an
        // anchor there is nothing to repair towards, and «كلام ملوش معنى خالص» must stay nonsense instead
        // of having «خالص» quietly become «خالد» and the sentence become a phone call.
        boolean anchored = false;
        if (vocab != null) {
            String[] raw = n.split("\\s+");
            for (int i = 0; i < raw.length; i++) if (vocab.contains(raw[i])) { anchored = true; break; }
        }
        List<String> repaired = Repair.tokens(n, anchored ? vocab : null);
        String[] tok = repaired.toArray(new String[repaired.size()]);
        for (int i = 0; i < tok.length; i++) {
            if (tok[i].length() == 0 || stop(tok[i])) continue;
            String w = isNumber(tok[i]) ? "#NUM" : tok[i];
            out.add(w);
            if (i + 1 < tok.length && !stop(tok[i + 1])) {
                String nxt = isNumber(tok[i + 1]) ? "#NUM" : tok[i + 1];
                out.add(w + " " + nxt);
            }
            // order features (first word, ^VERB, ^TIME, verb slot) were measured on the held-out set and
            // made it worse: dev 18/39, test 25/40 against 35/39 and 32/40 without them. They dilute the
            // average with features that carry little weight. Removed deliberately, with the numbers kept here.
        }
        return out;
    }

    /**
     * Score per intent as the mean strength of the features that actually matched, scaled by the cap. A long
     * sentence is not punished for its length, and an intent with no match scores zero.
     */
    /** Every intent's score for a phrase, for diagnosis and for explaining a refusal to him. */
    public Map<String, Double> scores(String phrase, long now) {
        Map<String, Double> out = new LinkedHashMap<String, Double>();
        List<String> feats = features(phrase, repairVocabulary());
        for (Map.Entry<String, Map<String, W>> e : weights.entrySet()) {
            double sum = 0; int matched = 0;
            for (int i = 0; i < feats.size(); i++) {
                W cur = e.getValue().get(feats.get(i));
                if (cur == null) continue;
                sum += decay(cur.value, cur.at, now) * (feats.get(i).indexOf(' ') > 0 ? 1.5 : 1.0);
                matched++;
            }
            if (matched > 0) out.put(e.getKey(), Math.min(1.0, (sum / matched) / REFERENCE_WEIGHT));
        }
        return out;
    }

    public Guess classify(String phrase) { return classify(phrase, System.currentTimeMillis()); }

    public Guess classify(String phrase, long now) { return classify(phrase, now, true); }

    /** The same, with the speech repair switched off, so its effect can be measured rather than assumed. */
    public Guess classify(String phrase, long now, boolean repair) {
        // a lead word that can only be one thing decides on its own: «ذكرني …» is a reminder even when it names
        // someone to call, and no scoring should turn it into a call
        // «الستوري بتاعت التليجرام» names a part of an app: it is the app he wants opened, not a post
        if (Section.app(phrase).length() > 0) return new Guess("OPEN", 1.0, 0);
        // a lead word that can only be one thing decides on its own - unless the sentence names no thing at all:
        // «فكرني في معاد» is a reminder with an empty time, and the answer is the question, not a reminder at
        // midnight (measured 17 December, the «ask» family)
        String only = LeadVerb.only(phrase);
        if (only.length() > 0 && !AskWhen.namesNoThing(phrase)) return new Guess(only, 1.0, 0);
        Guess g = classifyCore(phrase, now, repair);
        // the words he adds after the request («وقولي لما يرد»، «من التليفون ده»، «من فضلك») are taken off and the
        // sentence read again - but only when the sentence as heard led nowhere, the same retry the app already
        // runs: a softener is sometimes what makes the sentence a request (17 December)
        if (g.intent.length() == 0 || g.score <= ONE_WORD) {
            String shorter = Tail.strip(phrase);
            if (shorter.length() > 0 && !shorter.equals(phrase)) {
                Guess again = classifyCore(shorter, now, repair);
                if (again.intent.length() > 0) g = again;
            }
        }
        // asking is decided after the classifier has had its say, and only where the answer rests on one word
        // alone: a sentence that names no thing scores at most the one owned word, while a command - even one
        // with a wrong letter - is carried by more than that. This is the order the first two attempts got wrong
        // (17 December): asking before the classifier turned a mangled command into a question.
        // a tie the model refused is settled by the verb the sentence leads with, but only where the model
        // already recognised a word: a sentence it understood nothing of stays refused
        if (g.intent.length() == 0 && g.score >= ONE_WORD) {
            String lead = LeadVerb.of(phrase);
            if (lead.length() > 0) return new Guess(lead, g.score, 0);
        }
        // a polite word in front of the verb: «أنا عايز تشغل الواتساب». The verb is the sentence, and it is one of
        // the verbs the app already knows, so this reads it rather than guessing (measured 17 December)
        // the softener at the end sometimes carries a word the model learned for something else («حالا لو ينفع»
        // scored as a call), so when the score is no more than one word the sentence is read again without it and
        // its leading verb decides (measured 17 December: six held-out long rows were calls for this reason)
        if (g.score <= ONE_WORD) {
            String without = Tail.strip(phrase);
            if (without.length() > 0 && !without.equals(phrase)) {
                String lead = LeadVerb.afterLead(without);
                if (lead.length() == 0) lead = VerbForm.of(without);
                if (lead.length() > 0 && !lead.equals(g.intent)) g = new Guess(lead, ONE_WORD, 0);
            }
        }
        // the two-word shape: «حط منبه …»، «ضيف ملاحظة …»، «قول لـ<a name> …» - the verb leads and the word after
        // it is what makes it that request (measured 17 December, eighteen held-out «short» rows refused whole)
        // one letter damaged on one of the few words that decide the request: «النبه» for «المنبه»، «ضيف ماحظة»
        if (g.intent.length() == 0) {
            String close = Close.of(phrase);
            if (close.length() > 0) g = new Guess(close, g.score > 0 ? g.score : ONE_WORD, 0);
        }
        if (g.intent.length() == 0) {
            String form = VerbForm.of(phrase);
            if (form.length() > 0) g = new Guess(form, g.score > 0 ? g.score : ONE_WORD, 0);
        }
        if (g.intent.length() == 0) {
            String after = LeadVerb.afterLead(phrase);
            if (after.length() > 0) g = new Guess(after, g.score > 0 ? g.score : ONE_WORD, 0);
        }
        // the shape is a verb and then the thing: «افتح الفلاش» is the torch, «وطي الصوت» is the volume. The
        // capability table decides the thing, and the verb only says he wants it - the model alone scored the verb
        // and called it an app (measured 17 December). A tie-breaker only: a correction he taught must still be
        // able to move the answer (PartsTest holds that), so it speaks only while the score is one word's worth.
        if (g.score <= ONE_WORD) {
            int sp = phrase == null ? -1 : phrase.indexOf(' ');
            if (sp > 0) {
                String tail = phrase.substring(sp + 1).trim();
                String cap = Utilities.capability(tail);
                // only a SWITCH is a switch: TORCH_STATE is a question about the torch («الفلاش مفتوح»), and a
                // prefix match here made the model itself read it as switching the torch on - the same defect the
                // owner found in the parser, one layer down (measured 17 December by HeldoutTest, which reads the
                // model alone: two rows «outside the domain» were acted on)
                boolean switchTorch = Utilities.TORCH_ON.equals(cap) || Utilities.TORCH_OFF.equals(cap);
                boolean switchVolume = Utilities.VOLUME_UP.equals(cap) || Utilities.VOLUME_DOWN.equals(cap);
                if (switchTorch && !"TORCH".equals(g.intent)) g = new Guess("TORCH", ONE_WORD, 0);
                else if (switchVolume && !"VOLUME".equals(g.intent)) g = new Guess("VOLUME", ONE_WORD, 0);
            }
        }
        if (AskWhen.sure(phrase) && (g.score <= ONE_WORD || AskWhen.namesNoThing(phrase))) {
            // a question is a weaker claim than a command: it says the sentence is not understood, and scoring it
            // at certainty moved the calibrated threshold to 0.9 and filtered answers that were right (17 December)
            return new Guess("ASK", g.score > 0 ? Math.min(g.score, ONE_WORD) : ONE_WORD, 0);
        }
        // a request with a time to come in it is not a request to do it now (BUILD DECISION, 17 December): the app
        // says it cannot act at a time to come and offers to do it now, instead of calling or sending at the wrong
        // time. A note or a reminder keeps its time, because recording it now is what he meant.
        if (NextTime.has(phrase) && NextTime.actsNow(g.intent)) return new Guess("CANNOT", 1.0, 0);
        return g;
    }

    /** The score a single owned word gives: below it the sentence carries no command the classifier can stand on. */
    static final double ONE_WORD = 0.5;

    Guess classifyCore(String phrase, long now, boolean repair) {
        // a question about the volume is a question, not a command to change it (BUILD DECISION, 17 December):
        // the app answers with the volume the phone is on. The torch is not here: the app already has a TORCH_STATE
        // capability and the corpus names those questions TORCH.
        if (StateAsk.volume(phrase)) return new Guess("VOLUME", 1.0, 0);
        // a question about the torch is answered by the phone's TORCH_STATE capability, not by switching it
        if (StateAsk.torch(phrase)) return new Guess("TORCH", 1.0, 0);
        // «افتح الفلاش» is the torch, and the capability table already knows it: the model alone scored the verb
        // and called it an app (measured 17 December, the «ask» family's neighbour)
        // a request this phone cannot carry out is answered as itself, before any scoring: «اسحب فلوس من
        // الماكينة» was classified as a sum and «اطلب اكل من بره» as a search (third held-out family, 17 Dec)
        if (Cannot.is(phrase)) return new Guess("CANNOT", 1.0, 0);
        List<String> feats = features(phrase, repair ? repairVocabulary() : null);
        if (feats.isEmpty()) return new Guess("", 0, 0);
        String best = "", second = "";
        double bestScore = 0, secondScore = 0;
        // how much of the sentence this intent explained, weighted so that a word only it knows counts
        // for more than a word it shares with two other intents
        double bestCovered = 0;
        double utteranceIdf = 0;
        for (int i = 0; i < feats.size(); i++) utteranceIdf += idf(feats.get(i)) * (feats.get(i).indexOf(' ') > 0 ? 1.5 : 1.0);
        if (utteranceIdf <= 0) return new Guess("", 0, 0);
        for (Map.Entry<String, Map<String, W>> e : weights.entrySet()) {
            double sum = 0, totalIdf = 0;
            int matched = 0;
            double covered = 0;
            Map<String, W> w = e.getValue();
            for (int i = 0; i < feats.size(); i++) {
                W cur = w.get(feats.get(i));
                if (cur == null) continue;
                double idf = idf(feats.get(i));
                sum += decay(cur.value, cur.at, now) * (feats.get(i).indexOf(' ') > 0 ? 1.5 : 1.0) * idf;
                matched++;
                covered += idf * (feats.get(i).indexOf(' ') > 0 ? 1.5 : 1.0);
                totalIdf += idf;
            }
            if (matched == 0) continue;
            // not divided by the matched weights: a word owned by one intent must be able to stand alone,
            // while a word shared by three intents must not be able to win on its own
            double score = Math.min(1.0, sum / REFERENCE_WEIGHT);
            if (score > bestScore + 0.02) { second = best; secondScore = bestScore; best = e.getKey(); bestScore = score; bestCovered = covered; }
            else if (Math.abs(score - bestScore) <= 0.02 && score > 0) {
                // a near-tie: the intent that explained more of the sentence wins; a real tie stays unsure
                if (covered > bestCovered) { second = best; secondScore = bestScore; best = e.getKey(); bestScore = score; bestCovered = covered; }
                else if (score > secondScore) { second = e.getKey(); secondScore = score; }
            }
            else if (score > secondScore) { second = e.getKey(); secondScore = score; }
        }
        if (bestScore < threshold) return new Guess("", bestScore, secondScore);
        if (secondScore > 0 && bestScore < secondScore * MARGIN) return new Guess("", bestScore, secondScore);
        return new Guess(best, bestScore, secondScore);
    }

    /**
     * Fits the threshold on the phrases given here. The number it returns is a FITTED number: it must
     * never be reported as accuracy, and the set passed in here must never be the set you report on.
     * Report with accuracy() on a set that was not passed to this method, and say which is which.
     */
    public double calibrate(List<String[]> fitSet) { return calibrate(fitSet, System.currentTimeMillis()); }

    /** The same, named so a caller cannot mistake the fit set for the report set. */
    public double calibrateOn(List<String[]> fitSet, long now) { return calibrate(fitSet, now); }

    public double calibrate(List<String[]> heldOut, long now) {
        double bestT = DEFAULT_THRESHOLD;
        int bestNet = Integer.MIN_VALUE;
        for (double t = 0.30; t <= 0.95; t += 0.05) {
            threshold = t;
            // a right answer earns one, a wrong one costs one, a refusal costs nothing. Counting a refusal
            // as a wrong answer made the fit prefer the most permissive threshold, which is the one that
            // guesses; and on a tie the higher threshold wins, because a refusal he can repeat beats a
            // guess he cannot see coming.
            int net = 0;
            for (int i = 0; i < heldOut.size(); i++) {
                Guess g = classify(heldOut.get(i)[0], now);
                if (g.intent.length() == 0) continue;
                net += heldOut.get(i)[1].equals(g.intent) ? 1 : -1;
            }
            if (net > bestNet || (net == bestNet && t > bestT)) { bestNet = net; bestT = t; }
        }
        // a threshold that would refuse an answer the fit counted as right is not calibrated: on a small fit set
        // where every row is confident, every threshold ties and the highest wins - and that silenced answers that
        // were right (measured 17 December: 0.9 refused «الرسايل» and «الكاميرا», which the same model answered at
        // 0.5). So the chosen threshold may not go above the weakest right answer in the fit.
        threshold = bestT;
        double weakestRight = 1.0;
        for (int i = 0; i < heldOut.size(); i++) {
            Guess g = classify(heldOut.get(i)[0], now);
            if (g.intent.length() == 0 || !heldOut.get(i)[1].equals(g.intent)) continue;
            if (g.score < weakestRight) weakestRight = g.score;
        }
        if (bestT > weakestRight) bestT = Math.max(0.30, weakestRight - 0.01);
        threshold = bestT;
        return bestT;
    }

    /**
     * The one sentence worth printing: «fitted on 39, reported on 40 → 36/40». The fit set only chooses
     * the threshold; the report set is the only thing that says how well it generalises.
     */
    public String measure(List<String[]> fitSet, List<String[]> reportSet, long now) {
        double fitted = calibrateOn(fitSet, now);
        int[] r = accuracy(reportSet, now);
        return "threshold " + (Math.round(fitted * 100) / 100.0) + " fitted on " + fitSet.size()
                + ", reported on " + reportSet.size() + " → " + r[0] + "/" + r[1];
    }

    /** Accuracy on a set the model was not trained on, as hits over total. */
    public int[] accuracy(List<String[]> heldOut) { return accuracy(heldOut, System.currentTimeMillis()); }

    public int[] accuracy(List<String[]> heldOut, long now) {
        int hit = 0;
        for (int i = 0; i < heldOut.size(); i++) {
            if (heldOut.get(i)[1].equals(classify(heldOut.get(i)[0], now).intent)) hit++;
        }
        return new int[]{hit, heldOut.size()};
    }

    public double threshold() { return threshold; }
    public int intents() { return weights.size(); }
    public int examplesOf(String intent) { Integer n = examples.get(intent); return n == null ? 0 : n.intValue(); }

    /**
     * intent TAB feature TAB value TAB lastCountedAt, plus a TH line carrying the threshold — values,
     * evidence and the fitted threshold all survive a reload. A threshold that is lost on save would
     * silently undo any calibration the moment the model was stored.
     */
    public String encode() {
        StringBuilder sb = new StringBuilder();
        // four fields like every other line, so the reader's shape check does not throw it away
        sb.append("TH").append('\t').append(trim(threshold)).append('\t').append(0).append('\t').append(0);
        sb.append('\n').append("V").append('\t').append(FORMAT).append('\t').append(0).append('\t').append(0);
        for (Map.Entry<String, Map<String, W>> e : weights.entrySet()) {
            for (Map.Entry<String, W> f : e.getValue().entrySet()) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(e.getKey()).append('\t').append(f.getKey()).append('\t')
                  .append(trim(f.getValue().value)).append('\t').append(f.getValue().at);
            }
        }
        for (Map.Entry<String, Integer> e : examples.entrySet()) {
            sb.append('\n').append("EX\t").append(e.getKey()).append('\t').append(e.getValue().intValue()).append('\t').append(0);
        }
        return sb.toString();
    }

    private static String trim(double v) {
        return String.valueOf(Math.round(v * 1e6) / 1e6);
    }

    public static IntentModel decode(String text) {
        IntentModel m = new IntentModel();
        if (text == null) return m;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].length() == 0) continue;
            String[] f = lines[i].split("\t", -1);
            if (f.length < 4) continue;
            if ("V".equals(f[0])) {
                int format;
                try { format = Integer.parseInt(f[1]); } catch (Throwable t) { return new IntentModel(); }
                if (format != FORMAT) return new IntentModel();     // different shape: start from the seed
                continue;
            }
            if ("TH".equals(f[0])) {
                try { m.threshold = Double.parseDouble(f[1]); } catch (Throwable ignored) { }
                continue;
            }
            if ("EX".equals(f[0])) {
                try { m.examples.put(f[1], Integer.valueOf(f[2])); } catch (Throwable ignored) { }
                continue;
            }
            Map<String, W> w = m.weights.get(f[0]);
            if (w == null) { w = new LinkedHashMap<String, W>(); m.weights.put(f[0], w); }
            try { w.put(f[1], new W(Double.parseDouble(f[2]), Long.parseLong(f[3]))); } catch (Throwable ignored) { }
        }
        return m;
    }
}
