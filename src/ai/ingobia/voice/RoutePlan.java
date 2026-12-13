package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A route through an app the app has never seen, as a model proposes it: for each step, what to tap, what
 * the screen must look like afterwards, and one sentence for him saying why.
 *
 * Three rules are built into the shape of this class rather than left to whoever calls it:
 *   - a step cannot exist without an expectation, so there is no way to run a step nobody can check;
 *   - a malformed plan does not exist at all: parse() returns null rather than a plan with a hole in it;
 *   - a plan is a proposal. It carries no method that writes anything, so a model's answer can never
 *     write a route state. Learning happens somewhere else, and only after a run whose every expectation
 *     was met.
 */
public final class RoutePlan {

    public static final int MAX_STEPS = 8;

    public static final class Step {
        public final String tapId;     // the view id tail to tap
        public final String tapRole;   // or the role to tap, when the app has no usable id
        public final String tapCell;   // and where it sits, "3,4"
        public final Expect expect;
        public final String why;       // his sentence: why this step exists
        /**
         * The control named the way the screen names it, for a step the phone plans itself: there is no view
         * id to carry, because the id is only known once the screen in front is read. A step has either a
         * target or a label, never both.
         */
        public final String label;
        Step(String tapId, String tapRole, String tapCell, Expect expect, String why) {
            this(tapId, tapRole, tapCell, expect, why, "");
        }
        Step(String label, Expect expect, String why) {
            this("", "", "", expect, why, label);
        }
        Step(String tapId, String tapRole, String tapCell, Expect expect, String why, String label) {
            this.label = label == null ? "" : label;
            this.tapId = tapId == null ? "" : tapId;
            this.tapRole = tapRole == null ? "" : tapRole;
            this.tapCell = tapCell == null ? "" : tapCell;
            this.expect = expect;
            this.why = why == null ? "" : why;
        }
        /** What to tap, in one line for the confirmation screen and the log. */
        public String target() {
            if (label.length() > 0) return label;
            if (tapId.length() > 0) return tapId;
            return tapRole + "@" + tapCell;
        }

        /** What kind of control this is, in his words, when there is no label to read. */
        public String kind() {
            if ("button".equals(tapRole)) return "زر";
            if ("field".equals(tapRole)) return "خانة كتابة";
            if ("text".equals(tapRole)) return "نص";
            if ("image".equals(tapRole)) return "أيقونة";
            if ("list".equals(tapRole)) return "قائمة";
            if ("switch".equals(tapRole)) return "مفتاح";
            if ("scroll".equals(tapRole)) return "شاشة";
            if ("group".equals(tapRole)) return "مساحة";
            return "";
        }

        /**
         * The target in words he can judge: the label the screen itself shows («خانة البحث»), or what it
         * is by kind when the control has no name («أيقونة بدون اسم»). A raw view id is never the answer
         * here: he cannot read it as meaning anything.
         */
        public String humanTarget(String label) {
            String l = label == null ? "" : label.trim();
            if (l.length() > 0) return l;
            String k = kind();
            return k.length() == 0 ? "حاجة بدون اسم على الشاشة" : k + " بدون اسم";
        }
    }

    public final String pkg;
    /**
     * The digest of the screen this plan was made for. It is how a success clears the failure counter of the
     * screen that actually failed, which is not the screen in front after the plan has run.
     */
    public String skelDigest = "";
    public final List<Step> steps = new ArrayList<Step>();
    /**
     * Where his ask ends, as a count of steps from one. Everything up to here is what he asked for;
     * anything after it is a prediction and is never run. A plan without this is refused: the boundary is
     * structure, not something a model may leave out.
     */
    public final int askEnd;

    private RoutePlan(String pkg, int askEnd) { this.pkg = pkg; this.askEnd = askEnd; }

    /** True when this step is inside the ask, which is the only part of a plan that ever runs. */
    public boolean withinAsk(int i) { return i >= 0 && i < askEnd; }

    /**
     * The one question after the ask is done: the next thing the model expects, offered and never done.
     * Empty when the ask was the whole plan.
     */
    public String nextOffer() {
        if (askEnd >= steps.size()) return "";
        return "تحب كمان " + steps.get(askEnd).why + "؟";
    }

    /** True when this is a real plan: a package, at least one step, and every step checkable. */
    public boolean usable() {
        return pkg.length() > 0 && !steps.isEmpty() && steps.size() <= MAX_STEPS;
    }

