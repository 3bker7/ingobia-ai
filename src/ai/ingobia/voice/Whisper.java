package ai.ingobia.voice;

/** Thin bridge to the on-device Whisper engine (arm64). Loads lazily so a missing library is harmless. */
public final class Whisper {

    private static boolean loaded;
    private static String lastError = "";

    private Whisper() { }

    private static synchronized boolean load() {
        if (loaded) return true;
        try {
            System.loadLibrary("ingobia_whisper");
            loaded = true;
            lastError = "";
        } catch (Throwable t) {
            loaded = false;
            String m = t.getMessage();
            lastError = t.getClass().getSimpleName() + (m == null ? "" : ": " + m);
        }
        return loaded;
    }

    public static boolean available() { return load(); }

    /** Why the engine would not load, in the words the log needs. */
    public static String lastError() { return lastError == null ? "" : lastError; }

    private static String openedPath;

    /** Loading the model costs a second and 30 MB of memory, so it happens once per path. */
    public static synchronized boolean open(String modelPath) {
        if (!load()) return false;
        if (modelPath != null && modelPath.equals(openedPath)) return true;
        try {
            boolean ok = nativeInit(modelPath) == 1;
            openedPath = ok ? modelPath : null;
            return ok;
        } catch (Throwable t) {
            openedPath = null;
            return false;
        }
    }

    public static synchronized String transcribe(short[] pcm, String language) {
        if (!load() || pcm == null || pcm.length == 0) return null;
        try {
            return nativeTranscribe(pcm, pcm.length, language);
        } catch (Throwable t) {
            return null;
        }
    }

    public static synchronized void close() {
        openedPath = null;
        if (!load()) return;
        try { nativeFree(); } catch (Throwable ignored) { }
    }

    private static native int nativeInit(String modelPath);
    private static native String nativeTranscribe(short[] pcm, int length, String language);
    private static native void nativeFree();
}
