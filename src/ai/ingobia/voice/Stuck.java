package ai.ingobia.voice;

/**
 * What the app does when it is standing in front of a place it does not know.
 *
 * <p>Ahmed, 15 December: it must not answer «مش قادر». It looks the way up while there is a network, learns it, and
 * keeps it for next time. Three things are different and must be said differently: it searched and found something
 * it is sure of, it searched and found nothing it can trust, and it could not search at all because the phone is
 * offline. Only the first one may end in an action; the other two end in a question.
 *
 * <p>The app works offline, so the search is a thing that happens when there is a network and its result is kept -
 * never a thing the app assumes it will have later.
 */
public final class Stuck {

    /** It searched and is sure: this is the way, and it is kept. */
    public static final String FOUND = "اتعلمتها — هحفظ الطريق ده وأستعمله بعد كده";

    /** It searched and found nothing it can trust: he decides, and nothing is invented. */
    public static final String NOT_SURE = "دورت وماجاش حاجة مؤكدة — قوللي إنت الزرار اللي بيدخل عليها وأنا أحفظه";

    /** No network: it says so, and does not pretend to have learned anything. */
    public static final String NO_NET = "محتاج نت عشان أدور على الشاشة دي — وصل النت وأنا أدور وأحفظ";

    private Stuck() { }

    /**
     * The line for what happened. «found» is only true when something certain came back; an empty or unsure answer
     * is not found, and offline is never found.
     */
    public static String line(boolean online, boolean found) {
        if (!online) return NO_NET;
        if (found) return FOUND;
        return NOT_SURE;
    }

    /** Whether searching is worth a try: only with a network, and only for a place the app has no map for. */
    public static boolean worthSearching(boolean online, boolean hasMap) {
        return online && !hasMap;
    }
}
