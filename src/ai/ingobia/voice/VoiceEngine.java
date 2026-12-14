package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns speech into text with the app's own downloaded model. There is one path: the Whisper pack on the phone.
 *
 * <p>There used to be a second one here, the phone's own recogniser with a network fallback, and it was removed on
 * 14 December 2026 (row 122): its setup method had no caller, so it never ran, and its own comment three lines
 * below said there was no network recogniser in this app at all. A path that would have sent a recording of his
 * voice off the phone the day someone wired it up does not belong in the tree, even unplugged.
 */
public class VoiceEngine {

    public interface Listener {
        void onListening(boolean listening);
        void onResults(List<String> candidates);
        void onProblem(String message);
        void onPartial(String text);
        /** What the engine is doing right now, in plain words, for the line under the microphone. */
        void onStage(String stage);
    }

    private final Context ctx;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private String language = "ar-EG";
    private boolean busy = false;
    private int whisperFailures = 0;
    /**
     * The session counter is process-wide, not per engine. Two engines exist (the always-on service and the
     * home screen), and a per-engine counter made both call themselves session 1: a number that cannot tell
     * one capture from another is how an utterance gets attributed to the wrong session, and how a stale
     * capture is believed. One counter for the process makes every session identity unique and comparable.
     */
    private static final java.util.concurrent.atomic.AtomicInteger SESSIONS =
            new java.util.concurrent.atomic.AtomicInteger(0);
    private volatile int session = 0;
    /** The pack file as it was when the model last refused to load, so a new download is tried again. */
    private long failedPackAt = -1L;

    public VoiceEngine(Context c, Listener l) {
        ctx = c;
        listener = l;
    }

    public int session() { return session; }

    public void setLanguage(String lang) { language = lang; }
    public String getLanguage() { return language; }
    /**
     * The one place the model is opened. The microphone and the «جرّب الموديل» test both come
     * through here, so the test cannot pass on a path the real command does not use.
     */
    public static boolean openModel(Context c) {
        try {
            return Whisper.open(Pack.modelFile(c).getAbsolutePath());
        } catch (Throwable t) {
            return false;
        }
    }

    /** The one place audio is turned into words. Both callers use this exact method. */
    public static String transcribe(Context c, short[] pcm) {
        long t0 = System.currentTimeMillis();
        try {
            return transcribe0(c, pcm);
        } finally {
            // the local model's own time, on this phone, next to the phone recogniser's
            Timing.local(System.currentTimeMillis() - t0);
        }
    }

    private static String transcribe0(Context c, short[] pcm) {
        if (pcm == null || pcm.length == 0) return null;
        if (!openModel(c)) return null;
        return Whisper.transcribe(pcm, "ar");
    }

    /** True when the downloaded pack is in place and the native engine loads. */
    public static boolean whisperUsable(Context c) {
        try {
            return Pack.ready(c) && Whisper.available();
        } catch (Throwable t) {
            return false;
        }
    }

    /** A recogniser that never answers must never leave the screen waiting. */
    private final Runnable watchdog = new Runnable() {
        public void run() {
            if (!busy) return;
            busy = false;
            listener.onListening(false);
            listener.onProblem("محرك الصوت ماردّش — دوس تاني");
        }
    };

    public void start() {
        if (busy) return;
        session = SESSIONS.incrementAndGet();
        if (SpeechGate.muted()) {
            listener.onListening(false);
            listener.onProblem("استنى");
            return;
        }
        if (whisperFailures >= 2 && Pack.modelFile(ctx).lastModified() != failedPackAt) {
            whisperFailures = 0;   // the pack was downloaded or repaired: give the model another go
        }
        boolean havePack = Pack.ready(ctx);
        boolean haveLib = Whisper.available();
        if (whisperFailures < 2 && havePack && haveLib) {
            startWhisper();
            return;
        }
        // his rule, in code: no audio leaves the phone, so there is no network recogniser here at all.
        // Without the pack there is nothing to hear him with, and the app says exactly that instead.
        listener.onListening(false);
        if (!haveLib) {
            Trail.add(ctx, "المكتبة مش موجودة — " + Whisper.lastError());
            listener.onProblem("الموديل مش قادر يشتغل");
        } else if (!havePack) {
            listener.onProblem("محتاج ننزّل الحزمة");
        } else {
            Trail.add(ctx, "الموديل فشل " + whisperFailures + " مرات — مش هجرب تاني في الجلسة دي");
            listener.onProblem("الحزمة فيها مشكلة");
        }
    }

