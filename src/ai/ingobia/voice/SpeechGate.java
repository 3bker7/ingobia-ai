package ai.ingobia.voice;

/**
 * One rule: the microphone is shut while the app is talking and for a moment after it.
 * Without this the app hears its own announcement («بتكلم محمود») and reads it back as a command.
 */
public final class SpeechGate {

    private static volatile long mutedUntil;
    private static volatile boolean speaking;

    private SpeechGate() { }

    public static void beginSpeaking() {
        speaking = true;
        mutedUntil = System.currentTimeMillis() + 8000L; // hard ceiling while the sentence runs
    }

    public static void endSpeaking(long graceMs) {
        speaking = false;
        mutedUntil = System.currentTimeMillis() + Math.max(600L, graceMs);
    }

    public static boolean muted() {
        return speaking || System.currentTimeMillis() < mutedUntil;
    }

    public static long remainingMs() {
        long left = mutedUntil - System.currentTimeMillis();
        return left < 0 ? 0 : left;
    }

    /** Used by tests and by the screen when it takes the mic back deliberately. */
    public static void reset() {
        speaking = false;
        mutedUntil = 0;
    }
}
