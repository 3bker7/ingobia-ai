package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The phone itself, as things he can say: the torch, the radios, the alarm. Separate from the app map,
 * because a torch is not an app and «شغل كشاف» must never open the camera. Pure, so the resolution order
 * is testable: a capability if the phrase names one, then an installed app, then unknown. Never a guess
 * between them.
 */
public final class Utilities {

    private Utilities() { }

    public static final String TORCH_ON = "TORCH_ON";
    public static final String TORCH_OFF = "TORCH_OFF";
    public static final String TORCH_STATE = "TORCH_STATE";
    public static final String CAMERA = "CAMERA";
    public static final String WIFI_ON = "WIFI_ON";
    public static final String WIFI_OFF = "WIFI_OFF";
    public static final String BLUETOOTH_ON = "BT_ON";
    public static final String BLUETOOTH_OFF = "BT_OFF";
    public static final String AIRPLANE_ON = "AIRPLANE_ON";
    public static final String AIRPLANE_OFF = "AIRPLANE_OFF";
    public static final String DATA_ON = "DATA_ON";
    public static final String DATA_OFF = "DATA_OFF";
    public static final String ALARM = "ALARM";
    public static final String TIMER = "TIMER";
    public static final String VOLUME_UP = "VOL_UP";
    public static final String VOLUME_DOWN = "VOL_DOWN";
    public static final String MUTE = "MUTE";                 // «اسكت»: the silent mode on
    public static final String MUTE_OFF = "MUTE_OFF";         // and off again
    public static final String MUTE_STATE = "MUTE_STATE";     // a question about it
    public static final String CALCULATOR = "CALCULATOR";
    public static final String CALENDAR = "CALENDAR";
    public static final String SETTINGS = "SETTINGS";

    /** One phrase and what it means, in the words he actually uses. */
    private static final String[][] TABLE = {
            {TORCH_ON, "شغل الكشاف|شغل النور|شغل الفلاش|شغل الفلاشة|الفلاش|الفلاشة|الكشاف|النور|شغل الكشاف بتاع الكاميرا|ولع الكشاف|ولع النور|ولع الفلاش|ولع الفلاشة|torch on|flashlight on|flashlight"},
            {TORCH_OFF, "اقفل الكشاف|طفي الكشاف|اقفل النور|طفي النور|طفي الفلاش|اقفل الفلاش|اقفل الفلاشة|طفي الفلاشة|اطفي الكشاف|اطفي النور|اطفي الفلاش|اطفي الفلاشة|اطفي الكشاف بتاع الكاميرا|torch off|flashlight off"},
            // BUILD DECISION, 17 December: a question about the torch is answered from the phone's own state, so
            // the question forms are named here by the whole phrase - «الفلاش مفتوح» is not «شغل الفلاش»
            {TORCH_STATE, "الكشاف شغال ولا مقفول|حالة الكشاف|torch state|الفلاش مفتوح|الفلاشة مفتوحة|الكشاف مفتوح"
                    + "|الفلاش مقفول|الفلاشة مقفولة|الكشاف مقفول|الكشاف شغال|الفلاش شغال|الفلاشة شغالة"
                    + "|الفلاش شغال ولا لأ|الكشاف شغال ولا لأ|الفلاش طافي|الكشاف طافي"
                    // «النور» is his word for the torch, and it was in the switch list but not in the question
                    // list: «النور شغال؟» asked nothing while «الفلاش شغال؟» answered (measured 19 December)
                    + "|النور شغال|النور مقفول|النور مفتوح|النور طافي|النور منور|النور شغال ولا لأ|حالة النور"},
            {CAMERA, "الكاميرا|افتح الكاميرا|صور|camera"},
            {WIFI_ON, "شغل الواي فاي|شغل الوايفاي|الواي فاي|wifi on|wi-fi"},
            {WIFI_OFF, "اقفل الواي فاي|اقفل الوايفاي|طفي الواي فاي|اطفي الواي فاي|أطفي الواي فاي|قفل الواي فاي|wifi off"},
            {BLUETOOTH_ON, "شغل البلوتوث|البلوتوث|bluetooth on"},
            {BLUETOOTH_OFF, "اقفل البلوتوث|طفي البلوتوث|اطفي البلوتوث|أطفي البلوتوث|قفل البلوتوث|bluetooth off"},
            {AIRPLANE_ON, "شغل وضع الطيران|شغل الطيران|ولع الطيران|وضع الطيران|airplane mode"},
            {AIRPLANE_OFF, "اقفل وضع الطيران|اطفي وضع الطيران|اقفل الطيران|اطفي الطيران|أطفي الطيران|طفي الطيران"
                    + "|قفل الطيران|airplane off"},
            {DATA_ON, "شغل البيانات|شغل النت|شغل الداتا|ولع الداتا|mobile data on"},
            {DATA_OFF, "اقفل البيانات|اقفل النت|اقفل الداتا|اطفي الداتا|أطفي الداتا|طفي الداتا|قفل الداتا"
                    + "|اقفل الشبكة|اقفل الشبكه|mobile data off"},
            {ALARM, "المنبه|افتح المنبه|alarm"},
            {TIMER, "مؤقت|المؤقت|عدّاد|عداد|timer"},
            {VOLUME_UP, "علي الصوت|زود الصوت|volume up"},
            {VOLUME_DOWN, "وطي الصوت|قلل الصوت|volume down"},
            // «اسكت» is the silent mode, not a volume step (Muse's state table, 17 December: the verb that ran was
            // not the verb he asked for), and the silent mode has its own on, off and question
            {MUTE, "اسكت|اسكت خالص|اكتم الصوت|اطفي الصوت|اطفي صوت الموبايل|اقفل الصوت|شغل الصامت|حط الصامت|خلي الموبايل صامت|الوضع الصامت|mute"},
            {MUTE_OFF, "اقفل الصامت|شيل الصامت|رجع الصوت|اقفل الصوت خالص"},
            {MUTE_STATE, "الوضع الصامت شغال ولا لأ|الوضع الصامت شغال|الموبايل صامت ولا لأ|الموبايل صامت؟"
                    + "|الصامت شغال ولا لأ|الصامت شغال|حالة الصامت|mute state"},
            {CALCULATOR, "الحاسبة|الآلة الحاسبة|calculator"},
            {CALENDAR, "التقويم|الكالندر|calendar"},
            {SETTINGS, "الإعدادات|الاعدادات|settings"}
    };

