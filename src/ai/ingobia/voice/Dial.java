package ai.ingobia.voice;

/**
 * The two ways a call can fail before it is a call, said as two different sentences.
 *
 * «مفيش رقم» and «التليفون رفض» look the same from his side («مش قادر أتصل») and mean completely different
 * things: one is a contact with no number in it, the other is the phone refusing to dial. He corrects
 * numbers fast, so telling him which one it was is the difference between a ten-second fix and a mystery.
 */
public final class Dial {

    public static final String NO_CONTACT = "مش لاقي الاسم ده في جهات اتصالك";
    public static final String NO_NUMBER = "الاسم موجود في جهات اتصالك بس مفيش عليه رقم";
    public static final String NO_PERMISSION = "إذن الاتصال مقفول — من الإعدادات › التطبيقات › إنجوبيا AI › الأذونات";
    public static final String REFUSED = "التليفون رفض يعمل المكالمة";
    public static final String NO_DIALER = "مفيش برنامج تليفون على الجهاز ده يفتح المكالمة";
    public static final String CALLED = "بتتكلم";

    private Dial() { }

    /** Why this contact cannot be called, or "" when it can. */
    public static String whyNot(String name, String number) {
        if (name == null || name.trim().length() == 0) return NO_CONTACT;
        if (number == null || number.trim().length() == 0) return "«" + name.trim() + "» " + NO_NUMBER;
        return "";
    }

    /** What to say after a failed start: the refusal is told apart from a phone that cannot dial at all. */
    public static String failure(Throwable t) {
        return failure(t == null ? "" : t.getClass().getSimpleName());
    }

    /** The same, from the class name alone, so this stays testable without a phone. */
    public static String failure(String className) {
        if ("SecurityException".equals(className)) return NO_PERMISSION;
        if ("ActivityNotFoundException".equals(className)) return NO_DIALER;
        return REFUSED;
    }

    /** What he hears when it worked: the name if there is one, never a number. */
    public static String done(String who) {
        return who == null || who.trim().length() == 0 ? CALLED : CALLED + " مع " + who.trim();
    }
}
