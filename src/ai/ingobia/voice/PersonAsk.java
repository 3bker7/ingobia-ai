package ai.ingobia.voice;

/**
 * «افتح شات محمود جوه واتساب»: a person by name, inside an app, as one request.
 *
 * <p>The shape is: the chat word, the name he said, then the app - «شات محمود جوه واتساب», «المحادثات في
 * فيسبوك مع محمود» is not this shape and stays what it was. The name is carried as he said it; the app is
 * resolved by the same table every other app name goes through.
 */
public final class PersonAsk {

    private PersonAsk() { }

    /** The words that make the sentence a chat with a person rather than a place. */
    static final String[] CHAT_LEAD = {"شات", "الشات", "محادثه", "المحادثه", "محادثة", "المحادثة",
            "دردشه", "الدردشه", "chat", "chats"};

    /** {app, person} when the sentence is that shape, null otherwise. */
    public static String[] of(String said) {
        if (said == null) return null;
        String t = said.trim().replaceAll("\\s+", " ");
        if (t.length() == 0) return null;
        String[] w = t.split(" ");
        if (w.length < 4) return null;
        boolean lead = false;
        for (int i = 0; i < CHAT_LEAD.length; i++) {
            if (NameSlot.norm(Normalize.of(CHAT_LEAD[i])).equals(NameSlot.norm(Normalize.of(w[0])))) lead = true;
        }
        if (!lead) return null;
        // the app comes after a connector; everything between the chat word and the connector is the name
        for (int i = 2; i < w.length - 1; i++) {
            String c = NameSlot.norm(Normalize.of(w[i]));
            boolean inside = c.equals("جوه") || c.equals("داخل") || c.equals("في") || c.equals("على");
            if (!inside) continue;
            StringBuilder person = new StringBuilder();
            for (int j = 1; j < i; j++) { if (person.length() > 0) person.append(' '); person.append(w[j]); }
            StringBuilder app = new StringBuilder();
            for (int j = i + 1; j < w.length; j++) { if (app.length() > 0) app.append(' '); app.append(w[j]); }
            String p = person.toString().trim(), a = app.toString().trim();
            if (p.length() == 0 || a.length() == 0) return null;
            return new String[]{a, p};
        }
        return null;
    }

    /** The line before it happens. */
    public static String line(String person, String appName) {
        return "هيفتح شات " + clean(person) + " في " + clean(appName);
    }

    /** What he hears when the chat is open. */
    public static String reached(String person, String appName) {
        return "فتحت شات " + clean(person) + " في " + clean(appName);
    }

    /** What he hears when it stopped, with the reason - never silence. */
    public static String stopped(String person, String appName, String why) {
        String w = why == null || why.trim().length() == 0 ? "مالقيتوش على الشاشة" : why.trim();
        return "وقفت عند شات " + clean(person) + " في " + clean(appName) + " — " + w;
    }

    /** The name was not on the screen after the search: said plainly, with the name he used. */
    public static String notFound(String person, String appName) {
        return "مش لاقي «" + clean(person) + "» في " + clean(appName);
    }

    private static String clean(String s) {
        return s == null || s.trim().length() == 0 ? "البرنامج" : s.trim();
    }
}
