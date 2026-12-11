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

/** Wraps the phone's own speech recogniser, on-device first, offline preferred. */
public class VoiceEngine {

    public interface Listener {
        void onListening(boolean listening);
        void onResults(List<String> candidates);
        void onProblem(String message);
        void onPartial(String text);
    }

    private final Context ctx;
    private final Listener listener;
    private SpeechRecognizer rec;
    private String language = "ar-EG";
    private boolean onDevice = false;
    private boolean busy = false;
    private boolean ignoreClientError = false;
    private boolean networkFallback = false;
    private boolean retriedNetwork = false;
    private final Handler ui = new Handler(Looper.getMainLooper());

    /** If the recogniser never answers at all, stop waiting instead of looking frozen. */
    private final Runnable watchdog = new Runnable() {
        public void run() {
            if (!busy) return;
            busy = false;
            try { if (rec != null) rec.cancel(); } catch (Throwable ignored) { }
            listener.onListening(false);
            listener.onProblem("محرك الصوت ماردّش — دوس تاني");
        }
    };

    public VoiceEngine(Context c, Listener l) {
        ctx = c;
        listener = l;
    }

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

    private void ensure() {
        if (rec != null) return;
        if (!networkFallback && Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)) {
            rec = SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx);
            onDevice = true;
        } else {
            rec = SpeechRecognizer.createSpeechRecognizer(ctx);
            onDevice = false;
        }
        rec.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p) { listener.onListening(true); }
            public void onBeginningOfSpeech() { }
            public void onRmsChanged(float v) { }
            public void onBufferReceived(byte[] b) { }
            public void onEndOfSpeech() { busy = false; ui.removeCallbacks(watchdog); listener.onListening(false); }
            public void onError(int e) {
                busy = false;
                ui.removeCallbacks(watchdog);
                listener.onListening(false);
                if (e == SpeechRecognizer.ERROR_CLIENT && ignoreClientError) {
                    ignoreClientError = false;
                    return;
                }
                if ((e == 12 || e == 13) && onDevice && !retriedNetwork) {
                    retriedNetwork = true;
                    networkFallback = true;
                    try { if (rec != null) rec.destroy(); } catch (Throwable ignored) { }
                    rec = null;
                    listener.onProblem("العربي أوفلاين مش متسطب على التليفون — بسمع أونلاين دلوقتي");
                    start();
                    return;
                }
                listener.onProblem(explain(e));
            }
            public void onResults(Bundle b) {
                busy = false;
                ui.removeCallbacks(watchdog);
                listener.onListening(false);
                ArrayList<String> list = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (list == null || list.isEmpty()) {
                    listener.onProblem("مسمعتش حاجة، جرب تاني");
                    return;
                }
                listener.onResults(new ArrayList<String>(list));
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
            case SpeechRecognizer.ERROR_NETWORK: return "المحرك محتاج نت — شوف إعدادات المايك";
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "النت قطع";
            case SpeechRecognizer.ERROR_NO_MATCH: return "مفهمتش الكلام، جرب تاني";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "المحرك مشغول، استنى لحظة";
            case SpeechRecognizer.ERROR_SERVER: return "خدمة الصوت رجعت خطأ";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: return "مسمعتش حاجة";
            case 12: return "محرك الجهاز مش بيفهم اللغة دي أوفلاين";
            case 13: return "اللغة دي مش منزّلة على الجهاز";
            default: return "حصل خطأ في الصوت (" + e + ")";
        }
    }

    public void start() {
        ensure();
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language);
        i.putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
        i.putExtra("android.speech.extra.LANGUAGE_SWITCH_ALLOWED", true);
        if (busy) {
            ignoreClientError = true;
            try { rec.cancel(); } catch (Throwable ignored) { }
        }
        try {
            rec.startListening(i);
            busy = true;
            ui.removeCallbacks(watchdog);
            ui.postDelayed(watchdog, 15000L);
            listener.onListening(true);
        } catch (Throwable t) {
            listener.onProblem("محرك الصوت مش متاح على الجهاز");
        }
    }

    public void stop() {
        ui.removeCallbacks(watchdog);
        try { if (rec != null) rec.stopListening(); } catch (Throwable ignored) { }
        busy = false;
        listener.onListening(false);
    }

    public void destroy() {
        ui.removeCallbacks(watchdog);
        try { if (rec != null) rec.destroy(); } catch (Throwable ignored) { }
        rec = null;
    }
}
