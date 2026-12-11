package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The words people actually use, and what each app calls the same thing. Data, not code: it is loaded
 * from assets/lexicon.tsv so it can grow without touching the app. The lexicon only proposes; the live
 * screen decides. Nothing is tapped because the lexicon says it exists, and a phrase that matches
 * nothing comes back empty rather than as the nearest match.
 */
public final class Lexicon {

    private Lexicon() { }

    /** One app family: the package, its official names, and the names people say. */
    public static final class App {
        public final String pkg;
        public final List<String> official = new ArrayList<String>();
        public final List<String> spoken = new ArrayList<String>();
        App(String pkg) { this.pkg = pkg; }
    }

    /** A term as one app labels it, in both languages. */
    public static final class Term {
        public final String pkg;      // "*" when the term is shared
        public final String action;
        public final String ar;
        public final String en;
        Term(String pkg, String action, String ar, String en) {
            this.pkg = pkg; this.action = action; this.ar = ar; this.en = en;
        }
    }

    public final List<App> apps = new ArrayList<App>();
    public final List<Term> terms = new ArrayList<Term>();
    /** The phone-brand paths for permissions, autostart and battery, as text, best effort. */
    public final Map<String, String> phones = new LinkedHashMap<String, String>();
    /** action -> the words people say for it, in Arabic and Latin. */
    public final Map<String, List<String>> synonyms = new LinkedHashMap<String, List<String>>();

    public static Lexicon parse(String text) {
        Lexicon lex = new Lexicon();
        if (text == null) return lex;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (f[0].equals("APP") && f.length >= 4) {
                App a = new App(f[1].trim());
                addAll(a.official, f[2]);
                addAll(a.spoken, f[3]);
                lex.apps.add(a);
            } else if (f[0].equals("TERM") && f.length >= 5) {
                lex.terms.add(new Term(f[1].trim(), f[2].trim(), f[3].trim(), f[4].trim()));
            } else if (f[0].equals("SYN") && f.length >= 3) {
                List<String> list = lex.synonyms.get(f[1].trim());
                if (list == null) { list = new ArrayList<String>(); lex.synonyms.put(f[1].trim(), list); }
                addAll(list, f[2]);
            } else if (f[0].equals("PHONE") && f.length >= 3) {
                lex.phones.put(f[1].trim(), f[2].trim());
            }
        }
        return lex;
    }

    private static void addAll(List<String> into, String pipe) {
        if (pipe == null) return;
        String[] parts = pipe.split("\\|");
        for (int i = 0; i < parts.length; i++) {
            String s = parts[i].trim();
            if (s.length() > 0) into.add(s);
        }
    }

    /** The packages a spoken name can mean: «فيس» gives both Facebook and Facebook Lite. */
    public List<String> packagesFor(String said) {
        List<String> out = new ArrayList<String>();
        String w = NameSlot.norm(said);
        if (w.length() == 0) return out;
        for (int i = 0; i < apps.size(); i++) {
            App a = apps.get(i);
            if (matches(a, w)) out.add(a.pkg);
        }
        return out;
    }

    private static boolean matches(App a, String w) {
        for (int i = 0; i < a.official.size(); i++) if (NameSlot.norm(a.official.get(i)).equals(w)) return true;
        for (int i = 0; i < a.spoken.size(); i++) if (NameSlot.norm(a.spoken.get(i)).equals(w)) return true;
        return false;
    }

    /** The action a spoken phrase means («بروفايلي» → profile), or "" when nothing matches exactly. */
    public String action(String said) {
        String w = NameSlot.norm(said);
        if (w.length() == 0) return "";
        for (int i = 0; i < terms.size(); i++) {
            Term t = terms.get(i);
            if (NameSlot.norm(t.ar).equals(w) || NameSlot.norm(t.en).equals(w) || NameSlot.norm(t.action).equals(w)) {
                return t.action;
            }
        }
        for (Map.Entry<String, List<String>> e : synonyms.entrySet()) {
            List<String> words = e.getValue();
            for (int i = 0; i < words.size(); i++) {
                if (NameSlot.norm(words.get(i)).equals(w)) return e.getKey();
            }
        }
        return "";
    }

    /** What that app calls the action, in the language his phone is set to. Empty when it has no entry. */
    public String label(String pkg, String action, boolean arabic) {
        String shared = "";
        for (int i = 0; i < terms.size(); i++) {
            Term t = terms.get(i);
            if (!t.action.equals(action)) continue;
            if (t.pkg.equals(pkg)) return arabic ? t.ar : t.en;
            if (t.pkg.equals("*") && shared.length() == 0) shared = arabic ? t.ar : t.en;
        }
        return shared;
    }

    public int appCount() { return apps.size(); }
    public int termCount() { return terms.size(); }
}
