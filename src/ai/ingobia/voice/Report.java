package ai.ingobia.voice;

/**
 * One plain-text report about this app, for the one person who can tell us what is wrong: the man holding
 * the phone.
 *
 * It is built only from facts the app already holds — its own version, the system version, the state of
 * its own accessibility service, the last screen it already saw, its own counters and its own log. It
 * opens nothing, reads no app and touches no other program to produce it, and it says so on its last line.
 *
 * Everything that could carry a person is taken out: the sentence he spoke becomes its length, a name
 * becomes a count, and a phone number becomes a word. What is left is codes, states and reasons, which is
 * exactly what a failure needs in order to be diagnosed.
 */
public final class Report {

    /** The line that has to be on every report, so nobody thinks this reads his other apps. */
    public static final String CLOSING = "التقرير ده مقروء من التطبيق نفسه، مش من برامجك";

    /** How many log lines travel with the report: enough to see a pattern, few enough to read. */
    public static final int LOG_LINES = 20;

    private Report() { }

    /** Everything the report says, filled by the app from what it already knows. */
    public static final class Facts {
        public String version = "?";
        public int versionCode;
        public String skin = "";
        public String android = "";
        /** The phone's first ABI and whether this app's native engine can load there. */
        public String abi = "";
        /** Model, skin and Android version, as the app read them from the system. */
        public String device = "";
        public boolean serviceOn;
        public String frontPkg = "";
        public int frontState = TreeGate.WORTH_TRYING;
        public boolean frontSeen;
        public int namesKnown;
        public int screensMapped;
        public int logLines;
        /** How long the listening part has been up, or how long it has been down. */
        public String serviceUp = "";
        /** Whether this phone can hear Arabic offline, and in what mode the app is running. */
        public String speech = "";
        /** The two engine timings, when both have run: the numbers that decide which engine stays. */
        public String engines = "";
        /** Which of the three first-run items were on, as one code. */
        public String firstRun = "";
        public String dictionary = "";
        /**
         * What a request cost him in turns: how many were done on the first thing he said, and how many he gave up
         * on. The sentence was always counted; the session never was (Muse's review, 16 December).
         */
        public String attempts = "";
        /**
         * The codes and states the app recorded for itself (SafeLog). Not his log: that one stays on his
         * screen, because it carries his words and the names he spoke.
         */
        public java.util.List<String> events;
        /** The names this app has used this session, as a second line of defence over the event lines. */
        public java.util.List<String> knownNames;
    }

    /** The whole report, as plain text, ready to be copied in one press. */
    public static String build(Facts f) {
        if (f == null) f = new Facts();
        StringBuilder sb = new StringBuilder();
        sb.append("تقرير إنجوبيا AI — للفحص\n");
        sb.append("الإصدار: ").append(f.version).append(" (").append(f.versionCode).append(")\n");
        sb.append("التليفون: ").append(f.skin.length() > 0 ? f.skin : "مش معروف").append(" · أندرويد ").append(f.android).append('\n');
        if (f.device != null && f.device.length() > 0) sb.append("الجهاز: ").append(f.device).append('\n');
        if (f.abi != null && f.abi.length() > 0) sb.append("المحرك: ").append(f.abi).append('\n');
        sb.append("خدمة الوصول: ").append(f.serviceOn ? "شغالة" : "مقفولة").append('\n');
        if (f.serviceUp != null && f.serviceUp.length() > 0) sb.append(f.serviceUp).append('\n');
        if (f.speech != null && f.speech.length() > 0) sb.append("السماع: ").append(f.speech).append('\n');
        if (f.engines != null && f.engines.length() > 0) sb.append("المحركات: ").append(f.engines).append('\n');
        if (f.firstRun != null && f.firstRun.length() > 0) sb.append("الأول: ").append(f.firstRun).append('\n');
        sb.append("آخر شاشة شفتها: ").append(frontLine(f)).append('\n');
        sb.append("أسامي استخدمها التطبيق: ").append(Calc.toArabicDigits("" + f.namesKnown)).append('\n');
        sb.append("الشاشات المتعلمة: ").append(Calc.toArabicDigits("" + f.screensMapped)).append('\n');
        sb.append("سطور اللوج: ").append(Calc.toArabicDigits("" + f.logLines)).append('\n');
        if (f.attempts != null && f.attempts.length() > 0) sb.append("الطلبات: ").append(f.attempts).append('\n');
        if (f.dictionary != null && f.dictionary.length() > 0) sb.append(f.dictionary).append('\n');
        sb.append("آخر ").append(Calc.toArabicDigits("" + LOG_LINES)).append(" سطر (كودات):\n");
        java.util.List<String> events = f.events == null ? new java.util.ArrayList<String>() : f.events;
        int from = events.size() > LOG_LINES ? events.size() - LOG_LINES : 0;
        if (events.isEmpty()) sb.append("(مفيش سطور)\n");
        else {
            for (int i = from; i < events.size(); i++) {
                sb.append(Calc.toArabicDigits("" + (i - from + 1))).append(") ")
                        .append(noNames(events.get(i), f.knownNames)).append('\n');
            }
        }
        sb.append(CLOSING);
        return sb.toString();
    }

