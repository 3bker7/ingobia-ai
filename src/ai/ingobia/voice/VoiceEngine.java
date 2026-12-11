package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns speech into text. When the downloaded pack is present the on-device Whisper model does it,
 * which is the only path that hears Egyptian Arabic properly on a phone with no Google pack.
 * Otherwise the phone's own recogniser is used, on-device first, then over the network.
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
    private SpeechRecognizer rec;
    private String language = "ar-EG";
    private boolean onDevice = false;
    private boolean busy = false;
    private boolean networkFallback = false;
    private boolean retriedNetwork = false;
    private boolean retriedLanguage = false;
    private int consecutiveErrors = 0;
    private int whisperFailures = 0;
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
    public boolean usingOnDevice() { return onDevice; }

    public static boolean onDeviceAvailable(Context c) {
        try {
            return Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(c);
        } catch (Throwable t) {
            return false;
        }
    }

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
            try { if (rec != null) rec.cancel(); } catch (Throwable ignored) { }
            dropRecogniser();
            listener.onListening(false);
            listener.onProblem("محرك الصوت ماردّش — دوس تاني");
        }
    };

    private void dropRecogniser() {
        try { if (rec != null) rec.destroy(); } catch (Throwable ignored) { }
        rec = null;
    }

    private void buildRecogniser() {
        dropRecogniser();
        // on-device recognition is materially worse for Egyptian Arabic, so it is only used when there is
        // no network to do better with; online, the network recogniser is the one that runs
        boolean online = Net.online(ctx);
        if (!networkFallback && !online && Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)) {
            try {
                rec = SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx);
                onDevice = true;
            } catch (Throwable t) {
                rec = null;
            }
        }
        if (rec == null) {
            rec = SpeechRecognizer.createSpeechRecognizer(ctx);
            onDevice = false;
        }
        // which engine ran goes in the trail, not on the note line, so it never covers what was heard
        Trail.add(ctx, onDevice ? "التعرّف: على الجهاز — مفيش نت" : "التعرّف: أونلاين");
        rec.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p) { listener.onListening(true); }
            public void onBeginningOfSpeech() { }
            public void onRmsChanged(float v) { }
            public void onBufferReceived(byte[] b) { }
            public void onEndOfSpeech() { ui.removeCallbacks(watchdog); listener.onListening(true); }
            public void onError(int e) {
                busy = false;
                ui.removeCallbacks(watchdog);
                listener.onListening(false);
                if (e == 12 || e == 13) {
                    if (!retriedNetwork) {
                        retriedNetwork = true;
                        networkFallback = true;
                        dropRecogniser();
                        listener.onProblem("مفيش حزمة عربي على الجهاز — بسمع أونلاين دلوقتي");
                        start();
                        return;
                    }
                    if (!retriedLanguage && "ar-EG".equals(language)) {
                        retriedLanguage = true;
                        language = "ar";
                        dropRecogniser();
                        listener.onProblem("جربت عربي مصري وفشل — بجرب عربي عادي");
                        start();
                        return;
                    }
                }
                consecutiveErrors++;
                if (consecutiveErrors >= 2) dropRecogniser();
                listener.onProblem(explain(e));
            }
            public void onResults(Bundle b) {
                busy = false;
                ui.removeCallbacks(watchdog);
                ArrayList<String> list = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (list == null || list.isEmpty()) {
                    listener.onListening(false);
                    listener.onProblem("مش سامعك");
                    return;
                }
                consecutiveErrors = 0;
                listener.onResults(new ArrayList<String>(list));   // before the session closes
                listener.onListening(false);
            }
            public void onPartialResults(Bundle b) {
                ArrayList<String> list = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (list != null && !list.isEmpty()) listener.onPartial(list.get(0));
            }
            public void onEvent(int t, Bundle b) { }
        });
    }

    private String explain(int e) {
        switch (e) {
            case SpeechRecognizer.ERROR_AUDIO: return "مشكلة في المايك";
            case SpeechRecognizer.ERROR_CLIENT: return "حصل خطأ في التشغيل، جرب تاني";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "البرنامج محتاج إذن المايك";
            case SpeechRecognizer.ERROR_NETWORK: return "محتاج نت";
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "النت قطع";
            case SpeechRecognizer.ERROR_NO_MATCH: return "مفهمتش الكلام، جرب تاني";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "المحرك مشغول، استنى لحظة";
            case SpeechRecognizer.ERROR_SERVER: return "خدمة الصوت رجعت خطأ";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: return "مسمعتش حاجة";
            case 12: return "مش سامعك";
            case 13: return "مش سامعك";
            default: return "حصل خطأ في الصوت (" + e + ")";
        }
    }

    /** Google's recogniser is off unless the owner turns it on from the technical screen. */
    public static boolean allowGoogle(Context c) {
        try {
            return c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).getBoolean("allow_google", false);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void setAllowGoogle(Context c, boolean on) {
        try {
            c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).edit().putBoolean("allow_google", on).commit();
        } catch (Throwable ignored) { }
    }

    public void start() {
        if (busy) return;
        session++;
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
        if (!allowGoogle(ctx)) {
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
            return;
        }
        try {
            buildRecogniser();
        } catch (Throwable t) {
            listener.onProblem("محرك الصوت مش متاح على الجهاز");
            return;
        }
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language);
        i.putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        // only offline does it prefer the on-device engine, and the note says which one ran
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !Net.online(ctx));
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
        i.putExtra("android.speech.extra.LANGUAGE_SWITCH_ALLOWED", true);
        try {
            rec.startListening(i);
            busy = true;
            ui.removeCallbacks(watchdog);
            ui.postDelayed(watchdog, 12000L);
            listener.onListening(true);
        } catch (Throwable t) {
            listener.onProblem("محرك الصوت مش متاح على الجهاز");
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
        try { if (rec != null) rec.stopListening(); } catch (Throwable ignored) { }
        busy = false;
        listener.onListening(false);
    }

    public void destroy() {
        ui.removeCallbacks(watchdog);
        dropRecogniser();
        busy = false;
    }
}
