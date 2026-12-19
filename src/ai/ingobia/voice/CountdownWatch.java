package ai.ingobia.voice;

import android.app.Activity;
import android.os.Handler;
import android.widget.TextView;

/**
 * A timer a man can see and hear.
 *
 * <p>Ahmed's decision, 19 December: the screens that keep a timer keep it only if it is shown and said. This ticks
 * the seconds on a line on the screen, says one warning ten seconds before the end, and says what happened when it
 * closes - then runs the screen's own close.
 *
 * <p>It is one class so three screens cannot drift apart: the words come from {@link Countdown} and the timing from
 * one place.
 */
public final class CountdownWatch {

    private CountdownWatch() { }

    public static void start(final Activity a, final Handler handler, final TextView line, final long totalMs,
                             final Runnable close) {
        if (line == null || handler == null) return;
        final long end = System.currentTimeMillis() + totalMs;
        final boolean[] warned = {false};
        handler.postDelayed(new Runnable() {
            public void run() {
                long left = end - System.currentTimeMillis();
                if (left <= 0) {
                    line.setText(Countdown.done());
                    Speak.say(a, Countdown.done());
                    // the words are said before the screen goes, so the close is never a silence
                    handler.postDelayed(close, 1400L);
                    return;
                }
                line.setText(Countdown.line(Countdown.secondsLeft(left)));
                if (left <= Countdown.WARN_AT_MS && !warned[0]) {
                    warned[0] = true;
                    Speak.say(a, Countdown.warn());
                }
                handler.postDelayed(this, 1000L);
            }
        }, 0L);
    }
}