    /** The last N lines, oldest first, so the report reads in the order things happened. */
    static String tail(String log, int n) {
        if (log == null || log.trim().length() == 0) return "";
        String[] all = log.trim().split("\n");
        int from = all.length > n ? all.length - n : 0;
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < all.length; i++) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(all[i].trim());
        }
        return sb.toString();
    }

    /**
     * Whether the last screen could be read at all, and nothing about which app it was.
     *
     * The package name was the only device-derived thing in the report and the one field that named an app
     * he uses. It is not needed to diagnose anything: the state alone says whether the tree was readable,
     * which is what every screen failure turns on. The package stays inside the app, where it decides the
     * state.
     */
    static String frontLine(Facts f) {
        if (!f.frontSeen || f.frontPkg == null || f.frontPkg.length() == 0) return "مش شفت برنامج قدامي لسه";
        if (f.frontState == TreeGate.NOT_WORTH_TRYING) return "شاشتها مخبّية عني";
        if (f.frontState == TreeGate.WORTH_TRYING_DOUBT) return "شاشتها مقروءة جزئيًا";
        return "شاشتها مقروءة";
    }

    /**
     * One log line with every person taken out: the spoken sentence becomes its length, a name becomes a
     * count, a long number becomes a word. Nothing here tries to recognise a name by its sound, so no
     * phrasing can slip through.
     */
    public static String noNames(String line) { return noNames(line, null); }

    public static String noNames(String line, java.util.List<String> knownNames) {
        if (line == null) return "";
        String s = LogMask.maskNames(LogMask.mask(line));
        s = maskKnown(s, knownNames);
        s = countNames(s);
        s = maskNumbers(s);
        return s.trim().replaceAll("  +", " ");
    }

    /**
     * The names this app itself used, taken out wherever they appear. This is the reliable half of the
     * masking: the app knows the names it resolved, so it does not have to guess at them from the shape of
     * a sentence. Both the name as it was written and its normalised form are matched.
     */
    static String maskKnown(String s, java.util.List<String> names) {
        if (s == null || s.length() == 0 || names == null || names.isEmpty()) return s;
        String out = s;
        for (int i = 0; i < names.size(); i++) {
            String n = names.get(i);
            if (n == null) continue;
            String raw = n.trim();
            if (raw.length() < 2) continue;
            out = maskOne(out, raw);
        }
        return out;
    }

    /** One name out, with a preposition glued to it: «لمحمود» goes whole, not as a stray «ل». */
    static String maskOne(String s, String name) {
        if (s.indexOf(name) < 0) return s;
        StringBuilder sb = new StringBuilder();
        int from = 0;
        while (true) {
            int at = s.indexOf(name, from);
            if (at < 0) break;
            int start = at;
            if (at > 0) {
                char p = s.charAt(at - 1);
                boolean glued = p == 'ل' || p == 'ب';
                boolean wordStart = at - 1 == 0 || s.charAt(at - 2) == ' ';
                if (glued && wordStart) start = at - 1;
            }
            sb.append(s, from, start).append('…');
            from = at + name.length();
        }
        sb.append(s.substring(from));
        return sb.toString();
    }

    /** «…» is where a name was; how many were there is the useful fact, not who they were. */
    static String countNames(String s) {
        if (s == null || s.indexOf('…') < 0) return s;
        int n = 0;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '…') { n++; continue; }
            sb.append(c);
        }
        String count = n == 1 ? "اسم واحد" : (n == 2 ? "اسمين" : Calc.toArabicDigits("" + n) + " أسماء");
        // the count goes back where the first name was, so the line still reads as a sentence
        return replaceFirstWordGap(s, count);
    }

    /**
     * The count goes back into the first place a name was, so the line still reads as a sentence:
     * «بتتكلم مع …» becomes «بتتكلم مع اسم واحد».
     */
    private static String replaceFirstWordGap(String original, String count) {
        int at = original.indexOf('…');
        if (at < 0) return original;
        StringBuilder sb = new StringBuilder();
        boolean used = false;
        for (int i = 0; i < original.length(); i++) {
            char c = original.charAt(i);
            if (c == '…') {
                if (!used) { sb.append(count); used = true; }
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /** A phone number or any long run of digits is a person too. */
    static String maskNumbers(String s) {
        if (s == null || s.length() == 0) return s;
        StringBuilder out = new StringBuilder(s.length());
        int run = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean digit = (c >= '0' && c <= '9') || (c >= 0x0660 && c <= 0x0669);
            if (digit) { run++; continue; }
            if (run >= 7) out.append("رقم");
            else for (int k = i - run; k < i; k++) out.append(s.charAt(k));
            run = 0;
            out.append(c);
        }
        if (run >= 7) out.append("رقم");
        else for (int k = s.length() - run; k < s.length(); k++) out.append(s.charAt(k));
        return out.toString();
    }
}
