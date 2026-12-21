package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The ask rule: a request that names the action and not the thing it acts on.
 *
 * Ported from the model agent's ask_rule.py, which was measured on 13 December 2026: a router trained with ASK as
 * a class answered none of the held ASK rows with ASK and acted on all of them. Asking cannot be left to a class
 * with thirteen training rows, so the test here is structural: find the request verb, decide what that verb needs
 * beside it, and look for it. A placeholder word («حد», «حاجة», «التطبيق») satisfies nothing, which is the whole
 * point of it.
 *
 * The port is checked against the Python on the same sentences before any change is made to it, so a difference
 * later is a change and not a translation mistake.
 */
public final class AskRule {

    /** What a word offers as a slot. */
    static final String FUNCTION_SLOT = "function";
    static final String MESSAGE = "message";
    static final String PLACEHOLDER_SLOT = "placeholder";
    static final String DEVICE = "device";
    static final String NUMBER = "number";
    static final String TIME = "time";
    static final String APP = "app";
    static final String SECTION = "section";
    static final String CONTENT = "content";

    private static final Pattern DIAC = Pattern.compile("[\\u064B-\\u0652\\u0670\\u0640]");
    private static final Pattern NOT_WORD = Pattern.compile("[^\\w\\s\\u0600-\\u06FF]");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern NUM = Pattern.compile("^[0-9\\u0660-\\u0669\\u06f0-\\u06f9]+$");

    private static final Map<String, String> VERB_INTENT = new HashMap<String, String>();
    /** Each entry is a set of slot kinds that would satisfy that requirement; every entry must be satisfied. */
    private static final Map<String, String[][]> NEEDS = new HashMap<String, String[][]>();
    private static final Set<String> PLACEHOLDER = new HashSet<String>();
    private static final Set<String> MESSAGE_WORD = new HashSet<String>();
    private static final Set<String> TIME_WORD = new HashSet<String>();
    private static final Map<String, String> NOUN_INTENT = new HashMap<String, String>();
    private static final Set<String> FUNCTION = new HashSet<String>();
    private static final Set<String> PREPOSITIONS = new HashSet<String>(Arrays.asList(
            "عن", "علي", "على", "في", "مع", "لي", "ل", "من", "عشان", "علشان"));
    private static final Set<String> DEVICE_WORD = new HashSet<String>();
    private static final Set<String> APPS = new HashSet<String>();
    /** Bare tool names that are a complete request on their own, added with change 3. */
    private static final Set<String> TOOL_NOUNS = new HashSet<String>(Arrays.asList(
            "التليفون", "تليفون", "الموبايل", "موبايل", "الفلاش", "فلاش", "العداد", "عداد", "كام",
            "ملاحظه", "ملاحظاتي", "ملاحظات", "الحاسبه", "حاسبه",
            "رساله", "رسالة", "موعد", "الكالندر", "كالندر", "التقويم",
            // the app's own English command words: the app accepts them as commands, so the rule must not ask
            "open", "launch", "send", "text", "find", "ring", "dial"));
    private static final Set<String> SECS = new HashSet<String>();

    private static boolean loaded;

    /**
     * How many of the four changes are in. 0 is the port exactly as the Python was measured, 4 is all of them, and
     * the harness prints the numbers at every level so a change that buys one side and costs the other is visible
     * rather than averaged into a single figure.
     */
    public static int level = 4;

