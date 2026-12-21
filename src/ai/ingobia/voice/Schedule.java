package ai.ingobia.voice;

/**
 * «هو أنا عندي حاجة بكرة؟»: a question about what he has set, answered from his own list.
 *
 * <p>Owner's seventh set, U50 (19 December): the app wrote the sentence down as a note. He was asking whether anything is waiting
 * for him - the one question an old man asks when he has forgotten what he set - and the answer is in the reminders the app
 * already keeps.
 */
public final class Schedule {

    public static final String TOMORROW = "TOMORROW", TODAY = "TODAY", ALL = "ALL";

    private Schedule() { }

    /** Which day he is asking about, or "" when the sentence is not this question. */
    public static String ask(String said) {
        if (said == null) return "";
        String n = NameSlot.norm(Normalize.of(said));
        String[] w = n.split("\\s+");
        // A statement he asks to record or be reminded of is not a question about his list.
        if (Entry.framed(said) || (w.length > 0 && ReadOut.has(new String[] {w[0]}, ReadOut.WRITE))) return "";
        boolean mine = false, thing = false, when = false;
        for (int i = 0; i < w.length; i++) {
            if (w[i].equals("عندي") || w[i].equals("عندى")) mine = true;
            if (w[i].equals("حاجه") || w[i].equals("حاجة") || w[i].equals("حاجات") || w[i].equals("مواعيد")
                    || w[i].equals("ميعاد") || w[i].equals("تذكير") || w[i].equals("منبه")) thing = true;
            if (w[i].equals("بكره") || w[i].equals("بكرة") || w[i].equals("النهارده") || w[i].equals("النهاردة")
                    || w[i].equals("الاسبوع") || w[i].equals("الاسبوع ده")) when = true;
        }
        if (!mine || !thing) return "";
        if (n.contains("بكره") || n.contains("بكرة")) return TOMORROW;
        if (n.contains("النهارده") || n.contains("النهاردة")) return TODAY;
        if (when) return ALL;
        return "";
    }

    /**
     * The answer from the reminders the app has: the ones inside that day, said back, or «مفيش» when there are none.
     *
     * @param which  {@link #TOMORROW}, {@link #TODAY} or {@link #ALL}
     * @param items  the reminders on the phone
     * @param now    the phone's clock
     */
    public static String answer(String which, java.util.List<Reminders.Item> items, long now) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(now);
        java.util.Calendar target = (java.util.Calendar) c.clone();
        if (TOMORROW.equals(which)) target.add(java.util.Calendar.DAY_OF_MONTH, 1);
        // Compare the actual local date: 1 January is tomorrow on 31 December, with a different year.
        int day = target.get(java.util.Calendar.DAY_OF_YEAR);
        int year = target.get(java.util.Calendar.YEAR);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            Reminders.Item it = items.get(i);
            if (it.at <= now) continue;
            java.util.Calendar d = java.util.Calendar.getInstance();
            d.setTimeInMillis(it.at);
            boolean onDate = d.get(java.util.Calendar.YEAR) == year && d.get(java.util.Calendar.DAY_OF_YEAR) == day;
            boolean take = ALL.equals(which) || ((TODAY.equals(which) || TOMORROW.equals(which)) && onDate);
            if (!take) continue;
            if (b.length() > 0) b.append("، و");
            b.append(When.readBack(it.at, ""));
            if (it.what != null && it.what.length() > 0) b.append(" «").append(it.what).append("»");
        }
        if (b.length() == 0) {
            return TOMORROW.equals(which) ? "مفيش عندك حاجة بكرة" : (TODAY.equals(which) ? "مفيش عندك حاجة النهاردة"
                    : "مفيش عندك حاجة متظبطة");
        }
        return (TOMORROW.equals(which) ? "عندك بكرة: " : (TODAY.equals(which) ? "عندك النهاردة: " : "عندك: ")) + b;
    }
}
