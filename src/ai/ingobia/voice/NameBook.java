package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The names this app has used, kept only so they can be taken back out of anything that leaves the phone.
 *
 * The report and the copied log both leave, and a log line that says «المرسل إليه: «محمود»» would carry a
 * person with it. The app knows which names it resolved, so it does not have to guess at them from the
 * shape of a sentence: it remembers the names it touched this session, and the report replaces each one
 * with a count. Nothing here is written to disk, nothing leaves the process, and the list is capped so it
 * can never become a copy of his contacts.
 */
public final class NameBook {

    /** Enough to cover a session of commands, few enough to stay a working set and not an address book. */
    public static final int MAX = 120;

    private static final List<String> SEEN = new ArrayList<String>();

    private NameBook() { }

    public static void add(String name) {
        if (!Learners.mayLearn("NameBook.add")) return;          // row 19
        if (name == null) return;
        String n = name.trim();
        if (n.length() < 2) return;
        synchronized (SEEN) {
            if (SEEN.contains(n)) return;
            if (SEEN.size() >= MAX) SEEN.remove(0);
            SEEN.add(n);
        }
    }

    /** A copy, so a caller cannot change the record by accident. */
    /** A recipient that is a phone number needs no contact: the digits are the address. */
    public static boolean isNumber(String name) {
        if (name == null) return false;
        String d = Numbers.digits(name).replaceAll("[^0-9]", "");
        return d.length() >= 7;
    }

    public static List<String> all() {
        synchronized (SEEN) { return new ArrayList<String>(SEEN); }
    }

    public static int count() {
        synchronized (SEEN) { return SEEN.size(); }
    }

    public static void clear() {
        synchronized (SEEN) { SEEN.clear(); }
    }
}
