package ai.ingobia.voice;

import android.os.Handler;
import android.os.Looper;

/**
 * The first 200 ms, which cost nothing and are the difference between "working" and "frozen".
 *
 * The moment his sentence ends, something on screen must acknowledge it, before any work starts. Then, while
 * the work runs, the line must change at least every 400 ms: a screen that has not moved for longer than that
 * reads as a freeze, even when the app is busy doing exactly what he asked.
 *
 * Static text only. No spinner, no animation: on a Helios P22 a spinner redraws at sixty frames a second while
 * the same CPU is decoding audio, which is the freeze being described, drawn by us.
 */
public final class Ack {

    public static final long REPEAT_MS = 400L;

    /** Present tense, short, and never a promise about the outcome. */
    public static final String[] LINES = {
            "سامعك…", "بفهم الطلب…", "بشوف الشاشة…", "بجرّب أنفّذ…", "لسه معاك…"
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private int step = 0;
    private boolean stopped = false;

    public interface Listener {
        void onLine(String line);
    }

    public Ack(Listener l) {
        listener = l;
    }

    /** The line for a step of the wait. Pure, so the wording can be tested without a phone. */
    public static String line(int step) {
        if (step < 0) return LINES[0];
        return LINES[step % LINES.length];
    }

    /** Starts now: the first line lands immediately, before the work that follows it. */
    public void start() {
        stopped = false;
        step = 0;
        handler.post(new Runnable() {
            public void run() {
                if (stopped) return;
                if (listener != null) listener.onLine(line(step));
                step++;
                handler.postDelayed(this, REPEAT_MS);
            }
        });
    }

    /** The work has an answer: stop, and let the real line take over. */
    public void stop() {
        stopped = true;
        handler.removeCallbacksAndMessages(null);
    }

    public boolean running() {
        return !stopped;
    }
}
