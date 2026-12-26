package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The sentence the app says before it moves inside an app, and the sentence it says when it does not arrive.
 *
 * <p>Main's three constraints, 23 December, all of them from how Ahmed talks:
 *
 * <ol>
 *   <li><b>One breath.</b> «هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟» is the length. Anything longer loses a man who
 *       cannot see the screen, and the question at the end is answered with one word - «أيوه» or «لأ».</li>
 *   <li><b>No dead ends.</b> «مش لاقي «الحالات» في واتساب» on its own leaves him with nothing to do. A failure says
 *       what it found and offers the nearest thing it can do («أفتح واتساب نفسه؟»). A failure with no offer is not a
 *       sentence, it is a wall.</li>
 *   <li><b>A failed row is recorded, never deleted.</b> The table keeps the row and the count of how often its word
 *       failed, because a wrong row that is removed is a wrong row we forget we had.</li>
 * </ol>
 */
public final class SectionPath {

    /** One breath: the longest line the app says before it moves. */
    public static final int MAX_WORDS = 14;

    private SectionPath() { }

    /** «هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟» - app, then the place, then whose. */
    public static String ask(String appName, String sectionWord, String person) {
        String app = appName == null || appName.trim().length() == 0 ? "البرنامج" : appName.trim();
        String place = sectionWord == null || sectionWord.trim().length() == 0 ? "اللي إنت عايزه" : sectionWord.trim();
        String who = person == null ? "" : person.trim();
        String look = who.length() == 0 ? place : place + " " + who;
        return "هفتح " + app + "، وأدور على " + look + ". أفتح؟";
    }

    /**
     * The place named the way the shipped table names it, so the question and the stop cannot disagree: the row's
     * first word is the one he uses for the place and the one the stop line says («ستوري» for Instagram, «الحالة»
     * for WhatsApp), and the sections table's own first word is only the fallback when the app has no row at all.
     */
    public static String placeWord(AppSections.Row row, String sectionKey) {
        if (row != null && row.words != null && row.words.length > 0 && row.words[0].trim().length() > 0) {
            return row.words[0].trim();
        }
        return Inside.sectionWord(sectionKey);
    }

    /** True when the line can be said in one breath and ends in a question one word can answer. */
    public static boolean oneBreath(String line) {
        if (line == null) return false;
        String t = line.trim();
        if (t.length() == 0) return false;
        if (!t.endsWith("؟")) return false;
        if (t.indexOf('؟') != t.lastIndexOf('؟')) return false;      // one question, at the end
        String[] w = t.split("\\s+");
        return w.length <= MAX_WORDS;
    }

    /** True when a line that reports a failure still offers him something to do. */
    public static boolean offersSomething(String line) {
        if (line == null) return false;
        String t = line.trim();
        if (!t.endsWith("؟")) return false;
        return t.indexOf("أفتح") >= 0 || t.indexOf("أجرب") >= 0 || t.indexOf("تحب") >= 0;
    }

    /**
     * What the app says when it arrived somewhere that is not the place it was looking for: the missing word, what it
     * did find, and the nearest thing it can do - as one line, ending in the question that one word answers.
     */
    public static String missed(String appName, AppSections.Row row, List<String> screenLabels) {
        String app = appName == null || appName.trim().length() == 0 ? "البرنامج" : appName.trim();
        String look = row == null ? "" : (row.anchor.length() > 0 ? row.anchor : (row.words.length > 0 ? row.words[0] : ""));
        StringBuilder seen = new StringBuilder();
        List<String> labels = screenLabels == null ? new ArrayList<String>() : screenLabels;
        for (int i = 0; i < labels.size() && i < 3; i++) {
            if (seen.length() > 0) seen.append("، ");
            seen.append("«").append(labels.get(i).trim()).append("»");
        }
        String found = seen.length() == 0 ? "مفيش حاجة مقروءة على الشاشة" : seen.toString();
        // A SENTENCE WITH AN EMPTY SLOT IS A DEFECT (main, 26 December): «مش لاقي «» في انستجرام» reached the phone
        // because a row the app could not find was still asked for a word. When there is no word to name, the line
        // names the thing he asked for instead of quoting nothing.
        if (look.length() == 0) {
            return "مش لاقي اللي إنت عايزه في " + app + "، اللي لاقيته " + found + ". أفتح " + app + " نفسه؟";
        }
        return "مش لاقي «" + look + "» في " + app + "، اللي لاقيته " + found + ". أفتح " + app + " نفسه؟";
    }

