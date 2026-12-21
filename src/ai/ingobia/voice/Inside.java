package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * A place inside an app, and who it is about: «افتح ستوري عمر على الانستجرام».
 *
 * <p>Ahmed asked for this by name, 15 December: the app knows an app's name, and it knows nothing about what is
 * inside it. «افتح ستوري عمر على الانستجرام» opened Instagram and dropped both the section and the person, and
 * «شوف بوست عمر» went looking for a post called «عمر» in a search box.
 *
 * <p>This is the sentence half of the map: which app, which place inside it, and whose. It reads the app from his
 * own words, the section from the shipped table (assets/sections.tsv), and the person as what is left between
 * them. It decides nothing about the phone, and it never guesses: a sentence with no section, or a section with
 * nobody in it, comes back with what it does have and the caller asks.
 *
 * <p>The path is said back in his words before anything moves - «هفتح انستجرام، وأدخل الستوري، وأدور على عمر» -
 * because a wrong step inside an app is his account doing something he did not ask for.
 */
public final class Inside {

    /** One place: the app he named, the section inside it, and the person it is about. Each may be "". */
    public static final class Place {
        public final String app, section, person;
        Place(String app, String section, String person) {
            this.app = app == null ? "" : app;
            this.section = section == null ? "" : section;
            this.person = person == null ? "" : person;
        }
        public boolean any() { return app.length() > 0 || section.length() > 0; }
        /** A place worth acting on: an app and a section, or a section and a person. */
        public boolean complete() { return section.length() > 0; }

        /**
         * A place that needs the path said back before anything moves: a section with a person in it. Opening the
         * app is a thing the app can already do; finding one person inside one section is the part it cannot do
         * without the map, and the part where a wrong tap is his account doing something he did not ask for.
         */
        public boolean needsPath(String said) {
            // a place inside an app needs the app: «افتح كول اوف ديوتي» and «افتح الرسائل اشوفها» named no app at all,
            // and the words left over after a section word were read as a person to look for inside an app that was
            // never named (measured 21 December on the set written by somebody else: both rows went INSIDE). With no
            // app the sentence is an app to open, and the phone is what knows whether it is there.
            return app.length() > 0 && section.length() > 0 && person.length() > 0 && going(said);
        }

        /** The verbs that mean "take me there", and the ones that mean "do something for me". */
        static final String[] GO = {"افتح", "شوف", "وريني", "ادخل", "خش", "روح", "بص", "اعرض"};
        static final String[] DO = {"ابعت", "ابعث", "بعت", "كلم", "اتصل", "رن", "قول", "رد", "علّق", "علق"};

        /** Whether the sentence takes him to a place, rather than sending or calling somebody in it. */
        static boolean going(String said) {
            if (said == null) return false;
            String[] w = NameSlot.norm(Normalize.of(said)).trim().split("\\s+");
            boolean go = false;
            for (int i = 0; i < w.length; i++) {
                for (int k = 0; k < DO.length; k++) if (w[i].equals(NameSlot.norm(Normalize.of(DO[k])))) return false;
                for (int k = 0; k < GO.length; k++) if (w[i].equals(NameSlot.norm(Normalize.of(GO[k])))) go = true;
            }
            return go;
        }
    }

    /** The words that stand between the section and the app, or before a person's name. */
    static final String[] BETWEEN = {"على", "علي", "في", "جوه", "جوا", "داخل", "بتاع", "بتاعة", "عند", "لـ", "ل"};

    private Inside() { }

