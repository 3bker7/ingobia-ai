package ai.ingobia.voice;

/**
 * The stage of a route that waits for a verification code.
 *
 * A route that reaches a screen asking for a code - a sign-up, a password recovery, a login - declares that it is
 * waiting, and only then does anything here read a notification. Four rules hold the whole thing, and each one is
 * a way this feature goes wrong in other apps:
 *
 *   1. Nothing is read unless a route has declared it is waiting for a code, from a named app, in a named window.
 *   2. The code is never kept. It is handed to the caller, filled once, and dropped: not stored, not logged, and
 *      never written to the journal. That matters because the write-ahead log records the detail of an action, and
 *      a verification code in that log would be a password on disk.
 *   3. A code is only taken from the app the route is in. A code from another app is refused, even if it is the
 *      right shape, because filling one app's code into another app's field is how an account gets taken.
 *   4. If no code arrives inside the window, the stage says so and stops. It does not wait for ever and it does not
 *      guess.
 */
public final class CodeWait {

    /** The shortest and longest code the app will fill. Outside this, it is not a code he is being asked for. */
    public static final int MIN_DIGITS = 4;
    public static final int MAX_DIGITS = 8;

    /** How long a route waits before it gives up. Two minutes is longer than any code takes and shorter than a nap. */
    public static final long WINDOW_MS = 120000L;

    public static final int NONE = 0;        // nothing to do: not waiting, or not this app, or not a code
    public static final int CODE = 1;        // a code for this app, in this window
    public static final int WRONG_APP = 2;   // a code-shaped thing from another app
    public static final int EXPIRED = 3;     // the window closed

    /** One notification as the system hands it over. */
    public static final class Note {
        public final String pkg;
        public final String title;
        public final String text;

        public Note(String pkg, String title, String text) {
            this.pkg = pkg == null ? "" : pkg;
            this.title = title == null ? "" : title;
            this.text = text == null ? "" : text;
        }
    }

    /** What to do with what arrived. The code is in this value and nowhere else. */
    public static final class Result {
        public final int what;
        public final String code;
        public final String why;

        Result(int what, String code, String why) {
            this.what = what;
            this.code = code == null ? "" : code;
            this.why = why == null ? "" : why;
        }

        public boolean usable() { return what == CODE && code.length() >= MIN_DIGITS; }

        /** The code is dropped by the caller after it is filled; this makes that explicit and testable. */
        @Override public String toString() {
            return what == CODE ? "code(" + code.length() + " digits)" : why;
        }
    }

    private String pkg = "";
    private long startedAt;
    private long window = WINDOW_MS;
    private boolean waiting;
    private boolean used;

    /** A route declares that it is waiting for a code from this app, from now. */
    public synchronized void begin(String pkg, long now) {
        begin(pkg, now, WINDOW_MS);
    }

    /** The same, with the window handed in, so a test does not wait two minutes for it. */
    public synchronized void begin(String pkg, long now, long windowMs) {
        this.pkg = pkg == null ? "" : pkg;
        this.startedAt = now;
        this.window = windowMs > 0 ? windowMs : WINDOW_MS;
        this.waiting = this.pkg.length() > 0;
        this.used = false;
    }

    /** The route got what it needed, or gave up. Either way nothing is read after this. */
    public synchronized void stop() {
        waiting = false;
        used = false;
        pkg = "";
    }

    public synchronized boolean waiting() {
        return waiting && !used;
    }

    /** True when the window has closed: the stage says so and stops, it never extends itself. */
    public synchronized boolean expired(long now) {
        return waiting && now - startedAt > window;
    }

    /** The code words a message uses when it is handing one over. Without one of these, digits are just digits. */
    private static final String[] CODE_WORDS = {"كود", "الكود", "رمز", "الرمز", "تحقق", "التحقق", "تأكيد",
        "code", "otp", "verification", "verify", "passcode", "pin"};

    /**
     * One notification arrives. Only a notification from the app the route is in, inside the window, that carries
     * something shaped like a code, produces a code. Everything else is refused with the reason.
     */
    public synchronized Result onNotification(Note note, long now) {
        if (!waiting) {
            return new Result(NONE, "", "مفيش مسار مستني كود");
        }
        if (used) {
            return new Result(NONE, "", "الكود اتاخد خلاص");
        }
        if (note == null) {
            return new Result(NONE, "", "مفيش إشعار");
        }
        if (expired(now)) {
            waiting = false;
            return new Result(EXPIRED, "", "الوقت خلص والكود مجاش");
        }
        if (!note.pkg.equals(pkg)) {
            // rule 3: a code-shaped thing from another app is refused even when it looks right
            if (codeIn(note).length() > 0) {
                return new Result(WRONG_APP, "", "الكود جاي من تطبيق تاني: " + note.pkg);
            }
            return new Result(NONE, "", "إشعار من تطبيق تاني");
        }
        String code = codeIn(note);
        if (code.length() == 0) {
            return new Result(NONE, "", "الإشعار مالوش كود");
        }
        used = true;        // one code per declaration: a second notification cannot overwrite the first
        return new Result(CODE, code, "");
    }

    /** The digits of a code in this notification, or empty when what arrived is not a code. */
    static String codeIn(Note note) {
        String body = (note.title + " " + note.text).trim();
        if (body.length() == 0) {
            return "";
        }
        boolean saysCode = false;
        String lower = body.toLowerCase(java.util.Locale.ROOT);
        for (String w : CODE_WORDS) {
            if (lower.contains(w.toLowerCase(java.util.Locale.ROOT))) {
                saysCode = true;
                break;
            }
        }
        StringBuilder digits = new StringBuilder();
        int groups = 0;
        boolean inGroup = false;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (Digits.isDigit(c)) {
                digits.append(Digits.toWestern(String.valueOf(c)));
                inGroup = true;
            } else if (c == ' ' || c == '-' || c == '\u2013' || c == '\u00A0') {
                if (inGroup) {
                    groups++;
                }
                inGroup = false;
            } else if (inGroup) {
                inGroup = false;
                groups++;
            }
        }
        if (digits.length() == 0) {
            return "";
        }
        // Without a code word, digits are just digits: a bare «1234» is not a code because it is four digits. The
        // message has to say it is handing one over, and that is also what keeps a price, a date and a phone number
        // out even when the app is the right one.
        if (!saysCode) {
            return "";
        }
        if (digits.length() < MIN_DIGITS || digits.length() > MAX_DIGITS) {
            return "";
        }
        // a decimal separator means money, and a date has separators inside the number
        if (body.indexOf('.') >= 0 || body.indexOf('\u066B') >= 0) {
            return "";
        }
        return digits.toString();
    }

    /**
     * The journal line for this stage. It exists so that the one thing that must never be written down has a place
     * to be deliberately absent: no code, and no length of one that could be searched.
     */
    public static String journalLine(String outcome) {
        return "code-stage · " + (outcome == null ? "" : outcome);
    }
}