    /**
     * The way in, said as one more thing he can do: the map's own words, which name the button he will see. It is the
     * sentence {@link InsideMap#plan} already builds, not a second copy of it - the plan is composed there and said
     * here, and a test reads this file to prove the path passes it in.
     */
    static String wayLine(String wayIn) {
        String w = wayIn == null ? "" : wayIn.trim();
        if (w.length() == 0) return "";
        return "الطريق اللي أعرفه: " + w + ".";
    }

    /** How often each app's word failed to arrive. Kept so a wrong row is repaired, never quietly removed. */
    private static final Map<String, Integer> FAILS = new LinkedHashMap<String, Integer>();

    private static String key(String pkg, String word) {
        return (pkg == null ? "" : pkg.trim()) + "|" + (word == null ? "" : word.trim());
    }

    public static synchronized void failed(String pkg, String word) {
        String k = key(pkg, word);
        Integer had = FAILS.get(k);
        FAILS.put(k, had == null ? 1 : had.intValue() + 1);
    }

    public static synchronized int failures(String pkg, String word) {
        Integer had = FAILS.get(key(pkg, word));
        return had == null ? 0 : had.intValue();
    }

    public static synchronized List<String> failedRows() {
        return new ArrayList<String>(FAILS.keySet());
    }

    public static synchronized void clearFails() {
        FAILS.clear();
    }

    /**
     * THE FIRST VERSION OPENS, REACHES AND STOPS (main, 23 December). No press in this version does anything: the app
     * opens the app, walks to the place, looks for the person on the screen, and says what it sees. Opening a story,
     * posting, sending - none of it, even when the screen matched. The words are the product here, so they are one
     * breath and the last one is a question one word answers.
     */
    public static final class Stop {
        public final boolean arrived;        // the place was found on the screen
        public final boolean personSeen;     // his name was on that screen
        public final boolean mayAct;         // always false in this version, by decision
        public final String said;

        Stop(boolean arrived, boolean personSeen, boolean mayAct, String said) {
            this.arrived = arrived; this.personSeen = personSeen; this.mayAct = mayAct; this.said = said;
        }
    }


    /** «وصلت لستوري» and «وصلت للحالة»: the «ل» before a word with «ال» becomes «لل», and no tatweel is spoken. */
    static String toPlace(String place) {
        if (place == null || place.length() == 0) return "";
        if (place.startsWith("ال") && place.length() > 2) return "لل" + place.substring(2);
        return "ل" + place;
    }

    /**
     * THE MAP PATH NEVER PRESSES (main's correction, 23 December). Not "the app does not press" - the browser agent
     * path presses and has done for weeks, and it is not part of this. This flag guards the one moment the map would
     * offer to act on what it found; with it false, a stop says where he is and leaves the press to his own hand.
     * It is read in {@link #stop}, and the map branch of ListeningService calls nothing else: it opens the app, reads
     * the screen, and says the line.
     */
    public static final boolean ACTION_PRESSES_ALLOWED = false;

    /**
     * What he hears once the app has walked and stopped. The gate is {@link AppSections#mayExecuteAlone}, called
     * here rather than re-implemented: a test that calls one function while the path does its own check is not a
     * guard, it is reassurance.
     */
    public static Stop stop(String appName, AppSections.Row row, String person, List<String> screenLabels) {
        return stop(appName, row, person, screenLabels, false);
    }

    /**
     * The same stop, told whether the app was opened a moment ago. When it was, «أفتح واتساب نفسه؟» is an offer to do
     * what was just done, so the line says the app is open and what is not on its screen, and leaves the searching to
     * him - the same rule as the line above: say where he is and what he can do.
     */
    public static Stop stop(String appName, AppSections.Row row, String person, List<String> screenLabels,
                            boolean justOpened) {
        return stop(appName, row, person, screenLabels, justOpened, "");
    }

