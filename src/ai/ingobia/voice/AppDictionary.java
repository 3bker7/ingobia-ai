package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The app dictionary and the one order a spoken app name is resolved in. Every app carries its Arabic,
 * Latin and franco names plus the names people actually say, and «لايت» is its own key so a base app
 * can never answer for its lite version or the other way round.
 *
 * The order is explicit and stops at the first hit:
 *   exact name or alias  -> open
 *   partial name, one candidate -> open
 *   search what is installed, one candidate -> open, more -> at most three to pick from
 *   nothing -> «مش لاقي تطبيق بالاسم ده»
 * Never a long list of every app. Plain Java, tested off the device.
 */
public final class AppDictionary {

    public static final int NONE = 0;
    public static final int OPEN = 1;
    public static final int CHOOSE = 2;
    public static final int MAX_CHOICES = 3;

    public static final class App {
        public final String key;
        public final String ar;
        public final String latin;
        public final String franco;
        public final List<String> aliases;
        public final boolean lite;
        final List<String> forms;
        App(String key, String ar, String latin, String franco, List<String> aliases, boolean lite, List<String> forms) {
            this.key = key; this.ar = ar; this.latin = latin; this.franco = franco;
            this.aliases = aliases; this.lite = lite; this.forms = forms;
        }
        public String label() { return ar != null && ar.length() > 0 ? ar : latin; }
    }

    /** One app as it is actually on the phone. */
    public static final class Installed {
        public final String label;
        public final String pkg;
        public Installed(String label, String pkg) { this.label = label; this.pkg = pkg; }
    }

    public static final class Answer {
        public final int kind;
        /** Package name or a built-in token (__CAMERA__ …) to open; "" when nothing may open. */
        public final String key;
        public final String label;
        public final List<Installed> choices;
        /** The Diagnostics line: what he said, what it was taken to mean, the nearest candidates, the choice. */
        public final String line;
        Answer(int kind, String key, String label, List<Installed> choices, String line) {
            this.kind = kind; this.key = key; this.label = label; this.choices = choices; this.line = line;
        }
        public boolean opens() { return kind == OPEN && key != null && key.length() > 0; }
    }

    private final List<App> apps = new ArrayList<App>();
    private final Pronounce pronounce;

    private AppDictionary(Pronounce p) { pronounce = p; }

    /** Reads assets/apps.json. A broken file gives an empty dictionary, never an exception. */
    public static AppDictionary load(String appsJson, Pronounce p) {
        AppDictionary d = new AppDictionary(p == null ? Pronounce.load(null) : p);
        Object root = Json.parse(appsJson);
        List<Object> list = Json.arr(Json.obj(root).get("apps"));
        for (int i = 0; i < list.size(); i++) {
            Object o = list.get(i);
            String key = Json.str(o, "key", "");
            String ar = Json.str(o, "ar", "");
            String latin = Json.str(o, "latin", "");
            String franco = Json.str(o, "franco", "");
            boolean lite = Json.bool(o, "lite", false);
            List<String> aliases = new ArrayList<String>();
            List<Object> al = Json.arr(Json.obj(o).get("aliases"));
            for (int j = 0; j < al.size(); j++) if (al.get(j) instanceof String) aliases.add((String) al.get(j));
            if (ar.length() == 0 && latin.length() == 0) continue;
            List<String> forms = new ArrayList<String>();
            d.addForm(forms, ar);
            d.addForm(forms, latin);
            d.addForm(forms, franco);
            for (int j = 0; j < aliases.size(); j++) d.addForm(forms, aliases.get(j));
            d.apps.add(new App(key, ar, latin, franco, aliases, lite, forms));
        }
        return d;
    }

    private void addForm(List<String> forms, String raw) {
        String f = pronounce.fold(raw);
        if (f.length() > 0 && !forms.contains(f)) forms.add(f);
    }

    public List<App> apps() { return apps; }

    public int size() { return apps.size(); }

