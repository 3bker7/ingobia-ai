package ai.ingobia.voice;

/**
 * The reminders the app has set, so one can be taken back by name.
 *
 * <p>Owner's list, 18 December: «إزالة منبه أو تذكير بالاسم». The app refused, because an alarm set through
 * AlarmManager cannot be found again without the request code it was set with - and that code is made from the moment it
 * fires. Keeping the list here means «شيل تذكير الكهربا» can find the one he means and cancel exactly it.
 *
 * <p>Pure, so the finding and the naming are tested off the device. The file and the AlarmManager live in the service.
 */
public final class Reminders {

    public static final class Item {
        public final long at;
        public final String what;
        public final String every;
        Item(long at, String what, String every) { this.at = at; this.what = what; this.every = every; }
    }

    private static final java.util.List<Item> items = new java.util.ArrayList<Item>();

    private Reminders() { }

    /** The code the PendingIntent is made with: the same moment makes the same code, so the same alarm. */
    public static int code(long at) { return (int) (at % 100000); }

    public static synchronized void add(long at, String what, String every) {
        items.add(new Item(at, what == null ? "" : what, every == null ? "" : every));
    }

    public static synchronized java.util.List<Item> list() {
        return new java.util.ArrayList<Item>(items);
    }

    public static synchronized void clear() { items.clear(); }

    /**
     * The whole list, as the sentence he hears when he asks to hear it: «اقرا التذكيرات» was answered with «يعني
     * الساعة كام تقريبًا؟» (swept 20 December, every read verb against every list), and the list was sitting right
     * here - the app keeps it so it can take one back by name.
     */
    public static synchronized String readBack() {
        java.util.List<Item> l = list();
        if (l.isEmpty()) return "مفيش تذكيرات محفوظة";
        StringBuilder sb = new StringBuilder(l.size() == 1 ? "عندك تذكير واحد: "
                : "عندك " + Calc.toArabicDigits(String.valueOf(l.size())) + " تذكيرات: ");
        for (int i = 0; i < l.size(); i++) {
            Item it = l.get(i);
            if (i > 0) sb.append("، و");
            sb.append(it.what.length() > 0 ? it.what : "تذكير").append(" ").append(When.readBack(it.at, ""));
            if (it.every.length() > 0) sb.append(" و").append(it.every);
        }
        return sb.toString();
    }

    /**
     * The reminder whose words he named, or null. Every word he said has to be in the reminder's own words, so «شيل
     * تذكير الكهربا» finds «الكهربا» and not «القسط», and a word that is not in any reminder finds nothing rather than
     * the nearest one.
     */
    public static synchronized Item find(String named) {
        if (named == null) return null;
        String[] want = words(named);
        if (want.length == 0) return null;
        for (int i = items.size() - 1; i >= 0; i--) {
            String[] haveWords = words(items.get(i).what);
            StringBuilder hb = new StringBuilder(" ");
            for (int k = 0; k < haveWords.length; k++) hb.append(haveWords[k]).append(' ');
            String have = hb.toString();
            boolean all = true;
            for (int k = 0; k < want.length; k++) {
                if (!have.contains(" " + want[k] + " ")) { all = false; break; }
            }
            if (all) return items.get(i);
        }
        return null;
    }

    /**
     * Every reminder whose words he named, not just the last one.
     *
     * <p>«شيل تذكير الكهربا» cancelled one moment, and a repeating reminder that had already rung had another one armed
     * for the future - so the reminder came back (owner's second review, 18 December, item 3). Cancelling means all of
     * them.
     */
    public static synchronized java.util.List<Item> findAll(String named) {
        java.util.List<Item> hits = new java.util.ArrayList<Item>();
        if (named == null) return hits;
        String[] want = words(named);
        if (want.length == 0) return hits;
        for (int i = 0; i < items.size(); i++) {
            String[] haveWords = words(items.get(i).what);
            StringBuilder hb = new StringBuilder(" ");
            for (int k = 0; k < haveWords.length; k++) hb.append(haveWords[k]).append(' ');
            String have = hb.toString();
            boolean all = true;
            for (int k = 0; k < want.length; k++) {
                if (!have.contains(" " + want[k] + " ")) { all = false; break; }
            }
            if (all) hits.add(items.get(i));
        }
        return hits;
    }

    /** A partial name can match several reminders. Only multiple moments of the same full name may be removed together. */
    public static String removalQuestion(java.util.List<Item> hits) {
        java.util.Map<String, String> names = new java.util.LinkedHashMap<String, String>();
        for (Item it : hits) {
            StringBuilder key = new StringBuilder();
            for (String word : words(it.what)) {
                if (key.length() > 0) key.append(' ');
                key.append(word);
            }
            String normalized = key.toString();
            if (!names.containsKey(normalized)) names.put(normalized, it.what);
        }
        if (names.size() < 2) return "";
        StringBuilder line = new StringBuilder("لقيت أكتر من تذكير بالاسم ده. أنهي واحد؟ ");
        int shown = 0;
        for (String name : names.values()) {
            if (shown == 3) break;
            if (shown++ > 0) line.append("، ");
            line.append("«").append(name).append("»");
        }
        line.append(". قوللي اسمه كامل.");
        return line.toString();
    }

    /** Takes it out of the list, and says whether it was there. */
    public static synchronized boolean drop(Item it) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) == it) { items.remove(i); return true; }
        }
        return false;
    }

    static String[] words(String s) {
        if (s == null) return new String[0];
        String t = NameSlot.norm(Normalize.of(s)).trim();
        if (t.length() == 0) return new String[0];
        return t.split("\\s+");
    }

    /** The list as lines of `at\twhat\tevery`, so it survives the app being closed. */
    public static synchronized String encode() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            b.append(it.at).append('\t').append(it.what.replace('\t', ' ').replace('\n', ' '))
             .append('\t').append(it.every).append('\n');
        }
        return b.toString();
    }

    public static synchronized void decode(String text) {
        items.clear();
        if (text == null) return;
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String[] p = lines[i].split("\t", -1);
            if (p.length < 2) continue;
            try { items.add(new Item(Long.parseLong(p[0].trim()), p[1], p.length > 2 ? p[2] : "")); }
            catch (Throwable ignored) { }
        }
    }
}