    private void startWhisper() {
        Speak.stop();
        busy = true;
        listener.onListening(true);
        ui.removeCallbacks(watchdog);
        ui.postDelayed(watchdog, 40000L);
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    if (!Whisper.available()) {
                        Trail.add(ctx, "الموديل: المكتبة مش موجودة — " + Whisper.lastError());
                        whisperProblem("الموديل مش قادر يشتغل");
                        return;
                    }
                    if (SpeechGate.muted()) { whisperProblem("استنى"); return; }
                    // the microphone comes first: opening the model takes seconds on a small phone and
                    // he starts talking the moment he taps, so the words must be caught before anything else
                    stage("المايك بيسمع");
                    Recorder.Result rec = Recorder.capture(6000);
                    if (!rec.ok()) {
                        Trail.add(ctx, "المايك (" + rec.source + "): " + rec.why
                                + " — أقصى قيمة " + rec.peak + "، " + rec.ms + " مللي");
                        stage("سجلت " + rec.ms + " مللي — " + rec.why);
                        whisperProblem(rec.why == null ? "مش سامعك" : rec.why);
                        return;
                    }
                    Trail.add(ctx, "المايك (" + rec.source + "): " + rec.pcm.length + " عينة، أقصى قيمة "
                            + rec.peak + "، " + rec.ms + " مللي");
                    if (!openModel(ctx)) {
                        whisperFailures++;
                        failedPackAt = Pack.modelFile(ctx).lastModified();
                        Trail.add(ctx, "الموديل: فتح الحزمة فشل — " + Pack.modelFile(ctx).getAbsolutePath());
                        stage("سجلت " + rec.ms + " مللي — الموديل مش قادر يفتح الحزمة");
                        whisperProblem("الحزمة فيها مشكلة");
                        return;
                    }
                    stage("سجلت " + rec.ms + " مللي، أقصى صوت " + rec.peak + " — الموديل بيحوّل");
                    long t0 = System.currentTimeMillis();
                    final String text = transcribe(ctx, rec.pcm);
                    final long took = System.currentTimeMillis() - t0;
                    if (text == null) {
                        Trail.add(ctx, "الموديل: مردّش نتيجة بعد " + took + " مللي");
                        stage("سجلت " + rec.ms + " مللي — الموديل مردّش حاجة بعد " + took + " مللي");
                        whisperProblem("الموديل مش قادر يقرا الصوت");
                        return;
                    }
                    final String clean = text.trim();
                    Trail.add(ctx, "الموديل: " + took + " مللي — «" + (clean.length() == 0 ? "فاضي" : clean) + "»");
                    stage("سجلت " + rec.ms + " مللي (أقصى صوت " + rec.peak + ") — الموديل " + took
                            + " مللي — «" + (clean.length() == 0 ? "فاضي" : clean) + "»");
                    ui.post(new Runnable() {
                        public void run() {
                            busy = false;
                            ui.removeCallbacks(watchdog);
                            if (clean.length() == 0) {
                                listener.onListening(false);
                                Trail.add(ctx, "القرار: رفض — الموديل رجع فاضي");
                                listener.onProblem("مش سامعك");
                                return;
                            }
                            ArrayList<String> one = new ArrayList<String>();
                            one.add(clean);
                            listener.onPartial(clean);
                            listener.onResults(one);       // the result arrives while the session is still open
                            listener.onListening(false);
                        }
                    });
                } catch (Throwable t) {
                    String m = t.getMessage();
                    Trail.add(ctx, "السماع وقع: " + t.getClass().getSimpleName() + (m == null ? "" : ": " + m));
                    whisperProblem("حصلت مشكلة في الصوت — افتح «ادخل جوا» وشوف اللوج");
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    /** Says what stage the engine is at, so the screen can show it under the microphone. */
    private void stage(final String s) {
        ui.post(new Runnable() {
            public void run() { listener.onStage(s); }
        });
    }

    private void whisperProblem(final String msg) {
        ui.post(new Runnable() {
            public void run() {
                busy = false;
                ui.removeCallbacks(watchdog);
                listener.onListening(false);
                listener.onProblem(msg);
            }
        });
    }

    public void stop() {
        ui.removeCallbacks(watchdog);
        busy = false;
        listener.onListening(false);
    }

    public void destroy() {
        ui.removeCallbacks(watchdog);
        busy = false;
    }
}
