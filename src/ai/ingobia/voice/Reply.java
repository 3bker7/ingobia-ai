package ai.ingobia.voice;

/**
 * The short things he says that are not orders and not questions, and the answer each one gets.
 *
 * <p>Owner's blind set, 18 December: «استنى»، «اسكت»، «وقف»، «بعدين إمتى»، «أنهي واحد» and questions about what the app can do
 * all came back «مش فاهم». «مش فاهم» is the answer for a sentence the app cannot read; these it can read. Answering
 * nothing - or answering «مش فاهم» - to a man talking to it is the app pretending not to hear.
 */
public final class Reply {

    private Reply() { }

    /** What he says, and what the app answers. Whole sentences only: a word inside a longer sentence is not this. */
    public static final String[][] PAIRS = {
        {"استنى", "ماشي، مستني"},
        {"استني", "ماشي، مستني"},
        {"استنى شوية", "ماشي، مستني"},
        {"استنى ثانية", "ماشي، مستني"},
        {"اسكت", "ماشي"},
        {"اسكتي", "ماشي"},
        {"اقفل", "ماشي"},
        {"بطل كلام", "ماشي"},
        {"وقف", "أوقف إيه؟"},
        {"وقفي", "أوقف إيه؟"},
        {"أوقف", "أوقف إيه؟"},
        {"كفاية", "ماشي"},
        {"كفاية كده", "ماشي"},
        {"بس كده", "ماشي"},
        {"خلصت", "تمام"},
        {"ماشي", "تمام"},
        {"طيب", "تمام"},
        {"أيوه", "تمام"},
        {"ايوة", "تمام"},
        {"لا", "تمام"},
        {"بعدين إمتى", "قوللي عايز إيه وأنا أقولك"},
        {"بعدين امتي", "قوللي عايز إيه وأنا أقولك"},
        {"أنهي واحد", "قوللي اسم واحد منهم وأنا أعمله"},
        {"انهي واحد", "قوللي اسم واحد منهم وأنا أعمله"},
        {"أعمل إيه", "قوللي اللي محتاجه وأنا أشوف أقدر أعمله ولا لأ"},
        {"اعمل ايه", "قوللي اللي محتاجه وأنا أشوف أقدر أعمله ولا لأ"},
        {"إنت بتعرف تعمل إيه", "بفتح البرامج، بكلم وأبعت رسايل، بظبط منبهات وتذكيرات، وبحسب — ولو مش عارف حاجة بسألك"},
        {"انت بتعرف تعمل ايه", "بفتح البرامج، بكلم وأبعت رسايل، بظبط منبهات وتذكيرات، وبحسب — ولو مش عارف حاجة بسألك"},
        {"تقدر تعمل إيه", "بفتح البرامج، بكلم وأبعت رسايل، بظبط منبهات وتذكيرات، وبحسب — ولو مش عارف حاجة بسألك"},
        {"تقدر تعمل ايه", "بفتح البرامج، بكلم وأبعت رسايل، بظبط منبهات وتذكيرات، وبحسب — ولو مش عارف حاجة بسألك"},
        {"بتعرف تعمل إيه", "بفتح البرامج، بكلم وأبعت رسايل، بظبط منبهات وتذكيرات، وبحسب — ولو مش عارف حاجة بسألك"},
        {"بتعرف تعمل ايه", "بفتح البرامج، بكلم وأبعت رسايل، بظبط منبهات وتذكيرات، وبحسب — ولو مش عارف حاجة بسألك"},
        {"بتعرف تعمل حاجة", "بفتح البرامج، بكلم وأبعت رسايل، بظبط منبهات وتذكيرات، وبحسب — ولو مش عارف حاجة بسألك"},
        {"إنت مين", "أنا إنجوبيا — بسمعك وبعمل اللي تقوله على التليفون"},
        {"انت مين", "أنا إنجوبيا — بسمعك وبعمل اللي تقوله على التليفون"},
        {"عامل إيه", "تمام، شكرًا — تحب أعمل حاجة؟"},
        {"عامل ايه", "تمام، شكرًا — تحب أعمل حاجة؟"},
        // a greeting is the first thing anyone says to it, and the owner's seventh set put it first (U01, 19 December):
        // the app answered «صباح الخير» with a question, which is the app pretending not to hear a man saying good morning
        {"صباح الخير", "صباح النور"},
        {"صباح النور", "صباح الخير"},
        {"صباح الخير يا ابني", "صباح النور"},
        {"مساء الخير", "مساء النور"},
        {"مساء النور", "مساء الخير"},
        {"إيه الأخبار", "الحمد لله — إيه أخبارك إنت؟"},
        // main, 26 December: «الحمد لله» و«أكد» جمل مش أوامر، ولازم ياخدوا رد أو سؤال واحد يوضّح، مش سؤال عن برنامج.
        // «أكد» لو فيه سؤال مستني بيتصرف قبل الرد ده في المسار (Yes)، فالرد ده للحالة اللي مفيش فيها حاجة مستنية.
        {"الحمد لله", "ربنا يكرمك — تحب أعمل حاجة؟"},
        {"الحمد لله والشكر لله", "ربنا يكرمك — تحب أعمل حاجة؟"},
        {"أكد", "مفيش حاجة مستنية منك تأكيد — عايز أعمل إيه؟"},
        {"اكد", "مفيش حاجة مستنية منك تأكيد — عايز أعمل إيه؟"},
        {"أكيد", "مفيش حاجة مستنية منك تأكيد — عايز أعمل إيه؟"},
        {"اكيد", "مفيش حاجة مستنية منك تأكيد — عايز أعمل إيه؟"},
        {"ايه الاخبار", "الحمد لله — إيه أخبارك إنت؟"},
        {"إيه أخبارك", "الحمد لله — إنت أخبارك إيه؟"},
        {"ايه اخبارك", "الحمد لله — إنت أخبارك إيه؟"},
        {"إزيك", "تمام الحمد لله، إنت إزيك؟"},
        {"ازيك", "تمام الحمد لله، إنت إزيك؟"},
        {"إزيك يا ابني", "تمام الحمد لله، إنت إزيك؟"},
        {"ازيك يا ابني", "تمام الحمد لله، إنت إزيك؟"},
        {"شكرا", "العفو"},
        {"شكرًا", "العفو"},
        {"تسلم", "ربنا يكرمك"},
        // «خلاص مفيش داعي، أنا عملته بنفسي»: he changed his mind, and the app does nothing and says so (seventh set, V05,
        // 19 December - a man who says «never mind» to it should not be asked a question back)
        {"خلاص مفيش داعي أنا عملته بنفسي", "تمام"},
        {"خلاص مفيش داعي انا عملته بنفسي", "تمام"},
        {"خلاص مفيش داعي", "تمام"},
        {"مفيش داعي", "تمام"},
        {"أنا عملته بنفسي", "تمام"},
        {"انا عملته بنفسي", "تمام"}
    };

