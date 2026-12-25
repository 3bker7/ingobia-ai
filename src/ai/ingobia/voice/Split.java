package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * One sentence, two commands. «افتح واتساب وبعدين ابعت لمحمود» is split only where both halves are
 * commands the app already knows: a split that leaves half a sentence behind is not a split.
 */
public final class Split {

    /** The joiners he actually says, longest first so «وبعدين» is not read as «و». */
    private static final String[] JOINERS = {"وبعد كده", "وعقب كده", "وعقبها", "وبعدها", "وبعدين ما",
            "وبعدين", "وكمان", "بعد كده", "بعدها", "عقبها", "بعد ما", "بعدين", "ثم", "و"};

    /**
     * How one half is recognised as a command. The app passes a reader that asks the parser first and the
     * intent model second; a half nobody understands is not a half, and the sentence stays whole.
     */
    public interface Read {
        Command of(String part);
    }

    /** The parser alone, which is what every caller used before the model could read a half. */
    public static final Read PARSER = new Read() {
        public Command of(String part) {
            Command c = CommandParser.parse(part);
            return c == null || c.type == Command.UNKNOWN ? null : c;
        }
    };

    private Split() { }

    /** The parts of the sentence that are each a known command, or just the whole sentence. */
    public static List<String> parts(String said) { return parts(said, PARSER); }

    /** How deep the splitter may nest before it stops looking: a guard, not a feature. */
    private static final int MAX_DEPTH = 4;

    public static List<String> parts(String said, Read read) { return parts(said, read, 0); }


    /** The words that say «and then», which a second call opens with: «وبعدين على طارق». */
    private static final String[] SEQUENCERS = {"بعدين ", "بعد كده ", "بعد كدا ", "بعدها ", "بعده ", "تاني ", "تانى "};

    /** True when the sentence opens with a verb that reaches a person: a call, which a second half can inherit. */
    static boolean callsSomeone(String said) {
        String w = firstWord(said == null ? "" : said.trim());
        return w.equals("كلم") || w.equals("كلمي") || w.equals("رن") || w.equals("ارن") || w.equals("اتصل");
    }

    /** What is left after a leading sequencing word, or the sentence itself when there is none. */
    static String afterSequencer(String said) {
        String s = said == null ? "" : said.trim();
        for (int i = 0; i < SEQUENCERS.length; i++) {
            if (s.startsWith(SEQUENCERS[i])) return s.substring(SEQUENCERS[i].length()).trim();
        }
        return s;
    }

