package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * One corpus row and what the app did with it, read the same way on the phone and on the mirror.
 *
 * <p>Main's order, 22 December: the corpus number he has (1040 right, 35 asked, 56 the phone decides, 0 wrong) was
 * measured on the mirror, and a number from the mirror is a prediction, not evidence about the phone. So the same
 * 1178 rows are driven through the real {@code ListeningService} on an emulator, and the two tables are put side by
 * side. That comparison is only worth something if both sides speak the same language, which is what this class is:
 * the vocabulary of an answer - the intent names the corpus already uses, plus ASK, NOTHING, SAY, CANNOT, REFUSED,
 * NOWAKE, GATED - and the rule that turns one turn into a verdict.
 *
 * <p>Nothing here touches Android, so the suite runs it on a computer and the phone runs the same file. A second
 * copy of this rule on the device side would be a second truth, and the two would drift.
 */
public final class CorpusRun {

    private CorpusRun() { }

    /** What a turn did: ran something, asked him something, or did nothing at all. */
    public static final String DONE = "done";
    public static final String ASKED = "asked";
    public static final String NONE = "none";
    /** The turn never came back: a real finding, not a row to leave out. */
    public static final String TIMEOUT = "timeout";

    public static final String NOTHING = "NOTHING";
    public static final String ASK = "ASK";
    public static final String SAY = "SAY";
    public static final String CANNOT = "CANNOT";
    /** A combination of facts this reader has no rule for: the reader is wrong, not the row. Never a verdict. */
    public static final String READER_BROKEN = "READER_BROKEN";
    public static final String REFUSED = "REFUSED";
    public static final String REPEAT = "REPEAT";
    public static final String NOWAKE = "NOWAKE";
    public static final String GATED = "GATED";

    /** One row of the corpus: the kind of sentence it is, the intent it wants, and the words. */
    public static final class Row {
        public int index;
        public String kind = "";
        public String gold = "";
        public String sentence = "";
    }

    /**
     * The row at this line, or null when the line is a comment, blank, or too short to be a row. The index is the
     * line number in the file, so a resumed run and a first run agree on which row is which.
     */
    public static Row parse(int index, String line) {
        if (line == null) return null;
        String trimmed = line.trim();
        if (trimmed.length() == 0 || trimmed.startsWith("#")) return null;
        String[] f = line.split("\t");
        if (f.length < 3) return null;
        Row r = new Row();
        r.index = index;
        r.kind = f[0].trim();
        r.gold = f[1].trim();
        r.sentence = f[2].trim();
        if (r.sentence.length() == 0) return null;
        return r;
    }

    /**
     * The app's own name for what it decided, in the corpus's vocabulary. {@link Command#typeName()} and the corpus
     * were written apart: the same answer is OPEN_APP there and OPEN here, and a table that compared the two strings
     * directly would report a defect on every message and every app.
     */
    /**
     * The same, with the thing the command named: a capability is the phone's answer, and the app carries it as an
     * OPEN_APP whose target is the id. «معلش طفي الفلاش» decided OPEN_APP «TORCH_OFF» and what runs is the torch;
     * reading the type name alone called that a program launch and put two right rows in the wrong column (phone
     * corpus rows 173 and 174, 22 December). The mirror reads it the same way (ShippedPath: a handled capability
     * target is Capability.intent), so this is the phone's table speaking the language both sides already agreed on.
     */
    public static String intent(String typeName, String target) {
        String t = intent(typeName);
        if ("OPEN".equals(t) && target != null && target.length() > 0 && Capability.handles(target)) {
            String cap = Capability.intent(target);
            if (cap.length() > 0) return cap;
        }
        return t;
    }

    public static String intent(String typeName) {
        if (typeName == null) return "";
        String t = typeName.trim();
        if (t.length() == 0) return "";
        if (t.equals("OPEN_APP")) return "OPEN";
        if (t.equals("WA_MESSAGE")) return "SEND";
        if (t.equals("WA_STATUS")) return "STATUS";
        if (t.equals("SEARCH_IN")) return "SEARCH";
        if (t.equals("DIAL") || t.equals("LAST_CALL") || t.equals("MISSED_CALLS") || t.equals("CALLS_FROM")) return "CALL";
        if (t.equals("POST")) return "OPEN";
        // reading a note back out loud is the app answering, not writing one
        if (t.equals("NOTE_READ")) return SAY;
        return t;
    }

    /**
     * What the app decided, from the two facts a turn leaves: the command it committed to running (empty when it
     * never got that far) and the codes it wrote in its own safe log.
     *
     * <p>Order matters and is the order the app itself uses: a refusal out loud is never an action, a command that
     * ran is the answer whatever else was said around it, and a question the app asked on purpose (which day, which
     * person, which of two requests) is a designed answer rather than a miss.
     */
    public static String decided(String ran, List<String> codes) {
        return decided(ran, "", codes);
    }