    /**
     * The ladder. `learned` maps an already-folded name the owner once picked to a package, so a name
     * that was learned wins over everything else.
     */
    public Answer match(String said, List<Installed> installed, Map<String, String> learned) {
        String heard = said == null ? "" : said.trim();
        String folded = pronounce.fold(heard);
        if (folded.length() == 0) return answer(NONE, "", "", null, heard, folded, "مفيش اسم");
        String afterVerb = pronounce.rest(folded);       // «افتح واتساب» is about واتساب
        if (afterVerb.length() > 0 && !afterVerb.equals(folded)) folded = afterVerb;
        String canon = pronounce.appName(folded);
        String[] q = canon.split(" ");
        boolean liteAsked = hasLite(q);

        if (learned != null) {
            String known = learned.get(canon);
            if (known == null) known = learned.get(folded);
            if (known != null && known.length() > 0) {
                return answer(OPEN, known, labelOf(known), null, heard, canon, "اسم متعلم");
            }
        }

        List<Installed> onPhone = installed == null ? new ArrayList<Installed>() : installed;

        // 1) exact name or alias
        List<App> exact = new ArrayList<App>();
        for (int i = 0; i < apps.size(); i++) {
            App a = apps.get(i);
            if (!eligible(a, liteAsked)) continue;
            for (int j = 0; j < a.forms.size(); j++) {
                if (exactly(q, a.forms.get(j).split(" "))) { exact.add(a); break; }
            }
        }
        if (exact.size() == 1) {
            List<Installed> every = allFor(exact.get(0), onPhone);
            if (every.size() > 1) return answer(CHOOSE, "", "", trim(every), heard, canon, "أكتر من برنامج بنفس الاسم");
            String key = every.size() == 1 ? every.get(0).pkg : keyFor(exact.get(0), onPhone);
            if (key.length() > 0) return answer(OPEN, key, exact.get(0).label(), null, heard, canon, "مطابقة تامة");
            // we know the name but not the package, and it is not on this phone under that name:
            // the installed search below gets its turn instead of saying no here
        }
        if (exact.size() > 1) {
            List<Installed> choices = choicesFor(exact, onPhone);
            if (choices.size() == 1) return answer(OPEN, choices.get(0).pkg, choices.get(0).label, null, heard, canon, "مطابقة تامة");
            if (choices.size() > 1) return answer(CHOOSE, "", "", trim(choices), heard, canon, "أكتر من برنامج بنفس الاسم");
            // nothing to open by package: keep going, the installed search may still know it
        }

        // 2) partial name, one candidate
        List<App> best = new ArrayList<App>();
        int bestScore = 0;
        for (int i = 0; i < apps.size(); i++) {
            App a = apps.get(i);
            if (!eligible(a, liteAsked)) continue;
            int score = 0;
            // the lite marker is stripped on both sides here too, so «انستجرام لايت» cannot win on «لايت»
            for (int j = 0; j < a.forms.size(); j++) {
                score = Math.max(score, run(withoutLite(q), withoutLite(a.forms.get(j).split(" "))));
            }
            if (score > bestScore) { bestScore = score; best.clear(); best.add(a); }
            else if (score == bestScore && score > 0) best.add(a);
        }
        if (bestScore > 0) {
            if (best.size() == 1) {
                List<Installed> every = allFor(best.get(0), onPhone);
                if (every.size() > 1) return answer(CHOOSE, "", "", trim(every), heard, canon, "أكتر من برنامج قريب");
                String key = every.size() == 1 ? every.get(0).pkg : keyFor(best.get(0), onPhone);
                if (key.length() > 0) return answer(OPEN, key, best.get(0).label(), null, heard, canon, "مطابقة جزئية");
            }
            List<Installed> choices = choicesFor(best, onPhone);
            if (choices.size() == 1) return answer(OPEN, choices.get(0).pkg, choices.get(0).label, null, heard, canon, "مطابقة جزئية");
            if (choices.size() > 1) return answer(CHOOSE, "", "", trim(choices), heard, canon, "أكتر من برنامج قريب");
        }

        // 3) what is actually installed, by its own label
        List<Installed> byLabel = new ArrayList<Installed>();
        int labelScore = 0;
        for (int i = 0; i < onPhone.size(); i++) {
            Installed in = onPhone.get(i);
            if (in.pkg == null || in.pkg.length() == 0) continue;
            String label = pronounce.fold(in.label);
            if (label.length() == 0) continue;
            boolean labelLite = hasLite(label.split(" "));
            if (labelLite != liteAsked) continue;
            String[] t = label.split(" ");
            // «لايت» names a build, not an app: «انستجرام لايت» must not match «فيسبوك لايت» because the
            // only word they share is the one that means "lite"
            int score = exactly(q, t) ? 100 : run(withoutLite(q), withoutLite(t));
            if (score > labelScore) { labelScore = score; byLabel.clear(); byLabel.add(in); }
            else if (score == labelScore && score > 0) byLabel.add(in);
        }
        if (byLabel.size() == 1) return answer(OPEN, byLabel.get(0).pkg, byLabel.get(0).label, null, heard, canon, "من المتسطب");
        if (byLabel.size() > 1) return answer(CHOOSE, "", "", trim(byLabel), heard, canon, "أكتر من برنامج متسطب");

        // 3b) one letter of tolerance against the labels actually installed: «فاسبوك» is «فيسبوك» heard
        // with a letter missing, and the engine will do that constantly
        List<Installed> near = new ArrayList<Installed>();
        for (int i = 0; i < onPhone.size(); i++) {
            Installed in = onPhone.get(i);
            if (in.pkg == null || in.pkg.length() == 0) continue;
            String label = pronounce.fold(in.label);
            if (label.length() == 0) continue;
            if (hasLite(label.split(" ")) != liteAsked) continue;
            if (oneWordApart(withoutLite(q), withoutLite(label.split(" ")))) near.add(in);
        }
        if (near.size() == 1) return answer(OPEN, near.get(0).pkg, near.get(0).label, null, heard, canon, "قريب من الاسم المتسطب");
        if (near.size() > 1) return answer(CHOOSE, "", "", trim(near), heard, canon, "أكتر من برنامج قريب من الاسم");

        // 4) nothing
        return answer(NONE, "", "", null, heard, canon, "مفيش برنامج بالاسم ده");
    }