    /**
     * Every capability id the table names, in the table's own order.
     *
     * <p>Owner order, 17 December: a test walks this list and fails when an id has nobody to run it, because
     * «شغل الكشاف» shipped for days ending at «مش لاقي تطبيق اسمه TORCH_ON» and no test noticed.
     */
    /**
     * Whether the app itself uses this word in one of its own phrases.
     *
     * <p>main, 25 December, on the split: «لو الكلمة كاملة (زي «وضع») موجودة عندك كاسم في التطبيق — «وضع الطيران»، «وضع
     * عدم الازعاج» — يبقى مش وصلة خالص». «وضع» begins with «و» and «ضع» looks like a verb, so the character scan read
     * the «و» of «وضع» as the joining «و» and «اطفي وضع عدم الازعاج» was refused as two requests. Asking the word
     * instead of the letter settles it: the app's own table holds «وضع الطيران», so «وضع» is a word.
     */
    public static boolean names(String word) {
        if (word == null) return false;
        String w = NameSlot.norm(Normalize.of(word)).trim();
        if (w.length() == 0) return false;
        for (int i = 0; i < TABLE.length; i++) {
            String[] phrases = TABLE[i][1].split("\\|");
            for (int j = 0; j < phrases.length; j++) {
                String[] tok = NameSlot.norm(Normalize.of(phrases[j])).trim().split("\\s+");
                for (int k = 0; k < tok.length; k++) if (tok[k].equals(w)) return true;
            }
        }
        return false;
    }

    public static String[] ids() {
        String[] out = new String[TABLE.length];
        for (int i = 0; i < TABLE.length; i++) out[i] = TABLE[i][0];
        return out;
    }

    /**
     * The Arabic word for the phone's own program behind an id: «المنبه» for the alarm, «الحاسبة» for the
     * calculator. Empty for an id that is not a program, so the caller never opens a program called VOL_UP.
     */
    public static String word(String id) {
        if (id == null || id.length() == 0) return "";
        for (int i = 0; i < TABLE.length; i++) {
            if (!TABLE[i][0].equals(id)) continue;
            String[] phrases = TABLE[i][1].split("\\|");
            return phrases.length == 0 ? "" : phrases[0].trim();
        }
        return "";
    }