    /**
     * The same stop, told the way in the phone already learned (main, 26 December: the app says the tap he recorded
     * instead of «دوّر بإيدك» when the screen matches the record). The record that can exist today is the learned
     * screen map - the route recorder sleeps by decision (RecordGate.RECORDER_ENABLED) and nothing persists a route,
     * so a line built from a recorded route would be a sentence nobody could ever hear. The map is live: every screen
     * read teaches it (Capture.shot -> Maps.save), and {@link InsideMap#plan} turns it into the buttons he will see.
     * Nothing is pressed here either: the way is named, and his own hand is what moves.
     */
    public static Stop stop(String appName, AppSections.Row row, String person, List<String> screenLabels,
                            boolean justOpened, String wayIn) {
        String app = appName == null || appName.trim().length() == 0 ? "البرنامج" : appName.trim();
        String way = wayIn == null ? "" : wayIn.trim();
        // A SCREEN THAT HAS NOT DRAWN YET IS NOT A MISSING SECTION (main, 25 December). The app opened the program a
        // moment ago and read nothing: saying «مش لاقي «ستوري» على الشاشة» there is a statement about a screen that
        // does not exist yet. It says what is true - the program is open and its screen is not there yet.
        if (justOpened && (screenLabels == null || screenLabels.isEmpty())) {
            return new Stop(false, false, false, "فتحت " + app + "، والشاشة لسه مابانتش. استنى لحظة وأقولك.");
        }
        AppSections.Arrival a = AppSections.arrival(row, screenLabels, app);
        if (!a.arrived) {
            if (justOpened && row != null) {
                String look = row.anchor.length() > 0 ? row.anchor : (row.words.length > 0 ? row.words[0].trim() : "");
                if (look.length() == 0) look = "اللي إنت عايزه";
                // WITH A WAY IN, THE LINE DOES NOT ALSO SAY THE PLACE IS MISSING: «مش لاقي «القصص» … الطريق اللي
                // أعرفه: أدخل «القصص»» contradicts itself in one breath, because the anchor and the button are the
                // same word. It says where he is and what the map knows, and nothing he has to untangle.
                if (way.length() > 0) {
                    return new Stop(false, false, false, "فتحت " + app + ". " + wayLine(way));
                }
                return new Stop(false, false, false, "فتحت " + app + "، مش لاقي «" + look
                        + "» على الشاشة. دوّر عليها بإيدك.");
            }
            return new Stop(false, false, false, missed(app, row, screenLabels));
        }
        String who = person == null ? "" : person.trim();
        // his word for the place, not the anchor: the anchor is what the screen is checked against, and saying
        // «وصلت لـالقصص» is not how he says it - «وصلت لستوري» is
        String place = row == null || row.words.length == 0 ? "" : row.words[0];
        boolean seen = false;
        if (who.length() > 0 && screenLabels != null) {
            String w = Sections.fold(who);
            for (int i = 0; i < screenLabels.size(); i++) {
                if (Sections.fold(screenLabels.get(i)).indexOf(w) >= 0) { seen = true; break; }
            }
        }
        boolean gate = AppSections.mayExecuteAlone(row) && ACTION_PRESSES_ALLOWED;
        if (!seen) {
            // the offer is something the app can actually do: walking into the section is the learned route, which
            // is not built yet, so the honest offer is what his own hand can do on the screen in front of him
            String missWho = "وصلت " + toPlace(place) + " على " + app + "، مش لاقي " + who + " على الشاشة. ";
            return new Stop(true, false, false, way.length() > 0 ? missWho + wayLine(way)
                    : missWho + "دوّر عليه بإيدك.");
        }
        // MAIN'S CORRECTION, 23 December: the first version of this line talked about the app's caution («مش هفتح حاجة
        // لوحدي») instead of telling him where he is and what to do. «هي قدامك، افتحها بإيدك» is a place and one
        // action, and the pronoun is on his hand, so nothing is promised that this version does not do.
        // WHEN THE ACTION PRESS OPENS (after the device checks), this same moment becomes «أفتحها؟» and one «أيوه»
        // does it - the two sentences swap together, never one leaving the other behind.
        return new Stop(true, true, gate, "وصلت " + toPlace(place) + " " + who + " على " + app
                + ". هي قدامك، افتحها بإيدك.");
    }
}