    /**
     * The plan a model sent, or null. Null is the answer for anything that could carry a hole: a step with
     * no expectation, a tap with neither an id nor a role and a cell, a sentence that is empty, a package
     * that is not one, or a field that asks the app to remember the route.
     */
    public static RoutePlan parse(String json) {
        Object o = Json.parse(json);
        if (o == null) return null;
        Map<String, Object> root = Json.obj(o);
        // a model's answer never writes a route state: a plan that asks to be remembered is refused
        String[] forbidden = {"learn", "remember", "save_route", "state", "trust", "auto_run"};
        for (int i = 0; i < forbidden.length; i++) {
            if (root.containsKey(forbidden[i])) return null;
        }
        String pkg = Json.str(o, "pkg", "").trim();
        if (!isPackage(pkg)) return null;
        // the boundary comes before the steps: a plan that does not say where the ask ends is not a plan
        Object endObj = root.get("ask_end");
        int askEnd = 0;
        if (endObj instanceof Number) askEnd = ((Number) endObj).intValue();
        else if (endObj instanceof String) {
            try { askEnd = Integer.parseInt(((String) endObj).trim()); } catch (Throwable ignored) { return null; }
        } else return null;
        RoutePlan p = new RoutePlan(pkg, askEnd);
        List<Object> arr = Json.arr(root.get("steps"));
        if (arr.isEmpty() || arr.size() > MAX_STEPS) return null;
        for (int i = 0; i < arr.size(); i++) {
            Object raw = arr.get(i);
            if (raw == null) return null;
            // a step carries exactly these keys and nothing else: anything extra is an instruction the
            // format does not have, and a plan is not the place for a model to invent one
            String[] allowed = {"tap_id", "tap_role", "tap_cell", "expect_id", "expect_role", "expect_gone", "why"};
            for (String k : Json.obj(raw).keySet()) {
                boolean known = false;
                for (int a = 0; a < allowed.length; a++) if (allowed[a].equals(k)) { known = true; break; }
                if (!known) return null;
            }
            String id = Json.str(raw, "tap_id", "").trim();
            String role = Json.str(raw, "tap_role", "").trim();
            String cell = Json.str(raw, "tap_cell", "").trim();
            String why = Json.str(raw, "why", "").trim();
            String mustId = Json.str(raw, "expect_id", "").trim();
            String mustRole = Json.str(raw, "expect_role", "").trim();
            String gone = Json.str(raw, "expect_gone", "").trim();
            if (id.length() == 0 && (role.length() == 0 || !isCell(cell))) return null;
            Expect e = Expect.of(mustId, mustRole, gone);
            // a role alone is on almost every screen, so a step that promises only a role is a step nobody
            // can check: it has to name an id that must be there, or an id that must be gone
            if (!e.usable() || !checkable(e)) return null;
            if (why.length() == 0 || why.length() > 120) return null;
            p.steps.add(new Step(id, role, cell, e, why));
        }
        if (askEnd < 1 || askEnd > p.steps.size()) return null;
        return p.usable() ? p : null;
    }