    /** The words that carry no meaning of their own here: «اسكت شوية» and «استنى لحظة» are the same as «اسكت» و«استنى». */
    static final String[] FILLER = {"شوية", "شويه", "لحظة", "لحظه", "كده", "بس", "بليز", "please", "ثانية", "ثانيه"};

    /**
     * The answer to this sentence, or "" when it is not one of them.
     *
     * <p>A stop word takes one filler word: «اسكت شوية» and «كفاية كده» are what he says when he is in a hurry, and they
     * came back as a question about the time (owner's third review, 18 December). A command is matched whole - the two
     * are not the same measure.
     */
    public static String to(String said) {
        if (said == null) return "";
        String t = clean(said);
        if (t.length() == 0) return "";
        for (int i = 0; i < PAIRS.length; i++) {
            if (t.equals(clean(PAIRS[i][0]))) return PAIRS[i][1];
        }
        // the same, with one filler word taken out: «شوية»، «لحظة»، «كده»
        String trimmed = withoutFiller(t);
        if (!trimmed.equals(t)) {
            for (int i = 0; i < PAIRS.length; i++) {
                if (trimmed.equals(clean(PAIRS[i][0]))) return PAIRS[i][1];
            }
        }
        return close(t);
    }

    /**
     * The sentence one or two letters away from one the app answers.
     *
     * <p>Main, 26 December: a sentence that is not a command gets a reply or «مش فاهم»، ومش سؤال برنامج. The
     * recogniser mangles a sentence it has never heard the way it mangles a name - «صباح الخر» is «صباح الخير» in
     * his own examples, and the app answered it «تقصد برنامج اسمه «صباح الخر»؟». The distance is measured against
     * the app's own reply sentences, one letter for a short phrase and two for a longer one, and only when one
     * sentence is the closest: a tie is not a guess.
     */
    static String close(String t) {
        String best = "";
        int bestDist = 99;
        boolean split = false;
        for (int i = 0; i < PAIRS.length; i++) {
            String p = clean(PAIRS[i][0]);
            int d = dist(t, p);
            int allow = t.length() <= 8 ? 1 : 2;
            if (d == 0 || d > allow) continue;
            if (d < bestDist) { bestDist = d; best = PAIRS[i][1]; split = false; }
            // two sentences the same distance away are not a guess when they get the same answer: the table holds
            // «استنى» and «استني» side by side, and they are one answer, not two
            else if (d == bestDist && !PAIRS[i][1].equals(best)) split = true;
        }
        return split ? "" : best;
    }

    static String withoutFiller(String t) {
        String[] w = t.split(" ");
        StringBuilder b = new StringBuilder();
        int taken = 0;
        for (int i = 0; i < w.length; i++) {
            boolean filler = false;
            for (int k = 0; k < FILLER.length && taken == 0; k++) if (w[i].equals(FILLER[k])) filler = true;
            if (filler && taken == 0) { taken = 1; continue; }
            if (b.length() > 0) b.append(' ');
            b.append(w[i]);
        }
        return b.toString();
    }

    /**
     * How many letters apart two phrases are: one insertion, removal or swap is one.
     *
     * <p>It lives here rather than borrowing the app-name distance: that one reads a table, and a reply must not
     * depend on whether the app table happens to be loaded (found 26 December: the rule answered nothing in the
     * greeting test, where no table is loaded).
     */
    static int dist(String a, String b) {
        if (a == null) a = "";
        if (b == null) b = "";
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] swap = prev; prev = cur; cur = swap;
        }
        return prev[b.length()];
    }

    static String clean(String s) {
        String t = NameSlot.norm(Normalize.of(s)).trim();
        t = t.replaceAll("[\\p{Punct}؟،!.]", "").trim();
        return t.replaceAll("\\s+", " ");
    }
}