    public static String decided(String ran, String target, List<String> codes) {
        boolean talk = false, cannot = false, repeat = false, refused = false, ask = false, noWake = false, gated = false;
        // a refusal said out loud executes nothing and answers him (24 December)
        boolean negation = false;
        // the turn said something out loud: the guard's own R/S facts carry it, and a spoken answer with no other code
        // is still an answer (row 24 «حط مؤقت» on the phone: MODEL · TIMER, R0S1, and the row read as NOTHING while
        // the app had asked «قوللي المدة» - 77 of the 80 rows called silence were that, 22 December)
        boolean saidOutLoud = false;
        String cmd = "";
        if (codes != null) {
            for (int i = 0; i < codes.size(); i++) {
                String c = codes.get(i);
                if (c == null) continue;
                String tag = tag(c);
                String val = value(c);
                if (tag.equals("ETHICS")) refused = true;
                // a guard that refuses out loud and executes nothing is a refusal, not the command the parser read:
                // «بعت طرد» is a money sentence, the app says so and sends nothing, and the row was written as SEND
                // because the decision fell back to the parser's CMD code (phone row 52 on 8.92, 22 December)
                else if (tag.equals("MONEY") && val.equals("GUARD")) refused = true;
                else if (tag.equals("CODE") && val.equals("GUARD")) refused = true;
                else if (tag.equals("TALK")) talk = true;
                // a refusal said out loud executes nothing and answers him: «مش افتح الواتس» is the app saying it
                // heard the no, not silence (24 December)
                else if (tag.equals("NEGATION")) negation = true;
                // a yes whose moment passed executes nothing and says why («الخطة دي بقت قديمة»), so the row is an
                // answer, not silence (rule 31, 24 December)
                else if (tag.equals("CONSENT")) negation = true;
                else if (tag.equals("CANNOT")) cannot = true;
                else if (tag.equals("REPEAT")) repeat = true;
                // the app's own «I asked him something» code: the not-understood path writes it every time it says
                // «مفهمتش» (ListeningService.notUnderstood). Missing it made 176 rows read as silence when the app had
                // answered - found while reading the first full chunk of the phone's own file, 22 December
                else if (tag.equals("ASK")) ask = true;
                // the route's own «ask him»: the app says Understanding.ASK out loud and writes PATH · ASK · nPCT.
                // 166 turns ended that way in run 50989185193 and every one of them read as silence, because the
                // line it says does not end with a question mark and no ASK code follows it (22 December)
                else if (tag.equals("PATH") && val.equals("ASK")) ask = true;
                else if (tag.equals("DYM") || tag.equals("TARGET") || tag.equals("TAKEAWAY") || tag.equals("SPLIT")
                        || tag.equals("SEND_BODY") || tag.equals("CALL_DAY")) ask = true;
                else if (tag.equals("RECIPIENT") && (val.equals("AMBIGUOUS") || val.equals("NOTFOUND"))) ask = true;
                else if (tag.equals("WA_STATUS") && val.equals("ASKED")) ask = true;
                // a request at a time to come: the app answers out loud (an offer of a reminder, or the plain
                // refusal) and runs nothing. The phone's rows 283-311 on 8.92 were that - LATER:? with
                // SILENT:KEPT_R0S1 - and every one of them was written as NOTHING because no code named the answer
                else if (tag.equals("LATER")) ask = true;
                else if (tag.equals("SILENT")) {
                    String facts = factsIn(c);
                    if (facts.contains("S1")) saidOutLoud = true;
                }
                else if (tag.equals("CMD")) cmd = val;
                else if (tag.equals("STAGE") && val.equals("NO_WAKE")) noWake = true;
                else if (tag.equals("STAGE") && val.startsWith("GATE_") && !val.equals("GATE_0")) gated = true;
            }
        }
        // WHAT RAN COMES FIRST: a guard code next to a real action is still an action, and reading the guard first
        // would write a send that happened as a refusal
        String r = intent(ran, target);
        if (r.length() > 0) return r;
        if (refused) return REFUSED;
        if (talk) return SAY;
        if (negation) return SAY;
        if (cannot) return CANNOT;
        if (repeat) return REPEAT;
        if (ask) return ASK;
        if (cmd.equals("REFUSED")) return REFUSED;
        // he heard an answer, so the turn is not a hole: this goes before the parser's CMD fallback, because the
        // parser's reading is what the app considered, not what it did or said
        String facts = factsOf(codes);
        if (facts.length() > 0) {
            String byFacts = answerOf(facts);
            if (byFacts.equals(READER_BROKEN)) return READER_BROKEN;  // loud: no rule for this combination
            if (byFacts.equals(SAY)) return SAY;
        }
        if (cmd.length() > 0 && !cmd.equals("UNKNOWN")) return intent(cmd, target);
        if (noWake) return NOWAKE;
        if (gated) return GATED;
        return NOTHING;
    }