    /**
     * A plan the phone built itself, from a route it has already walked: every step names a control instead of a
     * view id, and the ask ends at the last step because there is nothing predicted past it.
     */
    public static RoutePlan local(String pkg, List<Step> steps) {
        if (!isPackage(pkg) || steps == null || steps.isEmpty() || steps.size() > MAX_STEPS) return null;
        RoutePlan p = new RoutePlan(pkg, steps.size());
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            if (s == null || s.label.length() == 0 || !s.expect.changed) return null;
            p.steps.add(s);
        }
        return p.usable() ? p : null;
    }

    /** The same plan as text, so it can be shown, stored for one confirmation, or read in the log. */
    public String encode() {
        StringBuilder sb = new StringBuilder("pkg=").append(pkg).append("\task=").append(askEnd);
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            sb.append('\n').append(i + 1).append('\t').append(s.tapId).append('\t').append(s.tapRole)
              .append('\t').append(s.tapCell).append('\t').append(s.expect.encode()).append('\t').append(s.why)
              .append('\t').append(s.label);
        }
        return sb.toString();
    }

    /**
     * The plan back from its own encoding, for the Intent that carries it to the confirmation screen. Null
     * when anything in the text is missing: the same rule as parse(), a plan with a hole does not exist.
     */
    public static RoutePlan decode(String encoded) {
        if (encoded == null || encoded.length() == 0) return null;
        String[] lines = encoded.split("\n");
        if (lines.length < 2) return null;
        if (!lines[0].startsWith("pkg=")) return null;
        String head = lines[0].substring(4).trim();
        String pkg = head;
        int askEnd = 0;
        int at = head.indexOf("\task=");
        if (at >= 0) {
            pkg = head.substring(0, at).trim();
            try { askEnd = Integer.parseInt(head.substring(at + 5).trim()); } catch (Throwable ignored) { return null; }
        }
        if (!isPackage(pkg) || askEnd < 1) return null;
        // a plan that carries more steps than the format allows is refused whole: cutting it silently
        // would run a plan he never saw the end of
        if (lines.length - 1 > MAX_STEPS) return null;
        RoutePlan p = new RoutePlan(pkg, askEnd);
        for (int i = 1; i < lines.length; i++) {
            String[] f = lines[i].split("\t", -1);
            if (f.length < 6) return null;
            String id = f[1].trim(), role = f[2].trim(), cell = f[3].trim(), exp = f[4].trim(), why = f[5].trim();
            String label = f.length > 6 ? f[6].trim() : "";
            Expect e = decodeExpect(exp);
            if (e == null || !e.usable() || !checkable(e)) return null;
            if (why.length() == 0 || why.length() > 120) return null;
            if (label.length() > 0) {
                // a step the phone resolves itself: no id to carry, and the only promise it can make is that
                // the tap moved the phone somewhere. A label with an id promise would be two answers to one
                // question, so it is refused whole.
                if (id.length() > 0 || role.length() > 0 || cell.length() > 0) return null;
                if (!e.changed || label.length() > 60) return null;
                p.steps.add(new Step(label, e, why));
                continue;
            }
            if (id.length() == 0 && (role.length() == 0 || !isCell(cell))) return null;
            p.steps.add(new Step(id, role, cell, e, why));
        }
        if (askEnd > p.steps.size()) return null;
        return p.usable() ? p : null;
    }

    /**
     * An expectation that can actually be missed: an id that must be there, one that must be gone, or - for a
     * step the phone plans itself - a screen that must not be the one the tap started on.
     */
    static boolean checkable(Expect e) {
        return e != null && (!e.ids.isEmpty() || e.absent.length() > 0 || e.changed);
    }

    /** "id=a,role=b,gone=c" back into an expectation, or null when a part is not one. */
    static Expect decodeExpect(String enc) {
        if (enc == null) return null;
        java.util.List<String> ids = new java.util.ArrayList<String>();
        java.util.List<String> roles = new java.util.ArrayList<String>();
        String gone = "";
        boolean was = false;
        String[] parts = enc.split(",");
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i].trim();
            if (part.length() == 0) continue;
            if (part.startsWith("id=")) ids.add(part.substring(3));
            else if (part.startsWith("role=")) roles.add(part.substring(5));
            else if (part.startsWith("gone=")) gone = part.substring(5);
            else if (part.equals("changed")) was = true;
            else return null;
        }
        return new Expect(ids, roles, gone, was);
    }

    /**
     * The lines the confirmation screen prints: his sentence for the step, and under it the target in words
     * he can read. The sentence is the model's words and is never the thing being approved on its own.
     */
    public String describeForScreen() { return describeForScreen(null); }

    /** Only the steps inside his ask: the confirmation is for what he said, not for the model's guess. */
    public int shown() { return Math.min(askEnd, steps.size()); }

    /**
     * The same, with the label each target shows on the screen in front (null or "" when it has none), so
     * the target can be named in his words instead of by its view id.
     */
    public String describeForScreen(String[] labels) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < shown(); i++) {
            Step s = steps.get(i);
            if (i > 0) sb.append("\n");
            String label = labels != null && i < labels.length ? labels[i] : "";
            sb.append(Calc.toArabicDigits(String.valueOf(i + 1))).append(") ").append(s.why);
            sb.append("\n").append("هيدوس على: «").append(s.humanTarget(label)).append("»");
        }
        return sb.toString();
    }

    /**
     * The same for the screen itself: the label first and readable, the technical id under it and smaller,
     * so it is there for anyone who wants it and out of the way of the man reading it.
     */
    public String describeForScreenHtml(String[] labels) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < shown(); i++) {
            Step s = steps.get(i);
            if (i > 0) sb.append("<br><br>");
            String label = labels != null && i < labels.length ? labels[i] : "";
            sb.append(Calc.toArabicDigits(String.valueOf(i + 1))).append(") ").append(escape(s.why));
            sb.append("<br>").append("هيدوس على: «<b>").append(escape(s.humanTarget(label))).append("</b>»");
            sb.append("<br><small>(").append(escape(s.target())).append(")</small>");
        }
        return sb.toString();
    }

    /** The words that carry no meaning of their own in a sentence about pressing something. */
    static final String[] EMPTY_WORDS = {"هفتح", "هكتب", "هيدوس", "دوس", "اضغط", "هضغط", "على", "في", "من",
            "الى", "عن", "ان", "هو", "هي", "اللي", "ال", "ثم", "بعد", "بعدين", "وبعد", "او", "و"};

    /**
     * Whether a step's own sentence and the label of the control it will press have a word in common.
     *
     * This is deliberately dumb: no meaning, no synonyms, no model. It is here because the sentence is the
     * model's words and the label is his screen's, and nothing else compared them: a plan that says «هفتح
     * البحث» while it presses «إرسال» reads as one thing and does another. A plain overlap can only ever
     * refuse a step, never allow one it would have refused before, so a wrong refusal costs him a retry and
     * a wrong press costs him his trust.
     */
    public static boolean agrees(String why, String label) {
        String[] l = tokens(label);
        if (l.length == 0) return true;                    // nothing to compare: the caller shows the kind
        String[] w = tokens(why);
        if (w.length == 0) return true;                    // his sentence named no control at all
        for (int i = 0; i < w.length; i++) {
            for (int j = 0; j < l.length; j++) {
                if (w[i].equals(l[j])) return true;
                // a label is often one word inside a longer sentence word, or the other way round
                if (w[i].length() >= 4 && (l[j].indexOf(w[i]) >= 0 || w[i].indexOf(l[j]) >= 0)) return true;
            }
        }
        return false;
    }

    /** The words of a line that could name something, normalised the way the rest of the app compares. */
    static String[] tokens(String s) {
        if (s == null) return new String[0];
        String n = NameSlot.norm(Normalize.of(s)).toLowerCase(java.util.Locale.ROOT);
        String[] parts = n.split("[^\\p{L}\\p{N}]+");
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.length() < 2) continue;
            boolean empty = false;
            for (int j = 0; j < EMPTY_WORDS.length; j++) {
                if (p.equals(NameSlot.norm(Normalize.of(EMPTY_WORDS[j])).toLowerCase(java.util.Locale.ROOT))) empty = true;
            }
            if (!empty) out.add(p);
        }
        return out.toArray(new String[0]);
    }

    /** The first step whose sentence and target share no word, or -1. */
    public int disagreement(String[] labels) {
        for (int i = 0; i < steps.size(); i++) {
            String label = labels != null && i < labels.length ? labels[i] : "";
            if (!agrees(steps.get(i).why, label)) return i;
        }
        return -1;
    }

    /** What he is told when a step's sentence and its target do not match. */
    public static String mismatchSaid(int step) {
        return "الخطوة " + Calc.toArabicDigits(String.valueOf(step + 1))
                + ": الجملة اللي فيها مش زي الزرار اللي هيدوس عليه — مش هنفذ حاجة";
    }

    /** Enough for a sentence a model wrote: no markup of its own reaches the screen. */
    static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** The lines he reads before anything runs: what will be tapped, and what must appear after it. */
    public String describe() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            if (i > 0) sb.append('\n');
            sb.append(Calc.toArabicDigits(String.valueOf(i + 1))).append(") ").append(s.why);
        }
        return sb.toString();
    }

    static boolean isPackage(String p) {
        if (p == null || p.length() < 3 || p.length() > 120) return false;
        if (p.indexOf('.') < 0) return false;
        for (int i = 0; i < p.length(); i++) {
            char ch = p.charAt(i);
            boolean ok = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9')
                    || ch == '.' || ch == '_';
            if (!ok) return false;
        }
        return true;
    }

    static boolean isCell(String cell) {
        if (cell == null) return false;
        String[] p = cell.split(",");
        if (p.length != 2) return false;
        try {
            int x = Integer.parseInt(p[0].trim());
            int y = Integer.parseInt(p[1].trim());
            return x >= 0 && x < Skel.COLS && y >= 0 && y < Skel.ROWS;
        } catch (Throwable t) {
            return false;
        }
    }
}
