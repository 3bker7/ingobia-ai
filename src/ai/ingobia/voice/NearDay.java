package ai.ingobia.voice;

/**
 * «حط منبه الأححد الجاي»: a day he said, one letter away from the day he meant.
 *
 * <p>Main's decision, 21 December: a damaged word that is one letter from exactly one known day is not a reason for a
 * generic «مش فاهم» - the app offers the day it thinks he said, as a question with a yes: «أحط منبه الأحد الجاي؟».
 * The guess is never acted on without his yes, and when two days are equally close the app asks the plain question
 * instead: a guess between two is a coin toss, and a wrong day is a missed alarm.
 */
public final class NearDay {

    /** How long the offer waits for an answer. */
    public static final long LIFE_MS = 90000L;

    /** The words that make a sentence one where a day matters: an alarm, a reminder, an appointment. */
    static final String[] ASKS_FOR_A_DAY = {"منبه", "نبهني", "نبهنى", "فكرني", "فكرنى", "ذكرني", "ذكرنى",
            "موعد", "ميعاد", "معاد", "احجز", "حجز", "مقابله", "مقابلة"};

    /** The same days as When.DAYS, in the same order, the way he says them. */
    static final String[] SAYS = {"الأحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة", "السبت"};

    /** The parts of the day he names with the time: «بكرة الصبح», «بعد ما أرجع بليل». */
    static final String[] DAYPART = {"الصبح", "بليل", "بالليل", "العصر"};

    /** Words that are time, not a day he failed to say: «بعد ساعة»، «الأسبوع الجاي»، «الجاي» itself. */
    static final String[] PRAYER = {"صلاة", "الصلاه", "صلاه", "صلاتين"};

    static final String[] TIMEISH = {"ساعه", "ساعة", "دقيقه", "دقيقة", "سنه", "سنة", "الجاي", "الجاية", "بعد",
            "الاسبوع", "الشهر"};

    private static String waitingDay;
    private static String waitingSaid;
    private static long at;

    private NearDay() { }

    static String norm(String w) { return NameSlot.norm(Normalize.of(w)).trim(); }

    /** Levenshtein distance, letters. */
    static int distance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    /** True when the sentence is one where a day matters at all. */
    static boolean dayMatters(String said) {
        String n = norm(said);
        for (int i = 0; i < ASKS_FOR_A_DAY.length; i++) {
            if (WordMatch.has(n, norm(ASKS_FOR_A_DAY[i]))) return true;
        }
        return false;
    }

    /** The one day the damaged word is one letter from, or "" when there is none or more than one. */
    public static String guess(String said) {
        if (said == null || !dayMatters(said)) return "";
        // the app already reads this day: the offer is for the days it cannot read, never a question in front of an
        // answer it has. «السببت» and «اللسبت» are read as السبت by the day parser, and asking there would take back
        // six rows the app already gets right (measured, 21 December).
        if (When.namesDay(said)) return "";
        String[] words = norm(said).split("\\s+");
        String found = "";
        for (int w = 0; w < words.length; w++) {
            String word = words[w];
            if (word.length() < 3) continue;
            String best = "";
            int bestAt = 99;
            int tied = 0;
            for (int d = 0; d < When.DAYS.length; d++) {
                String day = norm(When.DAYS[d]);
                int dist = distance(word, day);
                if (dist == 0) { best = ""; bestAt = 0; tied = 0; break; }
                if (dist < bestAt) { best = SAYS[d]; bestAt = dist; tied = 1; }
                else if (dist == bestAt) { tied++; }
            }
            if (bestAt == 1 && tied == 1) {
                if (found.length() > 0 && !norm(found).equals(norm(best))) return ""; // two different days: no guess
                found = best;
            }
        }
        return found;
    }