    /**
     * The verdict, in three words. A command the app committed to running is {@code done} even when it also asked
     * him to confirm it - that is the same reading the mirror uses (a resolved time or a confirmation screen counts
     * as acting, a question instead of either does not).
     */
    /**
     * The verdict, read from the decision the row already carries.
     *
     * <p>One source, so the two columns cannot disagree. They did: the decision came from the codes and the verdict
     * from the service's own asked flag, so a turn where the app asked with PATH · ASK was written as silence - 22 of
     * the 26 silent rows in slice 51023655523 were questions the app had asked (22 December). A question, a refusal
     * out loud and «I cannot» are answers; nothing, a dropped wake and a gated turn are silence; anything else is done.
     */
    public static String verdictOf(String decided) {
        if (decided == null || decided.length() == 0) return NONE;
        if (decided.equals(ASK) || decided.equals(CANNOT) || decided.equals(REFUSED) || decided.equals(SAY)
                || decided.equals(REPEAT)) return ASKED;
        if (decided.equals(NOTHING) || decided.equals(NOWAKE) || decided.equals(GATED)) return NONE;
        return DONE;
    }

    public static String verdict(String ran, boolean asked) {
        if (intent(ran).length() > 0) return DONE;
        return asked ? ASKED : NONE;
    }

    /**
     * Whether the assistant's own answer was an action rather than a question. The mirror draws this line the same
     * way (see ShippedPath.acted): a note that says «كتبت», a sum with a result, and a read-back with words in it
     * are actions; «احسب إيه؟» and «قوللي الملاحظة نفسها» are questions.
     */
    public static boolean assistActs(int kind, String told) {
        return TurnMark.assistActs(kind, told);
    }

    static boolean assistActsOld(int kind, String told) {
        if (told == null) return false;
        String t = told.trim();
        if (t.length() == 0) return false;
        boolean question = t.endsWith("؟") || t.endsWith("?");
        if (kind == Assist.NOTE) return t.startsWith("كتبت");
        if (kind == Assist.NOTE_READ) return !question;
        if (kind == Assist.CALC) return !question && !t.equals(Calc.UNSURE);
        return false;
    }

    /** The corpus's own name for what the assistant decided to do, which is what the table compares. */
    public static String kind(int kind) {
        return TurnMark.kind(kind);
    }

    static String kindOld(int kind) {
        if (kind == Assist.CALC) return "CALC";
        if (kind == Assist.NOTE) return "NOTE";
        if (kind == Assist.NOTE_READ) return "NOTE_READ";
        if (kind == Assist.ALARM) return "ALARM";
        if (kind == Assist.TIMER) return "TIMER";
        if (kind == Assist.REMIND) return "REMIND";
        if (kind == Assist.CALENDAR) return "CALENDAR";
        return "";
    }

    /**
     * One line of the result file. Codes only: an index, the kind, the intent wanted, the intent the app decided,
     * the verdict, whether it asked, and how long the turn took. The sentence is not in it, and a test holds that:
     * a file that carries his words cannot be copied out of the phone by a workflow.
     */
    public static String line(Row r, String decided, String verdict, boolean asked, long ms) {
        if (r == null) return "";
        return r.index + "\t" + r.kind + "\t" + r.gold + "\t" + decided + "\t" + verdict + "\t"
                + (asked ? "1" : "0") + "\t" + ms + "\t" + codeField(codes());
    }