    private static List<String> parts(String said, Read read, int depth) {
        List<String> out = new ArrayList<String>();
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return out;
        if (depth >= MAX_DEPTH) { out.add(s); return out; }
        // «و» sticks to the next word («وانشر»), so it is tried on the letter itself
        for (int i = 1; i < s.length() - 1; i++) {
            if (s.charAt(i) != 'و') continue;
            if (s.charAt(i - 1) != ' ') continue;
            String left = s.substring(0, i).trim();
            String right = s.substring(i + 1).trim();
            // «واتساب» is a word, not «و» + «اتساب»: a waw that begins a word is a conjunction only when a
            // request verb follows it, which is how «واتساب واتصل على محمود» splits and «واتساب» stays whole
            if (!startsWithVerb(right)) {
                // «افتح واتساب وشات سمر» is two steps, not one app with a strange name (main's item 21, 19 December:
                // the repo simulation read it as OPEN_APP to «واتساب وشات سمر» and passed only by a partial match).
                // The second half names a place inside the app he just opened, so it inherits the verb: he said
                // «افتح» once and meant it twice. Only a place inside an app does this - «افتح واتساب والنت» stays
                // one sentence, because the internet is not a place inside WhatsApp.
                if (leftIsRequest(left, read) && opensSomething(left) && sectionWord(right)) {
                    out.add(left);
                    out.add(firstWord(left) + " " + right);
                    return out;
                }
                // «رن على محمود وبعدين على طارق» is two calls: the second half names the person and the verb was said
                // once, the same way «افتح واتساب وشات سمر» inherits «افتح». Only after a sequencing word, and only
                // when the inherited sentence is one the parser knows - otherwise the sentence stays whole (24 December)
                if (leftIsRequest(left, read) && callsSomeone(left)) {
                    String rest = afterSequencer(right);
                    if (rest.length() > 0 && rest.length() < right.length() && !startsWithVerb(rest)
                            && known(firstWord(left) + " " + rest, read)) {
                        out.addAll(parts(left, read, depth + 1));
                        out.add(firstWord(left) + " " + rest);
                        return out;
                    }
                }
                continue;
            }
            if (leftIsRequest(left, read) && (known(right, read) || startsWithVerb(right))) {
                out.addAll(parts(left, read, depth + 1));
                out.addAll(parts(right, read, depth + 1));
                return out;
            }
        }
        for (int j = 0; j < JOINERS.length; j++) {
            String joiner = JOINERS[j];
            // the joiner can open the sentence: «بعد ما تفتح الانستجرام دور على فطار» is two requests with the
            // first one introduced, and looking only for « بعد ما » in the middle missed all six of them
            if (s.startsWith(joiner + " ")) {
                String firstHalf = s.substring(joiner.length()).trim();
                for (int k = 0; k < firstHalf.length() - 1; k++) {
                    if (firstHalf.charAt(k) != ' ') continue;
                    String a = firstHalf.substring(0, k).trim();
                    String b = firstHalf.substring(k + 1).trim();
                    if (a.length() > 0 && b.length() > 0 && startsWithVerb(a) && (known(b, read) || startsWithVerb(b))) {
                        out.addAll(parts(a, read, depth + 1));
                        out.addAll(parts(b, read, depth + 1));
                        return out;
                    }
                }
            }
            int at = s.indexOf(" " + joiner + " ");
            while (at > 0) {
                String left = s.substring(0, at).trim();
                String right = s.substring(at + joiner.length() + 2).trim();
                if (leftIsRequest(left, read) && (known(right, read) || startsWithVerb(right))) {
                    out.addAll(parts(left, read, depth + 1));
                    out.addAll(parts(right, read, depth + 1));
                    return out;
                }
                at = s.indexOf(" " + joiner + " ", at + 1);
            }
        }
        out.add(s);
        return out;
    }


    /** The words that name a place inside an app: a chat, a profile, the notifications, the search. */
    private static final String[] INSIDE = {"شات", "محادثة", "محادثات", "بروفايل", "البروفايل", "جروبات", "الجروبات",
            "جروب", "اشعارات", "إشعارات", "الاشعارات", "الإشعارات", "بحث", "البحث", "حالة", "الحالة", "ستوري",
            "ستوريز", "ريلز", "كومنت", "كومنتات", "رسايل", "الرسايل", "مكالمات", "المكالمات", "اعدادات",
            "إعدادات", "الاعدادات", "الإعدادات", "قايمة", "القايمة"};

    /** True when the first word of this half is a place inside an app. */
    static boolean sectionWord(String half) {
        String first = firstWord(half);
        for (int i = 0; i < INSIDE.length; i++) if (INSIDE[i].equals(first)) return true;
        return false;
    }

    /** The first word of a half, which for the second half of «افتح واتساب وشات سمر» is the verb it inherits. */
    static String firstWord(String half) {
        String s = half == null ? "" : half.trim();
        int sp = s.indexOf(' ');
        return sp < 0 ? s : s.substring(0, sp);
    }

    /** True when this half opens something: the verb that can be inherited by a place inside an app. */
    static boolean opensSomething(String half) {
        String first = firstWord(half);
        return "افتح".equals(first) || "شغل".equals(first) || "خش".equals(first) || "ادخل".equals(first)
                || "تفتح".equals(first) || "تشغل".equals(first);
    }

