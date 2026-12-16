package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.os.Bundle;

import java.util.ArrayList;

/**
 * The phone's own recogniser, as the second ear.
 *
 * <p>Ahmed's rule: the downloaded pack hears him; the phone's recogniser is an option beside it, never the base.
 * It is used only when the pack is not there, and it asks for the on-device engine when the phone has one, so a
 * phone that can hear offline does. What it cannot promise is that the phone honours that: the flag is a request,
 * so the sentence he hears is built from what the phone says it can do, never from what we hoped.
 *
 * <p>Nothing here understands or writes words. It turns his voice into text, which is what he allowed.
 */
public final class GoogleEar {

    private GoogleEar() { }

    public interface Heard {
        /** The sentence, and whether the phone's own offline engine was the one asked for. */
        void onText(String text, boolean onDevice);
        void onProblem(String why);
        void onPartial(String text);
    }

    public static boolean available(Context c) {
        try { return SpeechRecognizer.isRecognitionAvailable(c); } catch (Throwable t) { return false; }
    }

    /** True when this phone says it can recognise without the network. Android 12 and up. */
    public static boolean onDevice(Context c) {
        if (Build.VERSION.SDK_INT < 31) return false;
        try { return SpeechRecognizer.isOnDeviceRecognitionAvailable(c); } catch (Throwable t) { return false; }
    }

    /**
     * One utterance. Must be called from the main thread; the callbacks land there too. The caller keeps the
     * returned recogniser and calls {@link #stop} on it, or lets the session end on its own.
     */
    public static SpeechRecognizer start(Context c, String language, final Heard h) {
        SpeechRecognizer r;
        try { r = SpeechRecognizer.createSpeechRecognizer(c); } catch (Throwable t) { h.onProblem("سماعة التليفون مش راضية تفتح"); return null; }
        final boolean offline = onDevice(c);
        r.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle b) { }
            public void onBeginningOfSpeech() { }
            public void onRmsChanged(float v) { }
            public void onBufferReceived(byte[] b) { }
            public void onEndOfSpeech() { }
            public void onEvent(int t, Bundle b) { }
            public void onPartialResults(Bundle b) {
                String t = first(b);
                if (t.length() > 0) h.onPartial(t);
            }
            public void onResults(Bundle b) {
                String t = first(b);
                if (t.length() == 0) h.onProblem("سمعت صوت ومفهمتش كلام");
                else h.onText(t, offline);
            }
            public void onError(int code) { h.onProblem(why(code)); }
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language == null || language.length() == 0 ? "ar-EG" : language);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        // a request, not a promise: the phone decides, and what he is told is built from onDevice() above
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        try { r.startListening(i); } catch (Throwable t) { h.onProblem("سماعة التليفون مش قادرة تسمع"); return r; }
        return r;
    }

    public static void stop(SpeechRecognizer r) {
        if (r == null) return;
        try { r.stopListening(); } catch (Throwable ignored) { }
        try { r.destroy(); } catch (Throwable ignored) { }
    }

    private static String first(Bundle b) {
        if (b == null) return "";
        ArrayList<String> list = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (list == null || list.isEmpty()) return "";
        String t = list.get(0);
        return t == null ? "" : t.trim();
    }

    /** What went wrong, in words he can act on. */
    static String why(int code) {
        switch (code) {
            case SpeechRecognizer.ERROR_AUDIO: return "الصوت مقطوع";
            case SpeechRecognizer.ERROR_CLIENT: return "سماعة التليفون اتلغت";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "محتاج إذن المايك";
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "سماعة التليفون محتاجة نت ومفيش نت";
            case SpeechRecognizer.ERROR_NO_MATCH: return "مسمعتش كلام مفهوم";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY: return "سماعة التليفون مشغولة";
            case SpeechRecognizer.ERROR_SERVER: return "سماعة التليفون وقعت";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: return "مفيش كلام";
            default: return "سماعة التليفون وقفت";
        }
    }
}