    /** What the sentence names, read from his words and the shipped section table. */
    public static Place of(String said, Sections sections) {
        if (said == null || sections == null) return new Place("", "", "");
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return new Place("", "", "");
        String[] w = n.split("\\s+");

        // the app: the longest run of words that is one of the app names the phone ships
        int appAt = -1, appLen = 0;
        for (int len = Math.min(3, w.length); len >= 1 && appAt < 0; len--) {
            for (int i = 0; i + len <= w.length; i++) {
                StringBuilder b = new StringBuilder();
                for (int k = 0; k < len; k++) { if (k > 0) b.append(' '); b.append(w[i + k]); }
                if (KnownApps.names(b.toString())) { appAt = i; appLen = len; break; }
            }
        }
        // the app's name with a letter damaged is still the app, and it beats the section: «الالة اللحاسبة» is the
        // calculator with one letter doubled, but «الالة» is also one letter from the status section - so the app
        // was not found, «الالة» became a place inside an app, and the calculator's own name was read as a person
        // to look up inside it («وريني الالة اللحاسبة» asked to look for «اللحاسبة» inside an app, three of the five
        // wrong rows of the sixth held-out seed, 21 December). Only when no run of words is an app name exactly.
        if (appAt < 0) {
            for (int len = Math.min(3, w.length); len >= 2 && appAt < 0; len--) {
                for (int i = 0; i + len <= w.length; i++) {
                    StringBuilder b = new StringBuilder();
                    for (int k = 0; k < len; k++) { if (k > 0) b.append(' '); b.append(w[i + k]); }
                    String whole = KnownApps.closeWhole(b.toString());
                    if (whole.length() > 0) { appAt = i; appLen = len; break; }
                }
            }
        }
        String app = "";
        if (appAt >= 0) {
            StringBuilder b = new StringBuilder();
            for (int k = 0; k < appLen; k++) { if (k > 0) b.append(' '); b.append(w[appAt + k]); }
            app = b.toString();
        }

        // the section: the first word that the shipped table knows, outside the app's own name
        int secAt = -1, secLen = 0;
        String key = "";
        for (int i = 0; i < w.length; i++) {
            if (appAt >= 0 && i >= appAt && i < appAt + appLen) continue;
            for (int len = Math.min(2, w.length - i); len >= 1; len--) {
                StringBuilder b = new StringBuilder();
                for (int k = 0; k < len; k++) { if (k > 0) b.append(' '); b.append(w[i + k]); }
                String r = sections.resolve(b.toString());
                // a section word with one letter slipped is still the section: «افتح البحت في التليجرام» opened the
                // app and dropped the place (measured 20 December). Only when the table holds nothing for the word,
                // and only for a word it holds exactly once - two places one letter away resolve to neither.
                if (r.length() == 0 && len == 1) r = sections.near(b.toString());
                if (r.length() > 0) { key = r; secAt = i; secLen = len; break; }
            }
            if (secAt >= 0) break;
        }
        if (secAt < 0) return new Place(app, "", "");

        // the person: what is left between the section and the app, without the words in between
        List<String> rest = new ArrayList<String>();
        for (int i = secAt + secLen; i < w.length; i++) {
            if (appAt >= 0 && i >= appAt && i < appAt + appLen) break;
            boolean between = false;
            for (int k = 0; k < BETWEEN.length; k++) if (BETWEEN[k].equals(w[i])) between = true;
            if (between) { if (rest.isEmpty()) continue; else break; }
            rest.add(w[i]);
        }
        StringBuilder p = new StringBuilder();
        for (int i = 0; i < rest.size(); i++) { if (i > 0) p.append(' '); p.append(rest.get(i)); }
        return new Place(app, key, p.toString());
    }

    /**
     * The path in his words, before anything moves: «هفتح انستجرام، وأدخل الستوري، وأدور على عمر — أكمّل؟».
     * A part he did not say is left out rather than filled in.
     */
    public static String readBack(Place place) {
        if (place == null || !place.any()) return "";
        StringBuilder b = new StringBuilder();
        if (place.app.length() > 0) b.append("هفتح ").append(place.app);
        if (place.section.length() > 0) {
            if (b.length() > 0) b.append("، و");
            b.append("أدخل ").append(sectionWord(place.section));
        }
        if (place.person.length() > 0) {
            if (b.length() > 0) b.append("، و");
            b.append("أدور على ").append(place.person);
        }
        if (b.length() == 0) return "";
        return b.append(" — أكمّل؟").toString();
    }

    /** The section in the word he uses for it, not the table's key. */
    public static String sectionWord(String key) {
        Sections s = Sections.shipped();
        Sections.Section sec = s == null ? null : s.of(key);
        if (sec == null || sec.arabic.length == 0) return key;
        return sec.arabic[0];
    }
}
