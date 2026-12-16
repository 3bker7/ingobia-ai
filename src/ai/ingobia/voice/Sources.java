package ai.ingobia.voice;

/**
 * The order the app tries when it does not know a place: the screen in front of it, then him, then the network.
 *
 * <p>Ahmed, 15 December, and the reason for the order: the network answers about an app in general, not about the
 * screen in front of him, so a path built from a page can be right for another phone and wrong on his. The screen
 * is already readable, and asking him once is cheaper and surer than any search.
 *
 * <p>So the network is the last thing tried, it is never tried when the screen already answered or when he can be
 * asked, and an answer that is not certain is not an answer at all.
 */
public final class Sources {

    /** The screen in front of him showed the way: nothing else is needed. */
    public static final String FROM_SCREEN = "بصيت على الشاشة ولقيت الزرار — بحفظ الطريق ده";

    /** It could not tell, so he is asked once, and what he shows is kept. */
    public static final String ASK_HIM = "سألتك المرة دي — دوس إنت على الزرار اللي بيدخل عليها وأنا أحفظه، ومش هسأل تاني";

    /** The network found something certain. */
    public static final String FROM_NET = "دورت على النت ولقيت الطريق — حفظته";

    /** The network answered, but not with anything it can trust. */
    public static final String NET_UNSURE = "دورت على النت وماجاش حاجة مؤكدة — دوس إنت الزرار وأنا أحفظه";

    /** Nothing to search with, and the screen did not answer either. */
    public static final String NO_NET = "مش عارف الشاشة دي، ومفيش نت أدور بيه — دوس الزرار وأنا أحفظه";

    private Sources() { }

    /**
     * The line for the first thing that answered, in the order the app tries them. A certain answer from the screen
     * ends it; otherwise he is asked; the network is reached only when he could not show it either and there is one.
     */
    public static String line(boolean fromScreen, boolean asked, boolean online, boolean netCertain) {
        if (fromScreen) return FROM_SCREEN;
        if (asked) return ASK_HIM;
        if (!online) return NO_NET;
        return netCertain ? FROM_NET : NET_UNSURE;
    }

    /** Whether the network may be tried at all: only after the screen and after him. */
    public static boolean maySearch(boolean fromScreen, boolean asked, boolean online) {
        return !fromScreen && !asked && online;
    }
}
