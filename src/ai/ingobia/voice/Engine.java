package ai.ingobia.voice;

/**
 * The one way speech becomes text in this app. A streaming engine hands back the words while the
 * owner is still talking; a batch engine keeps the audio and answers at the end. Nothing here picks
 * an engine and nothing falls back to another one: Engines decides, says which one it chose, and if
 * that engine cannot run the screen says so instead of quietly listening with a different one.
 */
public interface Engine {

    /** Short id used in the log and in settings: vosk, whisper, google. */
    String name();

    /** What the owner reads on the screen: «محلي (Vosk)». */
    String label();

    /** True when partial words arrive while he is still talking. */
    boolean streaming();

    /** Opens the engine. False means it cannot run here, and lastError() says why in plain words. */
    boolean open();

    /** One block of 16 kHz mono PCM16, count samples. Cheap: the caller feeds it on its own thread. */
    void feed(short[] pcm, int count);

    /** The same block as raw little-endian PCM16 bytes, which is exactly what the microphone reads. */
    void feed(byte[] pcm16, int samples);

    /** The words heard so far, best effort, never null. */
    String partial();

    /** Ends the turn and returns the final text, or "" when nothing was understood. */
    String finish();

    /** Throws away whatever was heard. */
    void cancel();

    /** Frees the native model. Safe to call twice. */
    void close();

    /** The plain-words reason the last open() or finish() failed, or "". */
    String lastError();
}