    /**
     * The turn's own codes, as the eighth field: what the verdict was read from, kept beside it so a judgement can be
     * re-read on a computer instead of costing another run of the phone. ASCII only, because the file leaves the phone.
     */
    public static String codeField(List<String> codes) {
        if (codes == null || codes.isEmpty()) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < codes.size(); i++) {
            String c = codes.get(i);
            if (c == null) continue;
            String tag = tag(c);
            String val = value(c);
            if (tag.length() == 0) continue;
            if (b.length() > 0) b.append('|');
            b.append(tag);
            if (val.length() > 0) b.append(':').append(val);
        }
        String out = b.toString();
        StringBuilder ascii = new StringBuilder();
        for (int i = 0; i < out.length(); i++) ascii.append(out.charAt(i) < 128 ? out.charAt(i) : '?');
        return ascii.toString();
    }

    /** True when nothing in the string needs an encoding to read it. The result file must pass this. */
    public static boolean ascii(String s) {
        if (s == null) return true;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) > 127) return false;
        }
        return true;
    }

    // ---- the turn in flight is TurnMark's: this class only reads it ----

    public static void reset() { TurnMark.reset(); }

    public static void keep(java.util.List<String> turnCodes, boolean turnAsked) { TurnMark.keep(turnCodes, turnAsked); }

    public static String ranType() { return TurnMark.ranType(); }

    /** The name the command carried, so a capability id is read as the capability and not as an app. */
    public static String ranTarget() { return TurnMark.ranTarget(); }

    public static boolean asked() { return TurnMark.asked(); }

    public static java.util.List<String> codes() { return TurnMark.codes(); }

    /** The tag of a safe-log line: the code before the first separator. */
    static String tag(String line) {
        if (line == null) return "";
        int at = line.indexOf('\u00b7');
        return (at < 0 ? line : line.substring(0, at)).trim();
    }

    /**
     * The four facts a turn can end with, and what each one means on its own.
     *
     * <p>MAIN, 22 December: the reader must have a rule for every combination of the facts, not only the ones it has
     * seen, and a combination with no rule is the reader's own failure - not an unknown row. A turn either ran
     * something or did not, and either said something or did not: four combinations, and every one has an answer here.
     *
     * <ul>
     *   <li>R1S1, R1S0 - something ran: what ran is the answer, spoken or not.</li>
     *   <li>R0S1 - nothing ran and he heard something: an answer out loud, which is what 77 of the 80 rows called
     *       silence on the phone actually were.</li>
     *   <li>R0S0 - nothing ran and nothing was said: silence, and the guard is supposed to have turned it into a
     *       question before the turn ended.</li>
     * </ul>
     *
     * @return the answer this combination gives on its own, or "" when what ran decides it, or READER_BROKEN when the
     *     combination has no rule - which is the reader's fault, never the row's
     */
    public static String answerOf(String facts) {
        // a turn that wrote no facts line has no combination to read: the other codes decide it
        if (facts == null || facts.length() == 0) return "";
        if (facts.equals("R1S1") || facts.equals("R1S0")) return "";
        if (facts.equals("R0S1")) return SAY;
        if (facts.equals("R0S0")) return NOTHING;
        return READER_BROKEN;
    }

    /** The four combinations, for the check that every one of them has an answer. */
    public static final String[] FACTS = {"R0S0", "R0S1", "R1S0", "R1S1"};

    /** The turn's own facts, read from the guard's line, or "" when the turn wrote none. */
    public static String factsOf(java.util.List<String> codes) {
        if (codes == null) return "";
        for (int i = 0; i < codes.size(); i++) {
            String c = codes.get(i);
            if (c == null || !tag(c).equals("SILENT")) continue;
            String facts = factsIn(c);
            if (facts.length() > 0) return facts;
        }
        return "";
    }

    /**
     * The turn's facts, in either shape the app has written them.
     *
     * <p>Since 8.93 the guard glues the two facts onto the status word («SILENT · KEPT_R0S1», one value)
     * because the result row keeps one value per code and R/S in a third field were dropped from the file. A reader
     * that only looked at a third field saw no facts at all in that shape, so a turn where the app spoke and ran
     * nothing fell through to the parser's own code and was written down as NOTHING. Five rows of the 900+ quarter
     * on 8.93 read that way while their own log line said R0S1 (22 December). tools/reread_facts is the same rule on
     * the measurement side.
     */
    static String factsIn(String line) {
        String facts = extra(line);
        if (facts.length() > 0) return facts;
        if (line == null) return "";
        String v = value(line);
        int cut = v.lastIndexOf('_');
        if (cut < 0) return "";
        String tail = v.substring(cut + 1).trim();
        return tail.matches("R[01]S[01]") ? tail : "";
    }

    /** The second fact of a safe-log line: «SILENT · KEPT · R0S1» keeps R and S here, not in the first. */
    static String extra(String line) {
        if (line == null) return "";
        int at = line.indexOf('·');
        if (at < 0) return "";
        String rest = line.substring(at + 1).trim();
        int next = rest.indexOf('·');
        if (next < 0) return "";
        String tail = rest.substring(next + 1).trim();
        int more = tail.indexOf('·');
        return (more < 0 ? tail : tail.substring(0, more)).trim();
    }

    /** The first fact of a safe-log line, which is what tells two lines with the same tag apart. */
    static String value(String line) {
        if (line == null) return "";
        int at = line.indexOf('\u00b7');
        if (at < 0) return "";
        String rest = line.substring(at + 1).trim();
        int next = rest.indexOf('\u00b7');
        return (next < 0 ? rest : rest.substring(0, next)).trim();
    }
}
