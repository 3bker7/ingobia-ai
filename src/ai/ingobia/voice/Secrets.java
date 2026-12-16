package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The «سر» button on the recording screen: the moment the phone stops keeping what he types.
 *
 * <p>Ahmed, 16 December, final: he presses «سر» before he types the password. From that press the engine ignores the
 * typing events in that field - it records that there <em>is</em> a typing step there, and never the value - and the
 * recording pauses until he presses «كمّل». The pause is during recording only, and it is not a fault.
 *
 * <p>No automatic detection and no guessing: `isPassword` is a fallback marker for when the button was not pressed, not
 * the rule. What the engine knows is the step; what the vault holds is the value.
 */
public final class Secrets {

    /** What the recording is doing right now. */
    public static final String RECORDING = "RECORDING";
    public static final String HOLDING = "HOLDING";       // waiting for «كمّل» after a secret field

    /** One event the recorder saw, reduced to what it is allowed to keep. */
    public static final class Event {
        public final String field;     // the field the event belongs to
        public final String kind;      // TYPE or TAP
        public final String value;     // the text, or "" when it must not be kept
        public final boolean kept;     // whether the value was kept at all
        Event(String field, String kind, String value, boolean kept) {
            this.field = field; this.kind = kind; this.value = value; this.kept = kept;
        }
    }

    private final List<Event> events = new ArrayList<Event>();
    private final List<String> secretFields = new ArrayList<String>();
    private String phase = RECORDING;
    private String holdingField = "";

    /** He pressed «سر» on this field: nothing typed in it is kept from here on. */
    public void pressSecret(String field) {
        if (field == null || field.length() == 0) return;
        if (!secretFields.contains(field)) secretFields.add(field);
        phase = HOLDING;
        holdingField = field;
    }

    /** He pressed «كمّل»: the recording carries on. */
    public void continueAfter() {
        phase = RECORDING;
        holdingField = "";
    }

    /** Whether the recording is paused waiting for «كمّل». */
    public boolean holding() { return HOLDING.equals(phase); }
    public String phase() { return phase; }
    public String holdingField() { return holdingField; }

    /** Whether this field is one he called a secret. */
    public boolean isSecret(String field) { return field != null && secretFields.contains(field); }

    /**
     * A typing event arrived. In a secret field the value is dropped on the spot - the event that is kept says a typing
     * step happened there and carries no text at all.
     */
    public Event typed(String field, String text) {
        if (isSecret(field)) {
            Event e = new Event(field, "TYPE", "", false);
            events.add(e);
            return e;
        }
        Event e = new Event(field, "TYPE", text == null ? "" : text, true);
        events.add(e);
        return e;
    }

    /** A tap, which carries no secret: the words on the button are on the screen anyway. */
    public Event tapped(String label) {
        Event e = new Event("", "TAP", label == null ? "" : label, true);
        events.add(e);
        return e;
    }

    /** Everything the recorder kept, in order. */
    public List<Event> kept() { return new ArrayList<Event>(events); }

    /** The fields he called secret, in the order he called them. */
    public List<String> secretFields() { return new ArrayList<String>(secretFields); }

    /**
     * Whether anything secret leaked into what was kept. It cannot, by construction - and it is checked anyway, because
     * a rule that is only true by construction is a rule nobody can see working.
     */
    public boolean clean() {
        for (int i = 0; i < events.size(); i++) {
            Event e = events.get(i);
            if (isSecret(e.field) && e.value != null && e.value.length() > 0) return false;
        }
        return true;
    }

    /**
     * The fallback: a field the phone itself marks as a password, when he did not press «سر». The step is recorded as a
     * secret step with no value, exactly as if he had pressed it.
     */
    public void markPasswordField(String field) {
        if (field == null || field.length() == 0) return;
        if (!secretFields.contains(field)) secretFields.add(field);
    }

    /** What the recording says when it is holding: in his words, and no fault in it. */
    public String holdLine() {
        if (!holding()) return "";
        return "واقف عند خانة سر — اكتبها إنت وبعدين دوس «كمّل». مش هسجل اللي بتكتبه";
    }
}
