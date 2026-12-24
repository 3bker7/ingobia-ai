package ai.ingobia.voice;

/**
 * A yes answers the thing that was in front of him when he was asked, and nothing else (main, 24 December).
 *
 * <p>The rule in his words: «موافقة على حاجة اتقالت في لحظة، مابتنفعش لحاجة اتقالت في لحظة تانية. الـ«أيوه» اللي بتيجي
 * بعد كلام تاني مش موافقة على القديم — دي موافقة على اللي هو شايفه دلوقتي، ولو مفيش حاجة قدامه، يبقى مفيش حاجة تتنفذ.»
 *
 * <p>So a question has a life, and a send has a body: the name and the words that were spoken back to him. If the life
 * ran out, the yes is late. If the name or the words are not the ones he heard, the yes is for something else and the
 * app asks again instead of sending.
 */
public final class Consent {

    /** How long the plan question waits. The same window the halves already had. */
    public static final long PLAN_LIFE_MS = 30 * 1000L;

    /** How long a message waits for its yes. The same window SendAsk already had. */
    public static final long SEND_LIFE_MS = 90 * 1000L;

    /** Said when a yes arrives after the question's life ran out: nothing runs, and he is told why. */
    public static final String STALE = "الخطة دي بقت قديمة — قولها تاني لو لسه عايزها";

    /** Said when the thing waiting changed under him: the app asks about what is in front of him now. */
    public static final String REASK = "اللي قدامي دلوقتي غير اللي سألت عليه — أأكد تاني؟";

    private Consent() { }

    /** True while a question asked at {@code askedAt} can still be answered. */
    public static boolean fresh(long now, long askedAt, long life) {
        if (askedAt <= 0) return false;
        long age = now - askedAt;
        return age >= 0 && age <= life;
    }

    /** True when the message he would send is the one he heard: same person, same words. */
    public static boolean sameSend(String askedName, String askedText, String nowName, String nowText) {
        return eq(askedName, nowName) && eq(askedText, nowText);
    }

    private static boolean eq(String a, String b) {
        return (a == null ? "" : a.trim()).equals(b == null ? "" : b.trim());
    }
}
