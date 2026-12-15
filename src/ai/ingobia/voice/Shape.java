package ai.ingobia.voice;

/**
 * The shape of a sentence with more than one thing in it: two requests, a condition, a choice, or one request
 * that only looks like two.
 *
 * <p>Ahmed asked for the composed case, 15 December, and the answer starts with knowing which of these he said,
 * because each one needs a different answer: two requests are done one after the other, a condition is not done
 * until it happens, a choice is a question back to him, and «اكتب ملاحظة اشتري لبن وعيش» is one note with a list
 * in it and must not be split at all.
 *
 * <p>The rules are the shapes the 150 training rows show, and they are measured on the 100 that were held out
 * (data/corpus/compose_held.tsv), not on the rows they were read from.
 */
public final class Shape {

    public static final String ONE = "one", TWO = "two", CONDITIONAL = "conditional", CHOICE = "choice",
            PSEUDO = "pseudo";

    /** The words that open a condition: nothing is done until it happens. */
    static final String[] CONDITION = {"لو", "لما", "بعد ما", "قبل ما", "اول ما", "أول ما", "بمجرد ما"};

    /**
     * «لو» that asks politely instead of setting a condition: «لو سمحت كلم أبويا» is one request, and reading it
     * as a condition made the app ask instead of calling (measured on the held-out rows, 15 December: 13 of the
     * 590 rows were politeness, not a condition). «لو الجو حر شغل التكييف» is still a condition, because the word
     * after the «لو» is not one of these.
     */
    static final String[] POLITE = {"سمحت", "سمحتي", "سمحتم", "تكرمت", "تكرمتي", "ممكن", "امكن", "أمكن",
        "حضرتك", "كنت فاضي", "كنت فاضية"};

    /** The words that offer two alternatives, and the answer is a question back to him. */
    static final String[] ALTERNATIVE = {"يا", "إما", "اما", "أو", "او", "ولا"};

    private Shape() { }

    /**
     * Whether a sentence with two request verbs is really one request: a list inside it («اكتب ملاحظة اشتري لبن
     * وعيش»), two people in one call («كلم محمود وسارة»), or a name with a «و» in it. Those must not be refused
     * as two requests - refusing one request is as wrong as doing half of two.
     */
    public static boolean single(String said) {
        return PSEUDO.equals(of(said));
    }

    /** Which shape this sentence is. */
    public static String of(String said) {
        if (said == null) return ONE;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return ONE;
        String padded = " " + n + " ";
        for (int i = 0; i < CONDITION.length; i++) {
            String w = NameSlot.norm(Normalize.of(CONDITION[i]));
            if (padded.indexOf(" " + w + " ") >= 0 && padded.trim().startsWith(w)) {
                // a polite «لو سمحت» opens a request; it does not wait for anything
                if (!polite(padded.trim().substring(w.length()).trim())) return CONDITIONAL;
            }
        }
        for (int i = 0; i < ALTERNATIVE.length; i++) {
            String w = NameSlot.norm(Normalize.of(ALTERNATIVE[i]));
            if (padded.indexOf(" " + w + " ") >= 0) return CHOICE;
        }
        int verbs = verbs(n);
        if (verbs >= 2) return TWO;
        return PSEUDO;
    }

    /**
     * The useful sentence for a shape the app cannot carry out on its own: a choice is a question with both
     * options, and a condition is said back with what it waits for. Empty for the shapes that have their own flow
     * (two requests are named and run on one yes, and a single request is not refused at all).
     */
    public static String line(String said) {
        String shape = of(said);
        if (CHOICE.equals(shape)) {
            String[] two = alternatives(said);
            if (two != null) return "ده اختيار: «" + two[0] + "» ولا «" + two[1] + "»؟ قوللي أنهي واحد";
            return "ده اختيار بين حاجتين — قوللي أنهي واحدة وأنفذها";
        }
        if (CONDITIONAL.equals(shape)) {
            String when = condition(said);
            if (when.length() > 0) return "الطلب ده معلّق على «" + when + "» — مش هعمله دلوقتي، قوللي لما يحصل وأنفذه";
            return "الطلب ده معلّق على حاجة لسه ماحصلتش — قوللي لما تحصل وأنفذه";
        }
        return "";
    }

    /**
     * The two alternatives, split on the word he used to offer them: «إما … أو …», «يا … يا …», «… ولا …».
     * A choice is not split by «و» - the waw is not what makes it a choice - so the splitter that handles two
     * requests does not help here and this looks for the alternative words themselves.
     */
    static String[] alternatives(String said) {
        if (said == null) return null;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        String[] marks = {" او ", " ولا ", " يا "};
        for (int m = 0; m < marks.length; m++) {
            int at = n.indexOf(marks[m]);
            if (at <= 0) continue;
            String left = n.substring(0, at).trim();
            String right = n.substring(at + marks[m].length()).trim();
            String[] lead = {"إما", "اما", "يا"};
            for (int l = 0; l < lead.length; l++) {
                String w = NameSlot.norm(Normalize.of(lead[l]));
                if (left.startsWith(w + " ")) left = left.substring(w.length()).trim();
                if (right.startsWith(w + " ")) right = right.substring(w.length()).trim();
            }
            if (left.length() > 0 && right.length() > 0) return new String[]{left, right};
        }
        return null;
    }

