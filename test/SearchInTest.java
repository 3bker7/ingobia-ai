import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.ShippedPath;

/**
 * «افتح البحث في التليجرام» is a place to be taken to, not a search with nothing in it.
 *
 * <p>Measured 17 December on the full path: 35 held-out «section» rows - the biggest wrong bucket left - came
 * back as a search. The parser read «بحث» + «في» + the app and made it `SEARCH_IN` with no words to search for,
 * and the app's own search then answered «مفيش كلمة للبحث» and opened nothing. What he asked for is the search
 * screen inside that app.
 *
 * <p>The line between the two is the words to search for: with a query it is a search, without one it is a place.
 */
public class SearchInTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();

        // ---- with no words to search for, it is the search screen inside the app
        String[] places = {"افتح البحث في التليجرام", "البحث في التليجرام", "افتح البحث في الجوجل",
                "دور في التليجرام", "افتح البحث في الانستجرام"};
        int open = 0;
        StringBuilder notPlace = new StringBuilder();
        for (int i = 0; i < places.length; i++) {
            Command c = CommandParser.parse(places[i]);
            boolean ok = c != null && c.type == Command.OPEN_APP && c.target != null && c.target.length() > 0
                    && (c.text == null || c.text.trim().length() == 0);
            if (ok) open++;
            else notPlace.append(" «").append(places[i]).append("»→").append(c == null ? "null" : c.typeName());
        }
        t(open == places.length, "every one of them is the search place inside the app: " + open + " of "
                + places.length + (notPlace.length() == 0 ? "" : " - not:" + notPlace));

        // ---- with words to search for, it is still a search, and the words are kept
        String[] searches = {"بحث في التليجرام عن حلاق", "دور في يوتيوب على القرآن", "ابحث في جوجل عن الطقس"};
        int found = 0;
        StringBuilder notSearch = new StringBuilder();
        for (int i = 0; i < searches.length; i++) {
            Command c = CommandParser.parse(searches[i]);
            boolean ok = c != null && c.type == Command.SEARCH_IN && c.text != null && c.text.trim().length() > 0;
            if (ok) found++;
            else notSearch.append(" «").append(searches[i]).append("»→").append(c == null ? "null" : c.typeName());
        }
        t(found == searches.length, "and a search with words in it stays a search: " + found + " of "
                + searches.length + (notSearch.length() == 0 ? "" : " - not:" + notSearch));

        // ---- no sentence the parser reads leaves a search with nothing in it: that is the shape that said
        //      «مفيش كلمة للبحث» and opened nothing
        String[] all = {"افتح البحث في التليجرام", "البحث في الجوجل", "دور في الفيسبوك", "بحث في الاكس",
                "بحث في التليجرام عن حلاق", "دور في يوتيوب على القرآن"};
        int emptySearches = 0;
        StringBuilder which = new StringBuilder();
        for (int i = 0; i < all.length; i++) {
            Command c = CommandParser.parse(all[i]);
            if (c != null && c.type == Command.SEARCH_IN && (c.text == null || c.text.trim().length() == 0)) {
                emptySearches++;
                which.append(" «").append(all[i]).append("»");
            }
        }
        t(emptySearches == 0, "no search goes out with nothing to search for: " + emptySearches + which);

        // ---- and on the shipped path the place is a place
        String[] out = new String[1];
        String got = ShippedPath.act("افتح البحث في التليجرام", true, true, out);
        t("OPEN".equals(got), "on the shipped path «افتح البحث في التليجرام» is a place inside an app: " + got);
        String search = ShippedPath.act("بحث في التليجرام عن حلاق", true, true, out);
        t("SEARCH".equals(search), "and «بحث في التليجرام عن حلاق» is still a search: " + search);

        System.out.println("SearchInTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