    /** Whether this string is one of the capability ids above, which is what a capability command carries. */
    public static boolean isCapabilityId(String v) {
        if (v == null || v.length() == 0) return false;
        for (int i = 0; i < TABLE.length; i++) {
            if (TABLE[i][0].equals(v)) return true;
        }
        return false;
    }

    /**
     * The capability the words start with, or empty.
     *
     * «شغل الكشاف لما أخرج» is the torch plus a condition the app cannot keep. Exact matching said no and the
     * sentence became an app called «الكشاف لما أخرج», which is a press that opens nothing.
     */
    /** The verbs that turn a thing on. */
    public static final String[] ON_VERB = {"شغل", "ولع", "فعل", "فعّل", "حط", "خلي", "رجع", "افتح", "خليه"};

    /** The verbs that take a thing away. */
    public static final String[] OFF_VERB = {"طفي", "اطفي", "أطفي", "اقفل", "قفل", "اسكت", "اكتم"};

    /** The verbs that silence the phone: «اطفي الصوت» takes the sound, «اطفي الوضع الصامت» turns the silence on. */
    public static final String[] SILENCE_VERB = {"طفي", "اطفي", "أطفي", "اسكت", "اكتم"};

    /** The verbs that close the mode itself: «اقفل الصامت» is the mode off, not the sound. */
    public static final String[] CLOSE_VERB = {"اقفل", "قفل"};

    /** The verbs that take the thing away rather than its sound: «شيل الصامت» is the mode off. */
    public static final String[] REMOVE_VERB = {"شيل", "بطل", "الغي", "فك"};

    /**
     * The things he names that have two sides, and which side a verb in front of them takes.
     *
     * <p>Main, 26 December: «اطفي الوضع الصامت» and «شغل الصامت» are both the silent mode on - «ده اللي بيتقال
     * بالليل» - and the app answered the first with «تقصد برنامج اسمه «اطفي الوضع الصامت»؟». The table names the
     * whole phrases; this reads the verb in front of the name, so the shape works for any verb and any of these
     * objects instead of one more line in the table per phrase (measured 26 December: 120 of the 163 name questions
     * the sweep found were «اطفي <حاجة في التليفون>»).
     *
     * <p>The two objects take the verb the opposite way round, and that is Arabic, not a special case: «اطفي الصوت»
     * takes the sound away, and «اطفي الوضع الصامت» turns the silence on - the verb is about the sound in the first
     * and about the mode in the second. So each row says which id each side of the verb takes.
     */
    public static final String[][] SIDES = {
            // what he names     turns it on  silences    closes the mode  takes it away
            {"الصوت", MUTE_OFF, MUTE, MUTE, MUTE},
            {"صوت الموبايل", MUTE_OFF, MUTE, MUTE, MUTE},
            {"الصامت", MUTE, MUTE, MUTE_OFF, MUTE_OFF},
            {"الوضع الصامت", MUTE, MUTE, MUTE_OFF, MUTE_OFF}
    };

    /**
     * The things in the phone that have an on and an off, and the id each side takes.
     *
     * <p>Main, 26 December: a verb plus a thing in the phone must not reach the program question, and the answer
     * must be the command. The table names whole phrases and every phrase carries its own verb, so «اقفل البيانات»
     * worked and «قفل البيانات» - one letter, the same command - did not, and went on to ask «تقصد برنامج اسمه
     * «قفل البيانات»؟». The verb is read once, in one place, and the thing's own two sides pick the id.
     */
    public static final String[][] THINGS = {
            // what he names             turns it on      turns it off
            {"البيانات", DATA_ON, DATA_OFF},
            {"النت", DATA_ON, DATA_OFF},
            {"الداتا", DATA_ON, DATA_OFF},
            {"الشبكة", DATA_ON, DATA_OFF},
            {"الشبكه", DATA_ON, DATA_OFF},
            {"الواي فاي", WIFI_ON, WIFI_OFF},
            {"الوايفاي", WIFI_ON, WIFI_OFF},
            {"البلوتوث", BLUETOOTH_ON, BLUETOOTH_OFF},
            {"وضع الطيران", AIRPLANE_ON, AIRPLANE_OFF},
            {"الطيران", AIRPLANE_ON, AIRPLANE_OFF},
            {"الكشاف", TORCH_ON, TORCH_OFF},
            {"النور", TORCH_ON, TORCH_OFF},
            {"الفلاش", TORCH_ON, TORCH_OFF},
            {"الفلاشة", TORCH_ON, TORCH_OFF}
    };