    static {
        String[][] verbs = {
            {"اتصل", "CALL"}, {"كلم", "CALL"}, {"رن", "CALL"}, {"ترن", "CALL"}, {"ترني", "CALL"}, {"كلمه", "CALL"}, {"كلمها", "CALL"},
            {"كلمني", "CALL"}, {"كلميني", "CALL"}, {"رنلي", "CALL"},
            {"ابعت", "SEND"}, {"بعت", "SEND"}, {"ابعتلي", "SEND"}, {"ابعتلها", "SEND"}, {"ابعتله", "SEND"},
            {"افتح", "OPEN"}, {"شغل", "OPEN"}, {"افتحلي", "OPEN"}, {"شغللي", "OPEN"}, {"وريني", "OPEN"},
            {"انشر", "STATUS"}, {"دور", "SEARCH"}, {"ابحث", "SEARCH"}, {"دورلي", "SEARCH"},
            {"ابحثلي", "SEARCH"},
            {"نبه", "ALARM"}, {"نبهني", "ALARM"}, {"صحيني", "ALARM"}, {"صحيلي", "ALARM"}, {"اصحى", "ALARM"}, {"أصحى", "ALARM"},
            {"فكر", "REMIND"}, {"فكرني", "REMIND"}, {"ذكرني", "REMIND"},
            {"اكتب", "NOTE"}, {"سجل", "NOTE"}, {"اكتبلي", "NOTE"}, {"سجلها", "NOTE"}, {"سجللي", "NOTE"},
            // «دوّن» is how he says "write it down", and it was not a verb the app knew: «دوّن عندك إني سددت القسط»
            // reached SEND and would have sent a message about his money. Reported 14 December 23:22.
            {"دوّن", "NOTE"}, {"دون", "NOTE"}, {"دوّنلي", "NOTE"}, {"دونلي", "NOTE"}, {"دوّنها", "NOTE"},
            {"احسب", "CALC"}, {"اضرب", "CALC"}, {"اقسم", "CALC"}, {"اطرح", "CALC"}, {"اجمع", "CALC"}, {"ضيف", "CALENDAR"}, {"ضيفلي", "CALENDAR"}, {"حط", "CALENDAR"},
            {"حطلي", "CALENDAR"}, {"زود", "VOLUME"}, {"نزل", "VOLUME"}, {"قفل", "VOLUME"}
        };
        for (String[] v : verbs) {
            VERB_INTENT.put(v[0], v[1]);
        }
        String[][] extra = {
            {"كام", "CALC"}, {"قول", "SEND"}, {"قولي", "SEND"}, {"قولهم", "SEND"},
            {"قوليلها", "SEND"}, {"شغلليها", "OPEN"}, {"اصحي", "ALARM"}, {"أصحى", "ALARM"},
            {"احسبلي", "CALC"}, {"طفي", "TORCH"}, {"اطفي", "TORCH"}, {"شوف", "OPEN"}, {"اشوف", "OPEN"},
            {"دخل", "OPEN"}, {"ادخل", "OPEN"}, {"عد", "TIMER"}
        };
        for (String[] v : extra) {
            if (!VERB_INTENT.containsKey(v[0])) {
                VERB_INTENT.put(v[0], v[1]);
            }
        }
        // the same verbs with a person in front: «اكلم», «تبعت», «يفتح», built rather than typed
        List<String[]> built = new ArrayList<String[]>();
        for (Map.Entry<String, String> e : VERB_INTENT.entrySet()) {
            for (String p : new String[] {"ا", "أ", "ت", "ي", "ن"}) {
                built.add(new String[] {p + e.getKey(), e.getValue()});
                if (e.getKey().startsWith("ا")) {
                    built.add(new String[] {p + e.getKey().substring(1), e.getValue()});
                }
            }
        }
        for (String[] b : built) {
            if (!VERB_INTENT.containsKey(b[0])) {
                VERB_INTENT.put(b[0], b[1]);
            }
        }
        // change 2, the other half: the pronoun-suffixed forms of the call and send verbs, built the same way the
        // present-tense forms are. «تكلمهم» and «اقوله» said who; a table without them reads the sentence as having
        // no verb at all and asks a question the sentence already answered.
        if (level >= 2) {
            List<String[]> suffixed = new ArrayList<String[]>();
            for (Map.Entry<String, String> e : VERB_INTENT.entrySet()) {
                String intent = e.getValue();
                if (!"CALL".equals(intent) && !"SEND".equals(intent)) {
                    continue;
                }
                for (String suffix : new String[] {"ه", "ها", "هم", "ني", "ك", "يني", "يها"}) {
                    suffixed.add(new String[] {e.getKey() + suffix, intent});
                }
            }
            for (String[] s : suffixed) {
                if (!VERB_INTENT.containsKey(s[0])) {
                    VERB_INTENT.put(s[0], s[1]);
                }
            }
        }
        // change 4: the English command words the app itself accepts. They are complete commands in the app's own
        // taught list, so they go in the complete-on-its-own set rather than the verb table: a verb would make the
        // rule ask for an object the app does not need from him.
        NEEDS.put("CALL", new String[][] {{"target"}});
        NEEDS.put("SEND", new String[][] {{"target"}});
        NEEDS.put("OPEN", new String[][] {{"target"}});
        NEEDS.put("SEARCH", new String[][] {{"query"}});
        NEEDS.put("ALARM", new String[][] {{TIME, NUMBER}});
        NEEDS.put("TIMER", new String[][] {{TIME, NUMBER}});
        NEEDS.put("REMIND", new String[][] {{TIME, NUMBER, "body"}});
        NEEDS.put("CALENDAR", new String[][] {{TIME, NUMBER, "body"}});
        NEEDS.put("NOTE", new String[][] {{"body"}});
        NEEDS.put("STATUS", new String[][] {{"body"}});
        NEEDS.put("CALC", new String[][] {{NUMBER}});
        NEEDS.put("TORCH", new String[0][]);
        NEEDS.put("VOLUME", new String[0][]);

        for (String s : new String[] {"حد", "حاجه", "حاجة", "تطبيق", "التطبيق", "تطبيقات", "التطبيقات",
                "برنامج", "البرنامج", "برامج", "البرامج", "واحد", "كده", "كدا", "حاجات", "الحاجات"}) {
            PLACEHOLDER.add(s);
        }
        for (String s : new String[] {"رساله", "رسالة", "رسايل", "مسج"}) {
            MESSAGE_WORD.add(s);
        }
        for (String s : new String[] {"بكره", "النهارده", "دلوقتي", "حالا", "بعدين", "الصبح", "بالليل",
                "الليل", "الظهر", "العصر", "المغرب", "بعد", "ساعه", "ساعتين", "دقيقه", "دقايق", "دقيقتين",
                "اسبوع", "شهر", "يومين", "ربع", "نص", "الجاي", "الجايه", "الاحد", "الاتنين", "التلات",
                "التلاتاء", "الاربع", "الاربعاء", "الخميس", "الجمعه", "السبت"}) {
            TIME_WORD.add(s);
        }
        String[][] nouns = {{"المنبه", "ALARM"}, {"منبه", "ALARM"}, {"المؤقت", "TIMER"}, {"مؤقت", "TIMER"},
            {"الكشاف", "TORCH"}, {"كشاف", "TORCH"}, {"النور", "TORCH"}, {"نور", "TORCH"},
            {"الصوت", "VOLUME"}, {"صوت", "VOLUME"}, {"الحاله", "STATUS"}, {"حاله", "STATUS"}};
        for (String[] n : nouns) {
            NOUN_INTENT.put(n[0], n[1]);
            DEVICE_WORD.add(first(fold(n[0])));
        }
        for (String s : ("انا انت هو هي احنا ليك ليه معاك علي على في من ل ب ك و ف بعد قبل دلوقتي تاني كده "
                + "كدا برضو كمان بس لا مش ما عايز عاوز محتاج ممكن ياريت لو عشان علشان خلاص تمام ماشي شويه شوية "
                + "جدا قوي the a an to of and for in on at my me you").split("\\s+")) {
            FUNCTION.add(s);
        }
    }

