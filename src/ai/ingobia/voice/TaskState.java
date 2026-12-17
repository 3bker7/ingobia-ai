package ai.ingobia.voice;

/**
 * What the current task is about, across a few turns, so «تاني» and «ابعتله كمان» mean something.
 * Explicit fields, not a conversation log. It never authorises anything: it can only propose a recipient
 * for the next confirmation, and a proposal that is stale or missing makes the app ask instead.
 */
public final class TaskState {

    /** A recipient binding is trusted only this long after it was last used. */
    public static final long RECIPIENT_TTL_MS = 5L * 60 * 1000;
    /** Anything that names a person is dropped from the state after this window. */
    public static final long PERSON_TTL_MS = 30L * 60 * 1000;

    public String lastRecipient = "";   // the name as it was resolved, never the number alone
    public String lastNumber = "";
    public long recipientAt;
    public String lastVerb = "";        // CALL, SEND, STATUS, OPEN
    public String lastTarget = "";      // the app or the name the last step concerned
    public String lastPlanId = "";
    public String lastFailure = "";     // the exact sentence he saw
    public long lastFailureAt;

    /** A step that ran and was confirmed: the only thing that may update the state. */
    public void ran(String verb, String target, String name, String number, String planId, long now) {
        lastVerb = verb == null ? "" : verb;
        lastTarget = target == null ? "" : target;
        lastPlanId = planId == null ? "" : planId;
        if (name != null && name.length() > 0) {
            lastRecipient = name;
            lastNumber = number == null ? "" : number;
            recipientAt = now;
        }
    }

    /** A step that failed: remembered as what to say, and it clears the recipient binding. */
    public void failed(String why, long now) {
        lastFailure = why == null ? "" : why;
        lastFailureAt = now;
        lastRecipient = "";
        lastNumber = "";
        recipientAt = 0;
    }

    /**
     * Who «تاني» or «ابعتله كمان» or «اللي قلت عليه» means, or "" when the app must ask.
     *
     * <p>The pronouns are read by {@link PronounTarget}, not by a substring list: «هم» is never one person, and
     * «ابعتلي» is him, so both ask. Only the repeat words («تاني»، «كمان») are matched here, because they are not
     * pronouns at all.
     */
    public String recipientFor(String said, long now) {
        String who = PronounTarget.of(said);
        if (PronounTarget.THEM.equals(who) || PronounTarget.ME.equals(who)) return "";
        String w = NameSlot.norm(said);
        if (w.length() == 0) return "";
        boolean refers = who.length() > 0
                || w.contains("تاني") || w.contains("تانى") || w.contains("كمان")
                || w.contains("اللي قلت عليه") || w.contains("اللي قلتله") || w.contains("نفسه");
        if (!refers) return "";
        if (lastRecipient.length() == 0) return "";
        if (now - recipientAt > RECIPIENT_TTL_MS) return "";   // stale: ask, never assume
        return lastRecipient;
    }

    /** Forget anything that names a person once the window has passed. Called on every turn. */
    public void expire(long now) {
        if (lastRecipient.length() > 0 && now - recipientAt > PERSON_TTL_MS) {
            lastRecipient = "";
            lastNumber = "";
            recipientAt = 0;
        }
        if (lastFailure.length() > 0 && now - lastFailureAt > PERSON_TTL_MS) {
            lastFailure = "";
        }
    }

    /** The state as it may be shown to him and stored: no numbers, no message bodies. */
    public String describe() {
        if (lastRecipient.length() == 0 && lastVerb.length() == 0) return "مفيش مهمة جارية";
        StringBuilder sb = new StringBuilder();
        if (lastVerb.length() > 0) sb.append("آخر حاجة: ").append(lastVerb);
        if (lastTarget.length() > 0) sb.append(" ").append(lastTarget);
        if (lastRecipient.length() > 0) sb.append(" — مع ").append(lastRecipient);
        return sb.toString();
    }
}