    /** The joiners that only ever mean "and then": a sentence with one of these really is two requests. */
    private static final String[] STRONG = {"وبعدين", "وكمان", "وبعد كده", "وعقب كده", "وعقبها",
            "وبعدها", "وبعدين ما", "بعد كده", "بعدها", "عقبها", "ثم"};

    /** The verbs that can start the second half of a compound request, glued to the «و». */
    // the second half of a request can start with any verb the app answers to, not only the calling ones:
    // «شغل الكشاف واكتب ملاحظة» turned the torch on and dropped the note because «واكتب» was not on this list
    private static final String[] VERBS = {"افتح", "ابعت", "كلم", "اتصل", "قول", "شغل", "دور", "انشر",
            "وريني", "ابحث", "رن", "فكرني", "نبهني", "اقول", "اكلم", "اعمل",
            "اكتب", "سجل", "احسب", "حط", "خلي", "وطي", "اقفل", "طفي", "اطفي", "شوف", "ضيف", "صور", "ولع",
            "يفتح", "يبعت", "يكلم", "يتصل", "يقول", "يشغل", "يدور", "ينشر", "ينبه", "يحفظ",
            // the ت-form: «بعد ما تفتح فيسبوك لايت دور على سوبر ماركت» was left whole because «تفتح» was not a
            // verb this list knew (measured 17 December)
            "تفتح", "تبعت", "تكلم", "تتصل", "تقول", "تشغل", "تدور", "تنشر", "تنبه", "تحفظ",
            "بيفتح", "بيبعت", "بيكلم", "بيشغل", "بيدور", "بينبه", "بيحفظ",};