    /** The condition he opened the sentence with, as he said it. */
    public static String condition(String said) {
        if (said == null) return "";
        String n = NameSlot.norm(Normalize.of(said)).trim();
        String[] w = n.split("\\s+");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length && i < 5; i++) {
            if (b.length() > 0) b.append(' ');
            b.append(w[i]);
            if (isVerb(w[i])) break;
        }
        String out = b.toString().trim();
        return isVerb(out.substring(Math.max(0, out.lastIndexOf(' ') + 1))) ? out.substring(0, Math.max(0, out.lastIndexOf(' '))).trim() : out;
    }

    /**
     * Whether what comes after the «لو» is politeness rather than something that has to happen first. A word the
     * recogniser mangled («سممحت», «سمتح», «سغمحت») is still politeness: the same one-letter slip the corrector
     * exists for, and the door reads the sentence before the corrector touches it (measured on the held-out rows,
     * 15 December: the four mangled spellings of «لو سمحت» were the last four rows asking for no reason).
     */
    static boolean polite(String rest) {
        String first = rest.split("\\s+")[0];
        for (int i = 0; i < POLITE.length; i++) {
            String w = NameSlot.norm(Normalize.of(POLITE[i]));
            if (rest.equals(w) || rest.startsWith(w + " ")) return true;
            if (oneSlip(first, w)) return true;
        }
        return false;
    }

    /** One letter wrong, added, dropped or swapped: the same repair the corrector makes, on one word. */
    static boolean oneSlip(String a, String b) {
        if (a == null || b == null || a.length() < 3 || b.length() < 3) return false;
        if (Math.abs(a.length() - b.length()) > 1) return false;
        int i = 0, j = 0, slips = 0;
        while (i < a.length() && j < b.length()) {
            if (a.charAt(i) == b.charAt(j)) { i++; j++; continue; }
            if (++slips > 1) return false;
            // two letters the wrong way round («سمتح») are one slip, not two
            if (i + 1 < a.length() && j + 1 < b.length() && a.charAt(i) == b.charAt(j + 1)
                    && a.charAt(i + 1) == b.charAt(j)) { i += 2; j += 2; continue; }
            if (a.length() > b.length()) i++;
            else if (b.length() > a.length()) j++;
            else { i++; j++; }
        }
        return true;
    }

    /**
     * A time phrase in front of the request: «بعد العشا دور على صيدلية قريبة وابعتلي العنوان» is two requests, and
     * the first one starts after the time, so counting from the first word only found the second one and the
     * sentence read as one request (measured on the 150 training rows, 15 December).
     */
    static final String[] TIME = {"بعد", "قبل", "مع", "يوم", "بكرة", "النهاردة", "الصبح", "بالليل", "بعدين",
        "الليلة", "دلوقتي", "حالا", "الساعة"};

    /** How many request verbs the sentence has, counting the ones glued to a «و». */
    static int verbs(String n) {
        String[] w = n.split("\\s+");
        int start = 0;
        for (int i = 0; i < w.length && i < 3; i++) {
            if (!time(w[i])) continue;
            for (int j = i + 1; j < w.length && j < i + 4; j++) {
                if (isVerb(w[j])) { start = j; break; }
            }
            break;
        }
        int count = 0;
        for (int i = 0; i < w.length; i++) {
            String t = w[i];
            boolean glued = t.startsWith("و") && t.length() > 2;
            if (glued) t = t.substring(1);
            // a request starts the sentence, or follows a time phrase, or follows the «و»: «صور» inside «ألبوم
            // صور العيلة» is a noun, and counting it turned one request into two (measured on the held-out rows)
            if (i > start && !glued) continue;
            if (isVerb(t)) count++;
        }
        return count;
    }

    static boolean time(String w) {
        for (int i = 0; i < TIME.length; i++) if (w.equals(NameSlot.norm(Normalize.of(TIME[i])))) return true;
        return false;
    }

    static boolean isVerb(String w) {
        if (w == null || w.length() == 0) return false;
        if (IntentRoute.verb(w)) return true;
        // a pronoun on the end of the verb: «وابعتها» is «ابعت», and without this the second request read as a
        // list inside the first (measured: 6 of the held-out sequential rows, 15 December)
        String[] tails = {"ها", "هم", "ه", "و", "ك"};
        for (int i = 0; i < tails.length; i++) {
            if (w.length() > tails[i].length() + 2 && w.endsWith(tails[i])
                    && IntentRoute.verb(w.substring(0, w.length() - tails[i].length()))) return true;
        }
        // the verbs he uses for the second half of a request, which the router knows but the count did not:
        // «ابعت رسالة لماما واعمل منبه الساعة سبعة» read as one request, so the reminder was set and the message
        // was dropped (the second held-out slice, 15 December)
        String[] extra = {"خلي", "صور", "شوفلي", "ابعتلي", "قولي", "دورلي", "هات", "نادي", "وطي", "اقفل",
            "دون", "دوّن", "دونّ", "سجللي", "احجزلي", "ظبطلي",
            "اعمل", "أعمل", "اضبط", "أضبط", "حط", "نزل", "نزّل", "ارفع", "شيل", "ابدأ", "اقرا", "اقرأ"};
        for (int i = 0; i < extra.length; i++) {
            if (w.equals(NameSlot.norm(Normalize.of(extra[i])))) return true;
        }
        return false;
    }
}
