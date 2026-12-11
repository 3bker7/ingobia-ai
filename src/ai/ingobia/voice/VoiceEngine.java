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
        if (!networkFallback && Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)) {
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
        if (whisperFailures < 2 && whisperUsable(ctx)) {
            startWhisper();
            return;
        }
        if (!allowGoogle(ctx)) {
            listener.onListening(false);
            listener.onProblem("محتاج ننزّل الحزمة");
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
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !networkFallback);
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
        ui.postDelayed(watchdog, 25000L);
        Thread t = new Thread(new Runnable() {
            public void run() {
                if (!openModel(ctx)) {
                    whisperFailures++;
                    failedPackAt = Pack.modelFile(ctx).lastModified();
                    whisperProblem("الحزمة فيها مشكلة");
                    return;
                }
                if (SpeechGate.muted()) { whisperProblem("استنى"); return; }
                final short[] pcm = Recorder.capture(7000);
                if (SpeechGate.muted()) { whisperProblem("استنى لما أخلص كلام"); return; }
                if (pcm == null) {
                    whisperProblem("مسمعتش حاجة، جرب تاني");
                    return;
                }
                final String text = transcribe(ctx, pcm);
                ui.post(new Runnable() {
                    public void run() {
                        busy = false;
                        ui.removeCallbacks(watchdog);
                        if (text == null || text.trim().length() == 0) {
                            listener.onListening(false);
                            listener.onProblem("مش سامعك");
                            return;
                        }
                        ArrayList<String> one = new ArrayList<String>();
                        one.add(text.trim());
                        listener.onPartial(text.trim());
                        listener.onResults(one);       // the result arrives while the session is still open
                        listener.onListening(false);
                    }
                });
            }
        });
        t.setDaemon(true);
        t.start();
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
