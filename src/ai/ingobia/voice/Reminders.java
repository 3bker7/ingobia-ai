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
        public final String what, every, id;
        public final boolean legacy;
        /**
         * The day of the month he named, kept across the series (main, 25 December).
         *
         * <p>Found sweeping the repeat axis: a monthly reminder on the 31st drifted for ever after the first short
         * month - 31 January, 28 February, 28 March, 28 April - because each fire was counted from the one before it.
         * The anchor is the day he said, and every fire is counted from it, clamped to the month's last day when the
         * month is short. 0 means no anchor was recorded (an old saved reminder): the day of its next fire is used.
         */
        public final int anchor;
        Item(long at, String what, String every, String id, boolean legacy) {
            this(at, what, every, id, legacy, 0);
        }
        Item(long at, String what, String every, String id, boolean legacy, int anchor) {
            this.at = at; this.what = what; this.every = every; this.id = id; this.legacy = legacy;
            this.anchor = anchor > 0 ? anchor : dayOf(at);
        }
        public String alarmData() { return "ingobia-reminder://alarm/" + id; }
        Item at(long next) { return new Item(next, what, every, id, false, anchor); }
    }

    /** The day of the month of an instant, in the phone's own zone. */
    static int dayOf(long at) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(at);
        return c.get(java.util.Calendar.DAY_OF_MONTH);
    }

    private static final java.util.List<Item> items = new java.util.ArrayList<Item>();

    private Reminders() { }

    /** The old Android request code, used only to cancel pre-upgrade alarms with an empty data URI. */
    public static int legacyCode(long at) { return (int) (at % 100000); }

    public static synchronized Item add(long at, String what, String every) {
        Item item = new Item(at, what == null ? "" : what, every == null ? "" : every,
                java.util.UUID.randomUUID().toString(), false);
        items.add(item);
        return item;
    }

    public static synchronized Item byId(String id) {
        if (id == null || id.isEmpty()) return null;
        for (Item item : items) if (id.equals(item.id)) return item;
        return null;
    }

    public static synchronized boolean hasLegacy() {
        for (Item item : items) if (item.legacy) return true;
        return false;
    }

    public interface AlarmBackend {
        void cancelLegacy(int code);
        void cancel(Item item);
        void arm(Item item);
        default void reschedule(Item item) { arm(item); }
        void save();
    }

    /** Commit newly armed identities before retiring any legacy request code. */
    public static synchronized int reconcile(long now, AlarmBackend alarms) {
        int missed = 0;
        java.util.List<Item> before = list(), after = new java.util.ArrayList<Item>();
        java.util.List<Item> staged = new java.util.ArrayList<Item>();
        java.util.Set<Integer> old = new java.util.HashSet<Integer>();
        try {
            for (Item item : before) {
                if (item.legacy) old.add(legacyCode(item.at));
                long next = item.at;
                if (next <= now) {
                    if (item.every.isEmpty()) { missed++; continue; }
                    int guard = 0;
                    while (next <= now && guard++ < 5000) {
                        long advanced = Every.next(next, item.every, item.anchor);
                        if (advanced <= next) break;
                        next = advanced;
                    }
                }
                if (next <= now) continue;
                Item planned = item.at(next);
                after.add(planned);
                if (item.legacy) {
                    staged.add(planned);
                    alarms.arm(planned);
                }
            }
            items.clear();
            items.addAll(after);
            alarms.save();
        } catch (RuntimeException failure) {
            items.clear();
            items.addAll(before);
            for (Item trial : staged) {
                try { alarms.cancel(trial); } catch (RuntimeException ignored) { }
            }
            throw failure;
        }
        for (int code : old) alarms.cancelLegacy(code);
        for (Item item : before) if (!item.legacy && byId(item.id) == null) alarms.cancel(item);
        for (Item item : after) if (!staged.contains(item)) alarms.arm(item);
        return missed;
    }

    public static synchronized int cancelSelected(java.util.Collection<Item> chosen, AlarmBackend alarms) {
        java.util.List<Item> cancelled = new java.util.ArrayList<Item>();
        for (Item requested : chosen) {
            Item item = byId(requested.id);
            if (item != null && drop(item)) cancelled.add(item);
        }
        if (cancelled.isEmpty()) return 0;
        alarms.save();
        for (Item item : cancelled) alarms.cancel(item);
        return cancelled.size();
    }

    public static synchronized Item consume(String id, long due, long now, AlarmBackend alarms) {
        Item item = byId(id);
        if (item == null || item.legacy || item.at != due) return null;
        drop(item);
        long next = due;
        int guard = 0;
        if (!item.every.isEmpty()) while (next <= Math.max(now, due) && guard++ < 5000) {
            long after = Every.next(next, item.every, item.anchor);
            if (after <= next) break;
            next = after;
        }
        Item repeating = next > Math.max(now, due) ? item.at(next) : null;
        if (repeating != null) items.add(repeating);
        alarms.save();
        if (repeating != null) alarms.reschedule(repeating);
        return item;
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
             .append('\t').append(it.every).append('\t').append(it.legacy ? "" : it.id)
             .append('\t').append(it.anchor).append('\n');
        }
        return b.toString();
    }

    public static synchronized void decode(String text) {
        items.clear();
        if (text == null) return;
        String[] lines = text.split("\\r?\\n");
        int legacyRow = 0;
        for (String line : lines) {
            String[] p = line.split("\t", -1);
            if (p.length < 2) continue;
            try {
                long at = Long.parseLong(p[0].trim());
                boolean legacy = p.length < 4 || p[3].isEmpty();
                String id = legacy ? "old-" + at + "-" + legacyRow++ : p[3];
                // an old line has no anchor column: the day of its next fire is the anchor, which is the only day
                // the record still holds, so nothing already saved is broken and nothing is moved to a day he never said
                int anchor = 0;
                if (p.length > 4) { try { anchor = Integer.parseInt(p[4].trim()); } catch (NumberFormatException ignored) { } }
                items.add(new Item(at, p[1], p.length > 2 ? p[2] : "", id, legacy, anchor));
            } catch (NumberFormatException ignored) { }
        }
    }
}
