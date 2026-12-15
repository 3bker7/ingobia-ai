package ai.ingobia.voice;

import java.util.List;

/**
 * One turn of browsing: learn from the page that was read, choose the next step, and record what worked.
 *
 * <p>The order matters and it is the whole design. <b>Learn first</b>, from the page that is on the screen now,
 * because that is the only moment its words are in front of us; then choose, using what the store holds - including
 * what this very page just taught. <b>Record last</b>, and only after the step is proved to have done something:
 * a relation becomes confirmed when a step that used it actually worked on his phone, never because the app wanted
 * it to.
 *
 * <p>The pieces stay separate: {@link Links} holds counts, {@link Walker} ranks by them, {@link SafetyGate} decides
 * safety, {@link StepProof} decides whether anything happened. This class only puts them in the right order.
 */
public final class Browsing {

    private Browsing() { }

    /** What one turn produced: the step, or the sentence that stopped it, and what the page taught. */
    public static final class Turn {
        public final Walker.Out step;
        public final boolean learned;
        public final String said;
        /** Whether the choice was made on the words the control shares with the request, not on a relation. */
        public final boolean byWords;
        /** The goal's word and the page's word when the match was a shared root, empty otherwise. */
        public final String stemA;
        public final String stemB;
        Turn(Walker.Out step, boolean learned, String said, boolean byWords, String stemA, String stemB) {
            this.step = step;
            this.learned = learned;
            this.said = said == null ? "" : said;
            this.byWords = byWords;
            this.stemA = stemA == null ? "" : stemA;
            this.stemB = stemB == null ? "" : stemB;
        }
    }

    /**
     * One turn.
     *
     * @param title    the page's title, which is what it says it is about
     * @param headings its headings, which say the same thing more quietly
     * @param pageText the page's own words
     * @param nodes    the screen as {@link PageView} sees it
     * @param goal     what he asked for
     * @param pkg      the app in front
     * @param store    what the pages have taught so far; null means nothing was learned yet
     */
    public static Turn step(String title, List<String> headings, String pageText,
                            List<SafetyGate.Node> nodes, String goal, String pkg, LinkStore store) {
        boolean learned = false;
        if (store != null && pageText != null && pageText.trim().length() > 0) {
            learned = store.learn(title, headings, pageText);
        }
        Links links = store == null ? null : store.links();
        // the page's own self-link goes nowhere: on the real article, «اقرا عن الذكاء الاصطناعي» chose «الذكاء
        // الاصطناعي», which is the page it was standing on. A control whose words are the page's own title is the
        // page talking about itself, not a way forward.
        List<SafetyGate.Node> forward = withoutSelfLink(nodes, title);
        Walker.Out out = Walker.next(goal, forward, pkg, links);
        boolean byWords = out.go && out.step != null && out.step.plan != null
                && Walker.share(Walker.norm(goal), Walker.norm(out.step.plan.element)) > 0;
        String stemA = "", stemB = "";
        if (byWords && out.step != null && out.step.plan != null) {
            String have = Walker.norm(out.step.plan.element);
            String[] parts = Walker.norm(goal).split(" ");
            for (int i = 0; i < parts.length; i++) {
                String w = parts[i];
                if (w.length() < 3 || Walker.isInstruction(w)) continue;
                if (have.contains(w)) continue;              // the same word written the same way
                String st = Links.stem(w);
                if (st.length() >= 3 && have.contains(st)) { stemA = w; stemB = st; break; }
            }
            // the words travel on the Turn for the caller to log: this class is pure and has no device to log to
        }
        return new Turn(out, learned, out.said, byWords, stemA, stemB);
    }

    /** The first content word of a request, for the log only. */
    static String firstWord(String normalised) {
        if (normalised == null) return "";
        String[] p = normalised.split(" ");
        for (int i = 0; i < p.length; i++) if (p[i].length() >= 3) return p[i];
        return "";
    }

    /** The screen without the page's own self-link: the same page again is not a step forward. */
    static List<SafetyGate.Node> withoutSelfLink(List<SafetyGate.Node> nodes, String title) {
        List<SafetyGate.Node> out = new java.util.ArrayList<SafetyGate.Node>();
        if (nodes == null) return out;
        String page = Walker.norm(title);
        for (int i = 0; i < nodes.size(); i++) {
            SafetyGate.Node n = nodes.get(i);
            if (n == null) continue;
            if (page.length() > 0 && n.clickable && samePage(n.label, title)) continue;
            out.add(n);
        }
        return out;
    }