    /** The sentence with the damaged word replaced by the day it was one letter from. */
    public static String corrected(String said, String day) {
        if (said == null || day == null || day.length() == 0) return said;
        String[] words = said.trim().split("\\s+");
        String dayNorm = norm(day);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = norm(words[i]);
            if (w.length() >= 3 && distance(w, dayNorm) == 1) {
                if (b.length() > 0) b.append(' ');
                b.append(day);
                continue;
            }
            if (b.length() > 0) b.append(' ');
            b.append(words[i]);
        }
        return b.toString();
    }

    /**
     * A day-shaped word the app cannot read and cannot guess at: «حط منبه القمر الصبح» has a word where the day goes
     * and the app used to answer about the hour and drop it, so the alarm could land on a day he did not say. The
     * answer is one question, never a guess (main, 21 December).
     *
     * <p>The slot is the word right before the part of the day («الصبح»، «بليل») or before «الجاي»: a number there is
     * an hour and not a day, and a word the day parser knows is already read.
     */
    public static String unclearDay(String said) {
        if (said == null || !dayMatters(said)) return "";
        if (When.namesDay(said)) return "";
        if (guess(said).length() > 0) return "";
        String[] w = norm(said).split("\\s+");
        for (int i = 1; i < w.length; i++) {
            boolean slot = in(DAYPART, w[i]) || w[i].equals(norm("الجاي")) || w[i].equals(norm("الجاية"));
            if (!slot) continue;
            String before = w[i - 1];
            if (before.length() < 3) continue;
            // any word the time parser already knows is not a day the app failed to read: «بكرة»، «النهاردة»،
            // «الأسبوع»، «ساعة» are all read, and asking «أنهي يوم؟» in front of them turned a working alarm into a
            // question (the gate's finding on 389, 21 December).
            if (When.timeWord(before)) continue;
            if (in(TIMEISH, before)) continue;
            // «صلاة» is a prayer, not a day the app failed to read (main, 31 December): «نبهني صلاة العصر» asked
            // «تحب أحطه أنهي يوم؟» because «صلاة» sat where the day goes, and the part missing from that sentence is
            // the hour. The hour question is asked by the reminder path, which knows a prayer from a part of the day.
            if (in(PRAYER, before)) continue;
            // the word has to sit right after the alarm word: «حط منبه القمر الصبح» is a day he failed to say, while
            // «نبهني أكلم المدير الصبح» is a reminder whose content is the sentence, not a day (the suite caught the
            // second one the moment the first was fixed, 21 December)
            if (i < 2 || !in(ASKS_FOR_A_DAY, w[i - 2])) continue;
            if (before.startsWith(norm("بعد"))) continue;
            if (Normalize.digit(before.charAt(0))) continue;
            if (in(DAYPART, before)) continue;
            // the verb that makes it an alarm is not the day: «نبهني الصبح» has no day in it at all
            if (in(ASKS_FOR_A_DAY, before)) continue;
            boolean known = false;
            for (int d = 0; d < When.DAYS.length; d++) if (before.equals(norm(When.DAYS[d]))) known = true;
            if (known) continue;
            return before;
        }
        return "";
    }

    /** The question for a day the app could not read at all. */
    public static final String WHICH_DAY = "تحب أحطه أنهي يوم؟";

    static boolean in(String[] list, String w) {
        for (int i = 0; i < list.length; i++) if (norm(list[i]).equals(w)) return true;
        return false;
    }

    /** What he hears: the whole request with the day the app thinks he said, as a yes-or-no question. */
    public static String ask(String said, String day) {
        String fixed = corrected(said, day);
        return "تقصد «" + fixed + "»؟";
    }

    public static synchronized String arm(String said, String day, long now) {
        waitingSaid = corrected(said, day);
        waitingDay = day;
        at = now;
        return ask(said, day);
    }

    /** The corrected sentence to run, or null when nothing is waiting or the offer has expired. */
    public static synchronized String pending(long now) {
        if (waitingSaid == null) return null;
        if (now - at > LIFE_MS) { clear(); return null; }
        return waitingSaid;
    }

    public static synchronized String day() { return waitingDay; }

    public static synchronized String take() {
        String s = waitingSaid;
        clear();
        return s;
    }

    public static synchronized void clear() {
        waitingSaid = null;
        waitingDay = null;
        at = 0;
    }

    /** He said something that is not a yes: the question is asked again once, then dropped. */
    public static final String WAITING = "قول أيوه أو لأ — أقصد اليوم ده؟";
}
