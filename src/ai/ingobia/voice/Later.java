package ai.ingobia.voice;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The way work leaves the thread that draws, and the way an answer comes back to it.
 *
 * Row 36 of the plan: the app must not freeze while it executes a command on a weak phone. The measured tree
 * read is 13 to 20 ms at p50, so the average is not the problem - a person feels the one long block, not the
 * mean. The long blocks are the ones that talk to something else: the contacts provider, the package manager,
 * a shared-preferences commit that waits for the disk. Those are all IPC or disk, and any of them can take a
 * hundred milliseconds on this phone while the screen is not drawing.
 *
 * One background thread, in order, is enough: commands are executed one at a time anyway, and two half-orders
 * of his log lines would be worse than a small delay. Nothing here decides anything; it only moves a Runnable
 * and posts the result back, so the caller keeps its own ordering - the work happens first, the screen opens
 * after it, never before.
 */
public final class Later {

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Later() { }

    /** Runs off the drawing thread, in the order it was handed over. */
    public static void off(Runnable r) {
        if (r != null) POOL.execute(r);
    }

    /** Runs back on the drawing thread, in the order it was posted. */
    public static void main(Runnable r) {
        if (r != null) MAIN.post(r);
    }

    /** True when the caller is the thread that draws, which is the one that must never block. */
    public static boolean onMain() {
        Looper me = Looper.myLooper();
        return me != null && me == Looper.getMainLooper();
    }
}