    /**
     * Whether a control's words are the page's own name.
     *
     * <p>The exact words are not enough: the computer run of 14 December chose «الذكاء الاصطناعي» while standing on
     * «ذكاء اصطناعي», and the extra «ال» was the whole difference - it pressed the page talking about itself, then
     * the walk stopped on the same page it was already on. So the comparison drops the article and compares stems,
     * which is the same rule the rest of the app uses for a word.
     */
    /**
     * Whether a control leads to a shelf rather than a page: a portal, a category, a special page, a talk page.
     *
     * <p>Level one is five pages about a subject, and the computer run reached «بوابة:تعلم الآلة» and
     * «تصنيف:بوابة تعلم الآلة» as its last two hops. Those are shelves, not articles: walking onto them is how a
     * walk looks like it went five deep while it learned nothing about the subject.
     */
    public static boolean isShelf(String label) {
        if (label == null) return false;
        // bidi marks sit in front of an Arabic link's words and are invisible: without stripping them «\u200fبوابة:»
        // does not start with «بوابة:» and the shelf walked straight through the rule
        String l = label.replaceAll("[\u200e\u200f\u061c\u202a-\u202e]", "").trim();
        String[] shelves = {"بوابة:", "تصنيف:", "خاص:", "ملحق:", "نقاش:", "مستخدم:", "قالب:", "ويكيبيديا:",
                "portal:", "category:", "special:", "talk:", "wikipedia:", "template:"};
        for (int i = 0; i < shelves.length; i++) {
            if (l.toLowerCase(java.util.Locale.ROOT).startsWith(shelves[i])) return true;
        }
        return false;
    }

    /**
     * Whether a control goes back to the front door rather than forward.
     *
     * <p>Measured 15 December: once the dead press was remembered, the walk picked «الرئيسية» instead and walked
     * backwards to the home page. Going home is not progress toward a subject, and it is not a page about it either.
     */
    public static boolean isHome(String label) {
        if (label == null) return false;
        String l = label.replaceAll("[\u200e\u200f\u061c\u202a-\u202e]", "").trim();
        String[] homes = {"الرئيسية", "الرئيسه", "الصفحة الرئيسية", "الصفحة الرئيسه", "الرئيسة", "home", "الصفحة الأولى"};
        for (int i = 0; i < homes.length; i++) {
            if (l.equalsIgnoreCase(homes[i])) return true;
        }
        return false;
    }

    static boolean samePage(String label, String title) {
        String a = Walker.norm(label);
        String b = Walker.norm(title);
        if (a.length() == 0 || b.length() == 0) return false;
        if (a.equals(b)) return true;
        String[] x = a.split(" ");
        String[] y = b.split(" ");
        if (x.length != y.length) return false;
        for (int i = 0; i < x.length; i++) {
            String p = x[i].startsWith("ال") && x[i].length() > 3 ? x[i].substring(2) : x[i];
            String q = y[i].startsWith("ال") && y[i].length() > 3 ? y[i].substring(2) : y[i];
            if (!p.equals(q) && !Links.stem(p).equals(Links.stem(q))) return false;
        }
        return true;
    }

    /**
     * What a run is worth, in one sentence.
     *
     * <p>A loop that runs and learns nothing is not a success, and it must not be reported as one: if the store
     * came out of the run with no relations at all, that is the sentence, whatever the run looked like from the
     * outside. A choice is reported with the count behind it, and a stop is reported with its own words.
     */
    public static String verdict(LinkStore store, String chosen, int count, String stoppedSaid) {
        return verdict(store, chosen, count, false, stoppedSaid);
    }

    public static String verdict(LinkStore store, String chosen, int count, boolean byWords, String stoppedSaid) {
        return verdict(store, chosen, count, byWords, "", "", stoppedSaid);
    }

    public static String verdict(LinkStore store, String chosen, int count, boolean byWords,
                                 String stemA, String stemB, String stoppedSaid) {
        if (store == null || store.links().size() == 0) {
            return "اللفة اشتغلت بس مافيش ولا علاقة اتعلمت — ده مش نجاح";
        }
        if (chosen == null || chosen.trim().length() == 0) {
            return stoppedSaid == null || stoppedSaid.trim().length() == 0
                    ? "وقفت ومش عارف أوصّل الطلب بحاجة على الشاشة" : stoppedSaid.trim();
        }
        if (byWords && stemA.length() > 0) {
            // the two words are the same word wearing different letters: said plainly, because «فهمت» cannot be
            // checked and this can
            return "اخترت «" + chosen + "» لأن «" + stemA + "» و«" + stemB + "» نفس الجذر — ده تشابه كلام، مش علاقة بعدد";
        }
        if (byWords) {
            // chosen because its own name carries a word of the request: that is a word match, and calling it a
            // relation with a count would claim evidence that was never used
            return "اخترت «" + chosen + "» لأن اسمه فيه كلمة من طلبي — ده تشابه كلام، مش علاقة بعدد";
        }
        if (count < Links.MIN) {
            return "شفت «" + chosen + "» في " + count + " صفحة بس — قليل أوي عشان أختاره، مش هدّعي إنه دليل";
        }
        return "اخترت «" + chosen + "» لأني شفتهم مع بعض في " + count + " صفحة";
    }

    /**
     * The step was executed: record whether it actually worked.
     *
     * <p>Only a proved step confirms the relation it was chosen on. An unproved one is not a failure of the app, it
     * is a relation that has not earned anything yet - and saying so is what keeps the store from turning into a
     * rumour mill.
     */
    public static boolean record(LinkStore store, String goal, String chosen, int proof, boolean onHisPhone) {
        if (store == null || chosen == null || chosen.trim().length() == 0) return false;
        if (proof != StepProof.PROVED) return false;
        // His rule from 11 December, applied here: an emulator's screens are not the screens he will meet, so a
        // success there is a suggestion like a page it read, not a confirmation. Only his own phone confirms.
        if (!onHisPhone) return false;
        return store.worked(goal, chosen);
    }
}