    /**
     * A verb in front of one of the phone's own things: the command, with the side the verb asks for.
     *
     * <p>Empty when the sentence is not that shape. The exact table is read first, so a phrase the app already
     * answers keeps its answer, and nothing here overrides it.
     */
    public static String thingWithVerb(String said) {
        if (said == null) return "";
        String n = NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", "").trim();
        if (n.length() == 0) return "";
        String[] w = n.split("\\s+");
        if (w.length < 2) return "";
        boolean on = false, off = false;
        for (int i = 0; i < ON_VERB.length; i++) if (NameSlot.norm(Normalize.of(ON_VERB[i])).equals(w[0])) on = true;
        for (int i = 0; i < SILENCE_VERB.length; i++) if (NameSlot.norm(Normalize.of(SILENCE_VERB[i])).equals(w[0])) off = true;
        for (int i = 0; i < CLOSE_VERB.length; i++) if (NameSlot.norm(Normalize.of(CLOSE_VERB[i])).equals(w[0])) off = true;
        for (int i = 0; i < REMOVE_VERB.length; i++) if (NameSlot.norm(Normalize.of(REMOVE_VERB[i])).equals(w[0])) off = true;
        if (!on && !off) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 1; i < w.length; i++) {
            if (i > 1) b.append(' ');
            b.append(w[i]);
        }
        String rest = b.toString().trim();
        for (int i = 0; i < THINGS.length; i++) {
            if (rest.equals(NameSlot.norm(Normalize.of(THINGS[i][0])).trim())) return on ? THINGS[i][1] : THINGS[i][2];
        }
        return "";
    }

    /**
     * A verb in front of one of the two-sided names: the silent mode on or off, in his words.
     *
     * <p>Empty when the sentence is not that shape, so the exact table stays the first word and nothing here
     * overrides a phrase the app already answers («اقفل الصامت» is the mode off and says so in the table).
     */
    public static String stateWithVerb(String said) {
        if (said == null) return "";
        String n = NameSlot.norm(Normalize.of(said)).replaceAll("[\\p{Punct}؟،]", "").trim();
        if (n.length() == 0) return "";
        String[] w = n.split("\\s+");
        if (w.length < 2) return "";
        int cls = -1;
        for (int i = 0; i < ON_VERB.length && cls < 0; i++) if (NameSlot.norm(Normalize.of(ON_VERB[i])).equals(w[0])) cls = 1;
        for (int i = 0; i < SILENCE_VERB.length && cls < 0; i++) if (NameSlot.norm(Normalize.of(SILENCE_VERB[i])).equals(w[0])) cls = 2;
        for (int i = 0; i < CLOSE_VERB.length && cls < 0; i++) if (NameSlot.norm(Normalize.of(CLOSE_VERB[i])).equals(w[0])) cls = 3;
        for (int i = 0; i < REMOVE_VERB.length && cls < 0; i++) if (NameSlot.norm(Normalize.of(REMOVE_VERB[i])).equals(w[0])) cls = 4;
        if (cls < 0) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 1; i < w.length; i++) {
            if (i > 1) b.append(' ');
            b.append(w[i]);
        }
        String rest = b.toString().trim();
        for (int i = 0; i < SIDES.length; i++) {
            if (rest.equals(NameSlot.norm(Normalize.of(SIDES[i][0])).trim())) return SIDES[i][cls];
        }
        return "";
    }

    /** The verbs that make the sentence a command, so a phrase after them can be a capability. */
    static final String[] LEAD = {"شغل", "ولع", "طفي", "اقفل", "اطفي", "قفل", "علي", "وطي", "زود", "قلل",
            "ارفع", "نزل", "افتح"};

    public static String capabilityPrefix(String said) {
        if (said == null) return "";
        String n = Normalize.of(said);
        if (n.length() == 0) return "";
        // owner review, 17 December: a prefix match without a command verb in front turned a question into an
        // action - «الفلاش مفتوح» starts with the torch's own phrase and was switching the torch on
        String first = n.split(" ")[0];
        boolean command = false;
        for (int i = 0; i < LEAD.length; i++) if (LEAD[i].equals(first)) command = true;
        if (!command) return "";
        String best = "";
        int bestLen = 0;
        for (int i = 0; i < TABLE.length; i++) {
            String[] phrases = TABLE[i][1].split("\\|");
            for (int k = 0; k < phrases.length; k++) {
                String p = Normalize.of(phrases[k]);
                if (p.length() <= bestLen) continue;
                if (!n.startsWith(p)) continue;
                if (n.length() > p.length() && n.charAt(p.length()) != ' ') continue;
                best = TABLE[i][0];
                bestLen = p.length();
            }
        }
        return best;
    }

    public static String capability(String said) {
        // «الكشاف شغال؟» is the same question as «الكشاف شغال»: a mark at the end is not a word
        String w = NameSlot.norm(said).replaceAll("[\\p{Punct}؟،]", "").trim();
        if (w.length() == 0) return "";
        for (int i = 0; i < TABLE.length; i++) {
            String[] names = TABLE[i][1].split("\\|");
            for (int j = 0; j < names.length; j++) {
                String name = NameSlot.norm(names[j]).replaceAll("[\\p{Punct}؟،]", "").trim();
                if (name.equals(w)) return TABLE[i][0];
            }
        }
        // A VERB IN FRONT OF A NAME THAT HAS TWO SIDES (main, 26 December): «اطفي الوضع الصامت» and «شغل الصامت»
        // are the silent mode, and neither is a program to look for.
        String side = stateWithVerb(said);
        if (side.length() > 0) return side;
        // and the same rule over the phone's own things: «قفل البيانات» is the data off, like «اقفل البيانات»
        String thing = thingWithVerb(said);
        if (thing.length() > 0) return thing;
        // the volume in his own words, which are not one fixed phrase: «ارفع الصوت»، «الصوت واطي» (a complaint,
        // so it raises), «عايز الصوت عالي»، «خلي الصوت واطي». One rule, in Volume (owner order, 17 December)
        String volume = Volume.id(said);
        if (volume.length() > 0) return volume;
        return "";
    }

    /**
     * The resolution order, in one place: a capability if the phrase names one, otherwise the app list,
     * otherwise unknown. Nothing here guesses between the two, and a capability answer never carries an app.
     */
    public static final class Resolved {
        public final String capability; // "" when it is an app
        public final String app;        // the app the caller resolved, "" when it is a capability
        public final boolean unknown;
        Resolved(String capability, String app, boolean unknown) {
            this.capability = capability; this.app = app; this.unknown = unknown;
        }
    }

    public static Resolved resolve(String said, String appFromList) {
        String cap = capability(said);
        if (cap.length() > 0) return new Resolved(cap, "", false);
        if (appFromList != null && appFromList.length() > 0) return new Resolved("", appFromList, false);
        return new Resolved("", "", true);
    }

    /**
     * The honest sentence for a radio Android will not let an app toggle silently: what the app cannot do, in one
     * line, and what it did do instead.
     *
     * <p>Main, 26 December: the line names the thing and carries a verb, and it does not say «أشغل» when he asked
     * to close it - the side is in the id, so the sentence is read from the side he asked for.
     */
    public static String panelInstead(String capability) {
        if (capability == null) return "";
        boolean off = capability.endsWith("_OFF");
        if (capability.startsWith("WIFI")) return off
                ? "مش بعرف أقفل الواي فاي من هنا — فتحتلك اللوحة، دوس عليه"
                : "مش بعرف أشغل الواي فاي من هنا — فتحتلك اللوحة، دوس عليه";
        if (capability.startsWith("BT")) return off
                ? "مش بعرف أقفل البلوتوث من هنا — فتحتلك اللوحة، دوس عليه"
                : "مش بعرف أشغل البلوتوث من هنا — فتحتلك اللوحة، دوس عليه";
        if (capability.startsWith("AIRPLANE")) return off
                ? "وضع الطيران بيتقفل من اللوحة — فتحتهالك، دوس عليه"
                : "وضع الطيران بيتفتح من اللوحة — فتحتهالك، دوس عليه";
        if (capability.startsWith("DATA")) return off
                ? "مش بعرف أقفل البيانات من هنا — فتحتلك اللوحة، دوس عليها"
                : "مش بعرف أشغل البيانات من هنا — فتحتلك اللوحة، دوس عليها";
        return "";
    }
}