    private AskRule() {
    }

    /** The app table and the section table, as the rule reads them. Called once; safe to call again. */
    public static synchronized void load(File apps, File sections) throws Exception {
        if (loaded) {
            return;
        }
        if (apps != null && apps.isFile()) {
            BufferedReader in = new BufferedReader(new FileReader(apps));
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.startsWith("#")) {
                        continue;
                    }
                    String[] p = line.split("\t", -1);
                    if (p.length > 2) {
                        for (String v : new String[] {p[1], p[2]}) {
                            if (v != null && v.length() > 0) {
                                for (String w : fold(v)) {
                                    APPS.add(w);
                                }
                            }
                        }
                    }
                }
            } finally {
                in.close();
            }
        }
        if (sections != null && sections.isFile()) {
            BufferedReader in = new BufferedReader(new FileReader(sections));
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    String[] p = line.split("\t", -1);
                    if (p.length == 0 || "key".equals(p[0])) {
                        continue;
                    }
                    for (int c = 1; c < Math.min(3, p.length); c++) {
                        for (String w : p[c].split(",")) {
                            for (String x : fold(w)) {
                                SECS.add(x);
                            }
                        }
                    }
                }
            } finally {
                in.close();
            }
        }
        loaded = true;
    }

    /** Folded words, the same folding the Python does: diacritics out, the alef and ya forms together. */
    static List<String> fold(String s) {
        String t = DIAC.matcher(s == null ? "" : s).replaceAll("");
        t = t.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي')
             .replace('ة', 'ه').replace('ؤ', 'و').replace('ئ', 'ي');
        t = NOT_WORD.matcher(t.toLowerCase(java.util.Locale.ROOT)).replaceAll(" ");
        List<String> out = new ArrayList<String>();
        for (String w : SPACES.split(t)) {
            if (w.length() > 0) {
                out.add(w);
            }
        }
        return out;
    }

    private static String first(List<String> words) {
        return words.isEmpty() ? "" : words.get(0);
    }

    static String classify(String tok) {
        if (FUNCTION.contains(tok) || PREPOSITIONS.contains(tok) || VERB_INTENT.containsKey(tok)) {
            return FUNCTION_SLOT;
        }
        if (MESSAGE_WORD.contains(tok)) {
            return MESSAGE;
        }
        if (PLACEHOLDER.contains(tok)) {
            return PLACEHOLDER_SLOT;
        }
        if (DEVICE_WORD.contains(tok)) {
            return DEVICE;
        }
        if (NUM.matcher(tok).matches()) {
            return NUMBER;
        }
        if (TIME_WORD.contains(tok)) {
            return TIME;
        }
        for (String p : new String[] {"وال", "بال", "فال", "ال"}) {
            if (tok.startsWith(p) && APPS.contains(tok.substring(p.length()))) {
                return APP;
            }
        }
        if (APPS.contains(tok)) {
            return APP;
        }
        if (tok.length() >= 4 && !FUNCTION.contains(tok)) {
            for (String a : APPS) {
                if (a.length() >= 4 && (a.startsWith(tok) || tok.startsWith(a))) {
                    return APP;
                }
            }
        }
        for (String p : new String[] {"وال", "بال", "فال", "ال"}) {
            if (tok.startsWith(p) && SECS.contains(tok.substring(p.length()))) {
                return SECTION;
            }
        }
        if (SECS.contains(tok)) {
            return SECTION;
        }
        return CONTENT;
    }

    /** A pronoun object glued to the verb: -ه، -ها، -هم، -ني، -ك. */
    static boolean hasObjectSuffix(String verb) {
        if (verb == null || verb.length() < 2) {
            return false;
        }
        return verb.endsWith("ها") || verb.endsWith("هم") || verb.endsWith("ني") || verb.endsWith("ه")
                || verb.endsWith("ك") || verb.endsWith("يني") || verb.endsWith("يها");
    }

    /** True when the request names the action and not the thing it acts on. */
    public static boolean needsAsk(String sentence) {
        // «فكرني في معاد» names a time with a word that is not one: the model was sure it was a reminder and the
        // slot was never filled (measured 17 December, the «ask» family). The same vague-placeholder rule the
        // classifier uses settles it here, before the verb's own needs are looked at.
        if (AskWhen.namesNoThing(sentence)) return true;
        List<String> toks = fold(sentence);
        for (int i = 0; i < toks.size(); i++) {
            String t = toks.get(i);
            if (!VERB_INTENT.containsKey(t)) {
                continue;
            }
            String intent = VERB_INTENT.get(t);
            Set<String> have = new HashSet<String>();
            for (int j = i + 1; j < toks.size(); j++) {
                have.add(classify(toks.get(j)));
            }
            if (have.contains(APP) || have.contains(SECTION) || have.contains(CONTENT)) {
                have.add("target");
                have.add("query");
                have.add("body");
            }
            // change 1: a device noun completes its own verb. «شغل الكشاف» and «اسكت» name the thing.
            if (level >= 1 && have.contains(DEVICE)) {
                have.add("target");
            }
            // change 2: a pronoun object glued to a call or send verb already said who: «كلمه», «ابعتلها».
            if (level >= 2 && ("CALL".equals(intent) || "SEND".equals(intent)) && hasObjectSuffix(t)) {
                have.add("target");
            }
            String[][] need = NEEDS.get(intent);
            if (need == null) {
                return false;
            }
            for (String[] accepted : need) {
                boolean any = false;
                for (String a : accepted) {
                    if (have.contains(a)) {
                        any = true;
                        break;
                    }
                }
                if (!any) {
                    return true;
                }
            }
            return false;
        }
        // no request verb at all: a noun alone is a request when it names a target or a device noun
        Set<String> nounForms = new HashSet<String>();
        for (String k : NOUN_INTENT.keySet()) {
            nounForms.add(first(fold(k)));
        }
        for (String t : toks) {
            if (nounForms.contains(first(fold(t)))) {
                return false;
            }
        }
        Set<String> have = new HashSet<String>();
        for (String t : toks) {
            have.add(classify(t));
        }
        if (have.contains(APP) || have.contains(SECTION)) {
            return false;
        }
        // change 3: a named recipient counts even when it is the only thing there: «رسالة لمحمود».
        if (level >= 3 && have.contains(MESSAGE) && have.contains(CONTENT)) {
            return false;
        }
        // change 3, the other half: the bare tool names the app itself answers to. «التليفون» و«العداد» و«كام»
        // are complete requests; asking about them is a question where the app has a defined action.
        if (level >= 3) {
            for (String t2 : toks) {
                if (TOOL_NOUNS.contains(t2)) {
                    return false;
                }
            }
        }
        return true;
    }
}
