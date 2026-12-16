package ai.ingobia.voice;

/**
 * When a step of the status flow stops making progress, and what to say about it.
 *
 * <p>Ahmed, 16 December: the flow reached WhatsApp's status screen and stood still. A step that keeps reporting
 * «advanced» without changing anything reset the deadline every tick, so the app waited for ever with nothing on
 * screen - and standing silent is worse than failing out loud. Two limits end that: too many tries inside one
 * step, and too long for the whole flow.
 */
public final class StatusGuard {

    /** Tries inside one step before the flow gives up on it. */
    public static final int MAX_TRIES_IN_STEP = 25;
    /** The whole flow, from the first tick to the last. */
    public static final long MAX_FLOW_MS = 75000L;

    private StatusGuard() {
    }

    /** True when this step has had enough tries, or the flow has run too long. */
    public static boolean giveUp(int triesInStep, long elapsedMs) {
        if (triesInStep >= MAX_TRIES_IN_STEP) return true;
        return elapsedMs >= MAX_FLOW_MS;
    }

    /** Where it stopped, in his words, so the sentence names the step and not just the failure. */
    public static String stoppedAt(String lastNote) {
        String where = lastNote == null || lastNote.trim().length() == 0 ? "أول ما بدأت" : "«" + lastNote.trim() + "»";
        return "وقفت عند " + where + " — مفيش تقدم";
    }

    /** The full sentence: where it stopped, and that nothing was published. */
    public static String sentence(String lastNote, boolean typed) {
        String base = stoppedAt(lastNote);
        if (typed) return base + "\nالنص اتكتب بس ماضغطتش إرسال — سايب الشاشة زي ما هي، كمّل بإيدك";
        return base + "\nمفيش حاجة اتنشرت — سايب الشاشة زي ما هي";
    }
}
