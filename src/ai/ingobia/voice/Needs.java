package ai.ingobia.voice;

/**
 * What it says when it heard him and did not understand: a question, never silence.
 *
 * <p>Silence is the worst answer this app can give. He says «افتحه» and nothing happens, so he cannot tell
 * whether it heard him, misunderstood him, or died — and a man who cannot tell stops using the thing. A question
 * costs him one word and tells him the app is alive and listening.
 *
 * <p>So every sentence it heard and did not understand gets a question, and the question names the one thing
 * missing when the verb says which thing that is: «كلمه» asks who, «افتحه» asks what, «ابعتله» asks who and what,
 * an alarm with no time asks what time. When the verb says nothing, it says it did not understand and asks him to
 * say it again in his own words — which is still an answer, and still not silence.
 */
public final class Needs {

    /** The last resort, when the sentence names no verb it knows. */
    public static final String GENERIC = "مفهمتش — قولها تاني بكلامك";

    private Needs() { }

    /** The question for a sentence it heard and could not understand. Never empty. */
    public static String ask(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return "ماسمعتش حاجة — قولها تاني";
        String[] t = words(s);
        boolean call = has(t, "كلم", "كلمه", "كلمها", "كلمهم", "اتصل", "رن", "كلمني");
        boolean send = has(t, "ابعت", "ابعث", "ابعتله", "ابعتلها", "ارسل", "رسالة");
        boolean open = has(t, "افتح", "افتحه", "افتحها", "افتحلي", "شغل", "شغله", "شغلها", "وريني");
        boolean search = has(t, "دور", "ابحث", "بحث");
        boolean alarm = has(t, "منبه", "نبهني", "صحيني", "صحيلي", "اصحى", "أصحى", "نبه");
        boolean remind = has(t, "فكرني", "ذكرني", "افتكرني");
        boolean note = has(t, "اكتب", "سجل", "سجلها");
        boolean calc = has(t, "احسب", "احسبلي", "كام", "اضرب", "اقسم", "اطرح", "اجمع");
        boolean post = has(t, "بوست", "حالة");
        if (call) return "أكلم مين؟";
        if (send) return "أبعت لمين، وأقول إيه؟";
        if (alarm) return "المنبه الساعة كام؟";
        if (remind) return "أفكرك بإيه، وإمتى؟";
        if (calc) return "أحسب إيه؟";
        if (note) return "أكتب إيه؟";
        if (post) return "أنشر إيه، وفين؟";
        if (search) return "أدور على إيه؟";
        if (has(t, "روح", "اذهب", "سافر")) return "أروح فين؟";
        if (has(t, "هات", "جيب", "جيبلي")) return "أجيب إيه؟";
        if (has(t, "اعمل", "اعملها", "اعملي", "سوي")) return "أعمل إيه؟";
        if (open) return "أفتح إيه؟";
        return GENERIC;
    }

    /** True when the question names a specific missing thing, rather than the last resort. */
    public static boolean specific(String question) {
        return question != null && question.length() > 0 && !GENERIC.equals(question);
    }

    private static String[] words(String s) {
        String n = NameSlot.norm(Normalize.of(s));
        return n.length() == 0 ? new String[0] : n.split("\\s+");
    }

    private static boolean has(String[] tokens, String... wanted) {
        for (int i = 0; i < tokens.length; i++) {
            for (int j = 0; j < wanted.length; j++) {
                if (tokens[i].equals(NameSlot.norm(Normalize.of(wanted[j])))) return true;
            }
        }
        return false;
    }
}
