package ai.ingobia.voice;

/** Thin bridge to the on-device Whisper engine (arm64). Loads lazily so a missing library is harmless. */
public final class Whisper {

    private static boolean loaded;

    private Whisper() { }

    private static synchronized boolean load() {
        if (loaded) return true;
        try {
            System.loadLibrary("ingobia_whisper");
            loaded = true;
        } catch (Throwable t) {
            loaded = false;
        }
        return loaded;
    }

    public static boolean available() { return load(); }

    public static boolean open(String modelPath) {
        if (!load()) return false;
        try {
            return nativeInit(modelPath) == 1;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String transcribe(short[] pcm, String language) {
        if (!load() || pcm == null || pcm.length == 0) return null;
        try {
            return nativeTranscribe(pcm, pcm.length, language);
        } catch (Throwable t) {
            return null;
        }
    }

    public static void close() {
        if (!load()) return;
        try { nativeFree(); } catch (Throwable ignored) { }
    }

    private static native int nativeInit(String modelPath);
    private static native String nativeTranscribe(short[] pcm, int length, String language);
    private static native void nativeFree();
}
