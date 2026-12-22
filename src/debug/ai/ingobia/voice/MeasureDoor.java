package ai.ingobia.voice;

/**
 * The measurement door - compiled into a measurement build only, never into the one that is published.
 *
 * <p>It exists because the home screen is exported (it is the icon he presses), and a device run has to be able to ask
 * the app to say a sentence, to walk the corpus, or to take a number off the real accessibility service. Everything it
 * does is what the app already does for him: the sentence goes through {@link Listen#say}, the corpus goes through the
 * same door, and the numbers are read from the real service.
 *
 * <p>Two rules from main's reviews, 22 December, and they are why this file is in src/debug:
 *
 * <ul>
 *   <li><b>no door in the published build.</b> {@code src/ai/ingobia/voice/MeasureDoor.java} is the release build's
 *       whole door: it returns false. A token in an APK is a lock with the key in the same box;</li>
 *   <li><b>a refused ask changes nothing.</b> The token is still checked here, because a measurement build also runs
 *       on a phone where another app could send an intent, and the answer decides whether the elder screen is skipped:
 *       a request with no token must leave the screen exactly as it was.</li>
 * </ul>
 */
public final class MeasureDoor {

    private MeasureDoor() { }

    /** True when this activity accepted a measurement ask, so the elder screen must not take over. */
    public static boolean ask(Home home) {
        if (home == null) return false;
        android.content.Intent intent = home.getIntent();
        String what = intent == null ? null : intent.getStringExtra("measure");
        if (what == null || what.length() == 0) return false;
        // the token is generated for this build and compiled in; an ask without it is refused and the app carries on
        // exactly as if nothing was asked
        String token = intent.getStringExtra("token");
        if (!BuildToken.VALUE.equals(token) || "unset".equals(BuildToken.VALUE)) {
            android.util.Log.i("INGOBIA_MEASURE", "refused: the ask did not carry this build's token");
            return false;
        }
        // the strip's own drag lives on the home screen, because it moves that screen's view
        if ("strip".equalsIgnoreCase(what.trim())) {
            home.driveStrip();
            return true;
        }
        // the corpus, row by row, on the phone: the rows are the held-out set, said the way he says them, and the
        // file it writes is the evidence. The paths are the app's own, never the intent's.
        if ("corpus".equalsIgnoreCase(what.trim())) {
            java.io.File dir = home.getExternalFilesDir(null);
            if (dir == null) {
                android.util.Log.i("INGOBIA_CORPUS", "no external files directory: nothing to measure");
                return true;
            }
            java.io.File in = new java.io.File(dir, Measure.CORPUS_IN);
            java.io.File out = new java.io.File(dir, Measure.CORPUS_OUT);
            int from = number(intent.getStringExtra("from"), 0);
            int max = number(intent.getStringExtra("max"), 100000);
            int budget = number(intent.getStringExtra("budget"), 600);
            android.util.Log.i("INGOBIA_CORPUS", "asked in=" + in.getName() + " out=" + out.getName()
                    + " from=" + from + " max=" + max + " budget=" + budget);
            Measure.corpus(home, in.getAbsolutePath(), out.getAbsolutePath(), from, max, budget);
            return true;
        }
        // a sentence driven from adb through the service's own door, exactly as the elder screen hands it over
        if ("turns".equalsIgnoreCase(what.trim())) {
            String said = intent.getStringExtra("said");
            boolean hasSentence = said != null && said.trim().length() > 0;
            android.util.Log.i("INGOBIA_MEASURE", "turns asked hasSentence=" + hasSentence);
            if (hasSentence) {
                try {
                    int before = -1;
                    try { before = RecordStore.read(home).size(); } catch (Throwable ignored) { }
                    android.util.Log.i("INGOBIA_STORE", "before " + before + " rows");
                    Listen.say(home, said, true);
                    android.util.Log.i("INGOBIA_MEASURE", "turns dispatched");
                } catch (Throwable t) {
                    SafeLog.add("MEASURE", "FAILED");
                    android.util.Log.i("INGOBIA_MEASURE", "turns failed " + t.getClass().getSimpleName());
                }
            }
            return true;
        }
        // the app's own stop codes, printed so a device job can put them in its artifact
        if ("safelog".equalsIgnoreCase(what.trim())) {
            for (String line : SafeLog.lines(SafeLog.MAX)) android.util.Log.i("INGOBIA-SAFELOG", line);
            android.util.Log.i("INGOBIA-SAFELOG", "done count=" + SafeLog.count());
            return true;
        }
        // the device numbers: what it costs to read the screen, to make a gesture, to ask the package manager
        final String mode = what;
        android.util.Log.i(Measure.TAG, "asked mode=" + mode);
        final Home h = home;
        new Thread(new Runnable() {
            public void run() {
                try { Thread.sleep(3000); } catch (InterruptedException ignored) { }
                try {
                    android.accessibilityservice.AccessibilityService svc = WhatsAppStatusService.instance();
                    MeasureMode plan = Measure.forMode(mode);
                    if (plan.apps) Measure.apps(h);
                    if (plan.tree) Measure.tree(svc, 15);
                    if (plan.gesture) Measure.gesture(svc, 5);
                    if (plan.tree) Measure.tree(svc, 15);
                    android.util.Log.i(Measure.TAG, "done mode=" + mode);
                } catch (Throwable t) {
                    android.util.Log.i(Measure.TAG, "failed mode=" + mode + " " + t.getClass().getSimpleName());
                }
            }
        }, "ingobia-measure").start();
        return true;
    }

    /** A number from an intent extra, or the default when it is missing or not a number. */
    static int number(String s, int fallback) {
        try { return s == null || s.trim().length() == 0 ? fallback : Integer.parseInt(s.trim()); }
        catch (Throwable t) { return fallback; }
    }
}