    /** The words of a name with the lite marker taken out, so only the app's own name is compared. */
    static String[] withoutLite(String[] tokens) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < tokens.length; i++) {
            if ("لايه".equals(tokens[i]) || "لايت".equals(tokens[i]) || "lite".equals(tokens[i])) continue;
            out.add(tokens[i]);
        }
        return out.toArray(new String[out.size()]);
    }

    /**
     * Whether the query and the label are one letter apart on the word that names the app. Only whole
     * words are compared, and only one edit: «فاسبوك» is «فيسبوك», «فيس» is not «تيك».
     */
    static boolean oneWordApart(String[] q, String[] label) {
        for (int i = 0; i < q.length; i++) {
            for (int j = 0; j < label.length; j++) {
                if (q[i].length() < 4 || label[j].length() < 4) continue;
                if (Repair.oneEdit(bare(q[i]), bare(label[j]))) return true;
            }
        }
        return false;
    }

    /** «لايت» asked for the lite build only, and a plain name never means the lite build. */
    private static boolean eligible(App a, boolean liteAsked) { return a.lite == liteAsked; }

    private static boolean hasLite(String[] tokens) {
        for (int i = 0; i < tokens.length; i++) {
            if ("لايه".equals(tokens[i]) || "لايت".equals(tokens[i]) || "lite".equals(tokens[i])) return true;
        }
        return false;
    }

    private String keyFor(App a, List<Installed> onPhone) {
        if (a.key.startsWith("__")) return a.key;
        for (int i = 0; i < onPhone.size(); i++) if (a.key.length() > 0 && a.key.equals(onPhone.get(i).pkg)) return a.key;
        // the package we know is not on this phone, or we never knew it: find the app by its own label
        for (int i = 0; i < onPhone.size(); i++) {
            String label = pronounce.fold(onPhone.get(i).label);
            if (label.length() == 0) continue;
            for (int j = 0; j < a.forms.size(); j++) {
                if (exactly(a.forms.get(j).split(" "), label.split(" "))) return onPhone.get(i).pkg;
            }
        }
        // The package we know is not on this phone under a name we can match. The answer still names it,
        // because the dictionary knows what «زوم» means; whether it may actually open is decided where the
        // app is launched, against the packages really installed. That check is the one that matters: a
        // dictionary that refuses to recognise an app because a test phone lacks it is a worse trade.
        return a.key;
    }

    /**
     * Every installed app this dictionary entry could mean: its own package if it is there, and any other
     * installed app whose label is one of its names. Two apps with the same name are two choices, not the
     * first one silently.
     */
    private List<Installed> allFor(App a, List<Installed> onPhone) {
        List<Installed> out = new ArrayList<Installed>();
        if (a.key.startsWith("__")) { out.add(new Installed(a.label(), a.key)); return out; }
        for (int i = 0; i < onPhone.size(); i++) {
            Installed in = onPhone.get(i);
            if (in.pkg == null || in.pkg.length() == 0) continue;
            boolean hit = a.key.length() > 0 && a.key.equals(in.pkg);
            if (!hit) {
                String label = pronounce.fold(in.label);
                for (int j = 0; !hit && j < a.forms.size(); j++) {
                    if (label.length() > 0 && exactly(a.forms.get(j).split(" "), label.split(" "))) hit = true;
                }
            }
            if (hit) out.add(new Installed(in.label == null ? a.label() : in.label, in.pkg));
        }
        return out;
    }

    private List<Installed> choicesFor(List<App> list, List<Installed> onPhone) {
        List<Installed> out = new ArrayList<Installed>();
        for (int i = 0; i < list.size(); i++) {
            String key = keyFor(list.get(i), onPhone);
            if (key.length() == 0) continue;
            out.add(new Installed(list.get(i).label(), key));
        }
        return out;
    }

    private String labelOf(String key) {
        for (int i = 0; i < apps.size(); i++) if (apps.get(i).key.equals(key)) return apps.get(i).label();
        return key;
    }

    private static List<Installed> trim(List<Installed> in) {
        List<Installed> out = new ArrayList<Installed>();
        for (int i = 0; i < in.size() && out.size() < MAX_CHOICES; i++) out.add(in.get(i));
        return out;
    }

    private Answer answer(int kind, String key, String label, List<Installed> choices, String heard, String canon, String why) {
        StringBuilder sb = new StringBuilder();
        sb.append("سمعت «").append(heard).append('»');
        String shown = label != null && label.length() > 0 ? label : canon;
        if (label != null && label.length() > 0 && !pronounce.fold(label).equals(pronounce.fold(heard))) {
            sb.append(" · فهمت «").append(shown).append('»');
        } else if (label == null && !canon.equals(pronounce.fold(heard))) {
            sb.append(" · فهمت «").append(canon).append('»');
        }
        sb.append(" · ").append(why);
        if (kind == OPEN) sb.append(" · «").append(label == null ? key : label).append("» (").append(key).append(')');
        if (kind == CHOOSE && choices != null) {
            sb.append(" · مرشحين:");
            for (int i = 0; i < choices.size(); i++) sb.append(' ').append(choices.get(i).label);
        }
        return new Answer(kind, key == null ? "" : key, label == null ? "" : label, choices, sb.toString());
    }

    // ---- token matching: whole words only, «فيس» may stand for «فيسبوك», «لايت» never hides in a base name

    private static boolean exactly(String[] a, String[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (!bare(a[i]).equals(bare(b[i]))) return false;
        return true;
    }

    /** The longest run of query words that appear together in the name. */
    static int run(String[] q, String[] form) {
        int best = 0;
        for (int i = 0; i < q.length; i++) {
            for (int j = 0; j < form.length; j++) {
                int k = 0;
                while (i + k < q.length && j + k < form.length && tok(q[i + k], form[j + k], q.length)) k++;
                if (k > best) best = k;
            }
        }
        return best;
    }

    /** How many of the said words a name covers, which is what decides between two near names. */
    static int score(String[] q, String[] form) {
        int covered = 0;
        for (int i = 0; i < q.length; i++) {
            for (int j = 0; j < form.length; j++) {
                if (tok(q[i], form[j], q.length)) { covered++; break; }
            }
        }
        return covered * 10 + run(q, form);
    }

    /**
     * What he said may be the start of the name («فيس» -> «فيسبوك»)، but never the other way round:
     * «زومبا» must not open «زوم»، because a word that only starts with an app name is another word.
     */
    static boolean tok(String a, String b) { return tok(a, b, 1); }

    /**
     * The same rule, but a three-letter piece of a longer sentence is not enough on its own:
     * «افتح كام» may open the camera, «افتح كام على الشغل» may not.
     */
    static boolean tok(String a, String b, int wordsInSentence) {
        String x = bare(a), y = bare(b);
        if (x.length() == 0 || y.length() == 0) return false;
        if (x.equals(y)) return true;
        if (x.length() < 3) return false;
        if (wordsInSentence > 1 && x.length() < 4) return false;
        return y.startsWith(x);
    }

    /** «الواتساب» and «واتساب» are the same word here. */
    static String bare(String s) {
        if (s == null) return "";
        if (s.startsWith("ال") && s.length() > 4) return s.substring(2);
        return s;
    }
}
