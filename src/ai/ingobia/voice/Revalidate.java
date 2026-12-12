package ai.ingobia.voice;

import java.util.List;

/**
 * The number, checked once more at the moment it is used.
 *
 * The contact list is cached for two minutes, and his confirmation is pressed a few seconds after he speaks.
 * In between, the contact can be edited, deleted, or have a second number added, and the cached number is
 * then a number that no longer belongs to the person whose name he approved. A call or a message to the wrong
 * number is the failure this app cannot make, so the pair is re-read live right before the dial or the send,
 * and anything other than the same name and the same number stops with a sentence.
 *
 * Plain Java for the decision, one live read for the data.
 */
public final class Revalidate {

    public static final int SAME = 0;
    /** The name is still in the contacts, with a different number. */
    public static final int CHANGED = 1;
    /** The name is not in the contacts any more. */
    public static final int GONE = 2;
    /** The read itself failed, so nothing can be confirmed. */
    public static final int UNREADABLE = 3;

    public static final String CHANGED_SAID = "رقم «%s» اتغيّر في جهات الاتصال — مش هعمل حاجة";
    public static final String GONE_SAID = "«%s» مش موجود في جهات الاتصال — مش هعمل حاجة";
    public static final String UNREADABLE_SAID = "مش قادر أقرا جهات الاتصال دلوقتي — مش هعمل حاجة";

    private Revalidate() { }

    /** The decision, from a live list of contacts. Pure: the same list always gives the same verdict. */
    public static int check(String name, String wanted, List<String[]> live) {
        if (live == null) return UNREADABLE;
        String n = NameSlot.norm(Normalize.of(name == null ? "" : name)).trim();
        String w = ChatIdentity.digits(wanted);
        boolean named = false;
        for (int i = 0; i < live.size(); i++) {
            String[] p = live.get(i);
            if (p == null || p.length < 2) continue;
            String pn = NameSlot.norm(Normalize.of(p[0] == null ? "" : p[0])).trim();
            if (n.length() == 0 || !pn.equals(n)) continue;
            named = true;
            // the same number written with or without its country code is the same number
            String have = ChatIdentity.digits(p[1]);
            if (have.equals(w) || (w.length() >= 9 && ChatIdentity.tail(have).equals(ChatIdentity.tail(w)))) return SAME;
        }
        return named ? CHANGED : GONE;
    }

    /** What he hears, or "" when the number is still the same one. */
    public static String said(int verdict, String name) {
        if (verdict == SAME) return "";
        String shown = name == null || name.trim().length() == 0 ? "اللي طلبته" : name.trim();
        if (verdict == CHANGED) return String.format(CHANGED_SAID, shown);
        if (verdict == GONE) return String.format(GONE_SAID, shown);
        return UNREADABLE_SAID;
    }

}