    /**
     * Whether this sentence looks like more than one request. Used only to decide whether a sentence that
     * could not be split must be refused whole: a sentence with «وبعدين» in it is two requests even when one
     * half is not understood, and running the half we did understand would be doing half of what he asked.
     */
    public static boolean compound(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return false;
        for (int i = 0; i < STRONG.length; i++) if (hasWord(s, STRONG[i])) return true;
        // «بعد ما» is only a second request when a request verb follows it: «بعد ما تفتح الانستجرام دور على
        // فطار» is two, and «ارن على طارق بعد ما أرجع» is one request with a time clause. Refusing the second
        // shape would be the app refusing a sentence it understood.
        int after = s.indexOf("بعد ما");
        if (after >= 0 && requestVerbIn(s.substring(after + 6))) return true;
        // the «و» that joins is the first letter of a word, and the verb after it begins that word: the test used to
        // be a substring anywhere, so «اورنج كاش» was refused as two requests - «اورن» holds «و» and «رن» - and the
        // app told him «الجملة دي فيها أكتر من طلب» for the name of an app he asked to open (measured 20 December).
        // A verb with the person's word attached («وقولها»، «وكلمها») is still a second request, so the verb begins
        // the rest of the word rather than being all of it.
        String[] w = s.split("\\s+");
        for (int i = 0; i < w.length; i++) {
            if (w[i].length() < 2 || w[i].charAt(0) != 'و') continue;
            if (appWord(w[i])) continue;   // «وضع»: a word the app uses, not a «و» + a verb
            String rest = w[i].substring(1);
            for (int k = 0; k < VERBS.length; k++) if (rest.startsWith(VERBS[k])) return true;
        }
        return false;
    }
    /**
     * True when a «و» after a space is followed by two or more words: a second clause, whether or not the
     * app can read it. «دور على قهوة وشاي» is one request; «كلم محمود وكلام ملوش معنى» is two, and answering
     * only the first would be doing half of what he asked. Only ever used to refuse, never to split.
     */
    /**
     * Two **requests** in one breath: a joining «و» and a command word after it.
     *
     * <p>The wider test refused «تسعه وتلاتين زايد واحد وستين» as two requests, because «وتلاتين» starts with «و» - a sum
     * that worked stopped working (the suite caught it, 18 December). A second request has a verb of its own; a number
     * does not.
     */
    /**
     * The sentence up to the first second request: «انشر بالتوفيق للجميع وشغل الانستجرام» is «انشر بالتوفيق للجميع».
     *
     * <p>It exists because a body is words and a second request is not part of them: the parser put «وشغل الانستجرام»
     * inside a WhatsApp status as its text (rows 69-73 of the phone corpus, 22 December), and a status that leaves the
     * phone cannot be taken back. A «و» that starts a word the app answers to ends the body; nothing else does.
     */
    public static String beforeSecond(String said) {
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return "";
        String[] w = s.split("\\s+");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length; i++) {
            // the first word counts too: «انشر في الحالة وشغل الانستجرام» leaves the body starting at «وشغل», and
            // that is a request joined to the words before it, not the first word of the status
            if (w[i].length() > 1 && w[i].charAt(0) == 'و' && CommandWords.is(w[i].substring(1))) break;
            if (b.length() > 0) b.append(' ');
            b.append(w[i]);
        }
        return b.toString().trim();
    }

    public static boolean secondRequest(String said) {
        if (!secondClause(said)) return false;
        String s = said == null ? "" : said.trim();
        for (int i = 1; i < s.length(); i++) {
            if (s.charAt(i) != 'و') continue;
            if (!Character.isWhitespace(s.charAt(i - 1))) continue;
            String rest = s.substring(i + 1).trim();
            if (rest.length() == 0) continue;
            String firstWord = rest.split("\\s+")[0];
            if (CommandWords.is(firstWord)) return true;
            // «وافتح» written joined: the «و» is part of the next word
            if (s.charAt(i) != ' ' && CommandWords.is(s.substring(i))) return true;
        }
        return false;
    }

    public static boolean secondClause(String said) {
        String s = said == null ? "" : said.trim();
        for (int i = 1; i < s.length(); i++) {
            if (s.charAt(i) != 'و') continue;
            if (!Character.isWhitespace(s.charAt(i - 1))) continue;
            // A WORD THE APP ITSELF USES IS NOT A JOINER (main, 25 December): «وضع» is in «وضع الطيران», so «اطفي وضع
            // عدم الازعاج» is one request, and «وضع وقت للنوم» is one too («وقت» is a word the app knows). The split
            // asks the word, not the letter, so no list of «words that contain a و» is needed - it falls out.
            String here = s.substring(i).split("\\s+")[0];
            if (appWord(here)) continue;
            // a «و» stuck to the next word is a joiner only when a request stands complete in front of it: a
            // preposition cannot end a request, so «ابحث عن ورشة قريبة» is one search and not two requests (measured
            // 16 December: reading the «و» in «ورشة» as a joiner refused the sentence and 18 rows said nothing)
            if (i + 1 < s.length() && !Character.isWhitespace(s.charAt(i + 1))) {
                String before = s.substring(0, i).trim();
                if (endsOpen(before)) continue;
                // a «و» glued to a number is part of the number: «اتنين وعشرين» is 22, not a second request. The
                // calculator's own table decides what a spoken number is, so the two cannot disagree
                String glued = s.substring(i + 1).split("\\s+")[0];
                if (Calc.isSpoken(glued)) continue;
                // a word that starts with «و» because that is how the app's name is said is not a joiner:
                // «ابعت واتس لنور» was refused whole as two requests, and the app said nothing (17 December)
                // the «و» itself is the first letter of that name, so the word to look up starts at i, not at i + 1
                String withWaw = s.substring(i).split("\\s+")[0];
                if (KnownApps.loaded() && (KnownApps.names(withWaw) || KnownApps.exact(withWaw)
                        || KnownApps.close(withWaw).length() > 0)) continue;
            }
            String rest = s.substring(i + 1).trim();
            if (rest.length() == 0) continue;
            int words = 0;
            boolean inWord = false;
            for (int j = 0; j < rest.length(); j++) {
                if (Character.isWhitespace(rest.charAt(j))) { inWord = false; continue; }
                if (!inWord) { words++; inWord = true; }
            }
            if (words >= 2) return true;
        }
        return false;
    }

    /** Whether this word is one the app itself uses: a placeholder («وقت»، «حاجة») or a word from its own phrases
     *  («وضع» from «وضع الطيران»). Such a word is never a joining «و». */
    static boolean appWord(String w) {
        if (Vague.isPlaceholder(w) || Utilities.names(w)) return true;
        // the people words too: «كلم ولدي كريم» holds «ولدي» («و» + «لدي»), «كلم محمود وانا في الشغل» holds «وانا»,
        // and «ابعت لمريم كل سنة وانتَ طيبة» holds «وانتَ» - three sentences that must stay one request. The app
        // knows those words as people, so it asks its own tables instead of a new list (main, 25 December: the split
        // asks the word, not the letter).
        return Addressed.kinship(w) || Addressed.person(w).length() > 0 || Roles.of(w).length() > 0;
    }

    /** The words a request cannot end on: what comes after them belongs to the same request. */
    static final String[] OPEN_END = {"عن", "على", "علي", "في", "من", "الى", "إلى", "مع", "عشان", "علشان",
        "لـ", "بـ", "و"};

    static boolean endsOpen(String before) {
        if (before.length() == 0) return true;
        String[] tok = before.split("\\s+");
        if (tok.length == 0) return true;
        String last = Cover.norm(tok[tok.length - 1]);
        for (int i = 0; i < OPEN_END.length; i++) {
            if (last.equals(Cover.norm(OPEN_END[i]))) return true;
        }
        return false;
    }

    /**
     * True when the joiner stands on its own: «ثم» is a joiner, «ثمن» is a price, and a sentence that
     * merely contains «ثمن» must not be refused as two requests.
     */
    private static boolean hasWord(String s, String word) {
        int at = s.indexOf(word);
        while (at >= 0) {
            int before = at - 1;
            int after = at + word.length();
            boolean left = before < 0 || !Character.isLetter(s.charAt(before));
            boolean right = after >= s.length() || !Character.isLetter(s.charAt(after));
            if (left && right) return true;
            at = s.indexOf(word, at + 1);
        }
        return false;
    }

    /** What he hears when a compound sentence could not be split: the whole thing, refused, in one line. */
    public static final String ONE_AT_A_TIME = "الجملة دي فيها أكتر من طلب، ومقدرتش أفصلها — قولهالي واحدة واحدة";

    /**
     * The refusal, naming the requests in his own words when it can name them.
     *
     * <p>«واحدة واحدة» alone tells him he was wrong and not what was understood: a man who said a simple sentence
     * and hears that thinks the app understood nothing. When the sentence really is two known requests, the
     * refusal says them back in his own words (owner, 19 December: «اطبع الطلبين نفسهم»). When it cannot name
     * them, it falls back to the plain refusal - a wrong name is worse than no name.
     */
    public static String oneAtATime(String said) { return oneAtATime(parts(said)); }

    /**
     * The same refusal, over the halves that were already read.
     *
     * <p>The condition that decides «this is two requests» reads the sentence with the app's reader (parser, then the
     * model), and the message read it again with the parser alone. The two disagree on exactly the sentences the model
     * was needed for: «اطفي وضع عدم الازعاج» was decided as two requests and then answered «مقدرتش أفصلها» - the app
     * said it found two and that it found none, in one breath (found 25 December, measuring the compound fallback).
     * One read, one message.
     */
    public static String oneAtATime(java.util.List<String> p) {
        if (p == null || p.size() < 2 || p.size() > 3) return ONE_AT_A_TIME;
        StringBuilder b = new StringBuilder(p.size() == 2 ? "ده طلبين: " : "ده تلات طلبات: ");
        for (int i = 0; i < p.size(); i++) {
            String one = p.get(i) == null ? "" : p.get(i).trim();
            if (one.length() == 0) return ONE_AT_A_TIME;
            if (i > 0) b.append(i == p.size() - 1 ? " و" : "، ");
            b.append('«').append(one).append('»');
        }
        b.append(" — أعملهم واحد واحد؟");
        return b.toString();
    }

    /** The verbs that can open the second half of a compound request, used only at a word-initial «و». */
    private static final String[] REQUEST_VERBS = {"افتح", "ابعت", "كلم", "اتصل", "قول", "شغل", "دور", "انشر",
            "وريني", "ابحث", "رن", "فكرني", "نبهني", "اقول", "اكلم", "اعمل", "ضيف", "اكتب", "سجل", "احسب",
            "علي", "وطي", "مؤقت", "هات", "نادي", "افتحلي", "شغللي", "ابعتلي", "قولي", "دورلي", "طفي",
            "يفتح", "يبعت", "يكلم", "يتصل", "يقول", "يشغل", "يدور", "ينشر", "ينبه", "يحفظ",
            // the ت-form: «بعد ما تفتح فيسبوك لايت دور على سوبر ماركت» was left whole because «تفتح» was not a
            // verb this list knew (measured 17 December)
            "تفتح", "تبعت", "تكلم", "تتصل", "تقول", "تشغل", "تدور", "تنشر", "تنبه", "تحفظ",
            "بيفتح", "بيبعت", "بيكلم", "بيشغل", "بيدور", "بينبه", "بيحفظ",};

    /** Whether any word in this text is one of the verbs a request starts with. */
    static boolean requestVerbIn(String text) {
        String[] w = text.trim().split("\\s+");
        for (int i = 0; i < w.length; i++) {
            for (int j = 0; j < REQUEST_VERBS.length; j++) {
                if (w[i].equals(REQUEST_VERBS[j])) return true;
            }
        }
        return false;
    }

    /**
     * Whether the first half is a request the app can act on. It used to be "the parser knows it", and the parser
     * does not know «صور نفسك» or «خلي الصوت واطي»: those are requests the app answers, and requiring the parser
     * meant «صور نفسك وابعت الصورة لمحمد» could not be split, so it was refused whole and never composed
     * (measured on the twenty composed requests, 15 December).
     */
    static boolean leftIsRequest(String text, Read read) {
        if (text == null || text.trim().length() == 0) return false;
        if (known(text, read)) return true;
        if (!startsWithVerb(text)) return false;
        return text.trim().split("\\s+").length >= 2;
    }

    static boolean startsWithVerb(String text) {
        if (text == null) return false;
        String t = text.trim();
        for (int i = 0; i < REQUEST_VERBS.length; i++) if (t.startsWith(REQUEST_VERBS[i])) return true;
        // THE APP'S OWN VOCABULARY, NOT A SECOND HAND LIST (found 25 December sweeping the compound axis): «حط» and
        // «ذكرني» are verbs the app answers to and were not in the list above, so «حط منبه ٧ الصبح وذكرني ادفع
        // الكهربا الساعة ٩» was read as one alarm and answered «المنبه الساعة كام؟» - a question about a time the
        // sentence had just said - while the same sentence with «نبهني» split properly into two requests.
        // the app's own order vocabulary, not every verb shape it can conjugate: «ادخل على صفحتي الشخصية» is a
        // place inside an app and a half the app cannot do alone, and SplitTest holds that sentence whole
        return CommandWords.is(firstWord(t));
    }

    private static boolean known(String text, Read read) {
        if (text.length() == 0) return false;
        if (read == null) return CommandParser.parse(text).type != Command.UNKNOWN;
        return read.of(text) != null;
    }
}
