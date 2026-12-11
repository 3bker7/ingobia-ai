package ai.ingobia.voice;

import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.File;
import java.util.List;

/**
 * The on-device engine: Vosk, streaming, listening only for the words the dictionary offered.
 * The unpacked model is big, so it is opened once and shared; the recogniser is per turn and freed
 * when the turn ends. Nothing here decides to use another engine: a failure comes back as a reason.
 */
public final class VoskEngine implements Engine {

    public static final String NAME = "vosk";
    /** One model in RAM at a time, whoever asks. */
    private static Model shared;
    private static String sharedPath = "";
    private static long loadMs = -1;
    /** How many engines hold the shared model right now; the model is only freed when this is zero. */
    private static int live = 0;

    private final File dir;
    private final List<String> phrases;
    private Recognizer rec;
    private final StringBuilder done = new StringBuilder();
    private String partial = "";
    private String error = "";
    private boolean holding;

    public VoskEngine(File modelDir, List<String> phrases) {
        dir = modelDir;
        this.phrases = phrases;
    }

    public String name() { return NAME; }

    public String label() { return "محلي (Vosk)"; }

    public boolean streaming() { return true; }

    /** How long the last model load took, in ms, or -1 when it was already in RAM. */
    public static long lastLoadMs() { return loadMs; }

    /** True when the unpacked model is on disk: the config file and the acoustic model folder. */
    public static boolean ready(File dir) {
        if (dir == null || !dir.isDirectory()) return false;
        if (!new File(dir, "conf/model.conf").isFile()) return false;
        return new File(dir, "am").isDirectory() || new File(dir, "am/final.mdl").isFile();
    }

    public boolean open() {
        error = "";
        if (!ready(dir)) { error = "الحزمة مش موجودة"; return false; }
        try {
            LibVosk.setLogLevel(LogLevel.WARNINGS);
            String path = dir.getAbsolutePath();
            if (shared == null || !path.equals(sharedPath)) {
                closeModel();
                long t0 = System.currentTimeMillis();
                shared = new Model(path);
                sharedPath = path;
                loadMs = System.currentTimeMillis() - t0;
            } else {
                loadMs = -1;
            }
            String g = Grammar.json(phrases);
            rec = g == null ? new Recognizer(shared, 16000f) : new Recognizer(shared, 16000f, g);
            done.setLength(0);
            partial = "";
            if (!holding) { holding = true; synchronized (VoskEngine.class) { live++; } }
            return true;
        } catch (Throwable t) {
            rec = null;
            error = "الموديل مش قادر يفتح (" + t.getClass().getSimpleName() + ")";
            return false;
        }
    }

    public void feed(short[] pcm, int count) {
        if (rec == null || pcm == null || count <= 0) return;
        byte[] bytes = new byte[count * 2];
        for (int i = 0; i < count; i++) {
            bytes[i * 2] = (byte) (pcm[i] & 0xff);
            bytes[i * 2 + 1] = (byte) ((pcm[i] >> 8) & 0xff);
        }
        feed(bytes, count);
    }

    /** The same block as raw little-endian PCM16, which is what the microphone hands over. */
    public void feed(byte[] pcm, int samples) {
        if (rec == null || pcm == null || samples <= 0) return;
        try {
            if (rec.acceptWaveForm(pcm, samples * 2)) {
                String t = Words.field(rec.getResult(), "text");
                if (t.length() > 0) {
                    if (done.length() > 0) done.append(' ');
                    done.append(t);
                }
                partial = "";
            } else {
                String p = Words.field(rec.getPartialResult(), "partial");
                if (p.length() > 0) partial = p;
            }
        } catch (Throwable t) {
            error = "المحرك وقع وهو بيسمع (" + t.getClass().getSimpleName() + ")";
        }
    }

    public String partial() {
        if (partial.length() > 0) return partial;
        return done.toString().trim();
    }

    public String finish() {
        if (rec == null) return done.toString().trim();
        try {
            String t = Words.field(rec.getFinalResult(), "text");
            if (t.length() > 0) {
                if (done.length() > 0) done.append(' ');
                done.append(t);
            }
        } catch (Throwable t) {
            if (error.length() == 0) error = "المحرك مردّش نتيجة (" + t.getClass().getSimpleName() + ")";
        }
        String out = Grammar.clean(done.toString());
        cancel();
        return out;
    }

    public void cancel() {
        partial = "";
        if (rec != null) {
            try { rec.close(); } catch (Throwable ignored) { }
            rec = null;
        }
        if (holding) {
            holding = false;
            synchronized (VoskEngine.class) { if (live > 0) live--; }
        }
    }

    /** True when some engine is still using the shared model, so it must not be freed. */
    public static synchronized boolean inUse() { return live > 0; }

    public void close() { cancel(); }

    public String lastError() { return error; }

    /**
     * Frees the shared model, but never while an engine still holds it: closing it underneath a live
     * Recognizer is a native use-after-free. The caller can try again when nothing is listening.
     */
    public static void closeModel() {
        synchronized (VoskEngine.class) {
            if (live > 0) {
                Diagnostics.add("engine", "vosk", "", 0, "skip", "الموديل مستخدم — مفيش إغلاق");
                return;
            }
        }
        if (shared != null) {
            try { shared.close(); } catch (Throwable ignored) { }
            shared = null;
            sharedPath = "";
        }
    }
}
