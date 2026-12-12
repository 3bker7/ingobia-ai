package ai.ingobia.voice;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

/** Speaks short lines with Android's own Arabic voice. Stays silent if the phone has no Arabic voice. */
public final class Speak {

    private static TextToSpeech tts;
    private static boolean ready;
    private static boolean broken;
    private static String pending;

    private Speak() { }

    private static void init(Context c) {
        if (tts != null || broken) return;
        try {
            tts = new TextToSpeech(c.getApplicationContext(), new TextToSpeech.OnInitListener() {
                public void onInit(int status) {
                    if (status != TextToSpeech.SUCCESS) { broken = true; return; }
                    try {
                        int r = tts.setLanguage(new Locale("ar"));
                        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                            int r2 = tts.setLanguage(new Locale("ar", "EG"));
                            if (r2 == TextToSpeech.LANG_MISSING_DATA || r2 == TextToSpeech.LANG_NOT_SUPPORTED) {
                                broken = true;
                                return;
                            }
                        }
                        ready = true;
                        tts.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {
                            public void onStart(String id) { SpeechGate.beginSpeaking(); }
                            public void onDone(String id) { SpeechGate.endSpeaking(1400); }
                            public void onError(String id) { SpeechGate.endSpeaking(800); }
                        });
                        if (pending != null) {
                            String p = pending;
                            pending = null;
                            tts.speak(p, TextToSpeech.QUEUE_FLUSH, null, "ingobia");
                        }
                    } catch (Throwable t) {
                        broken = true;
                    }
                }
            });
        } catch (Throwable t) {
            broken = true;
        }
    }

    /** When the app last spoke: a retry that would otherwise hear its own voice waits for this to clear. */
    private static volatile long lastSaidAt = 0L;

    public static long lastSaidAt() { return lastSaidAt; }

    public static void say(Context c, String rawText) {
        lastSaidAt = System.currentTimeMillis();
        if (rawText == null || rawText.trim().length() == 0) return;
        String text = Say.safe(rawText);
        init(c);
        if (broken) { SpeechGate.endSpeaking(1200); return; }
        try {
            if (!ready) { pending = text; SpeechGate.beginSpeaking(); return; }
            SpeechGate.beginSpeaking();
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ingobia");
        } catch (Throwable t) {
            SpeechGate.endSpeaking(800);
        }
    }

    private static final String[] DIGITS = {"صفر", "واحد", "اتنين", "تلاتة", "أربعة", "خمسة", "ستة", "سبعة", "تمانية", "تسعة"};

    /** Reads a phone number digit by digit so the voice never guesses a number. */
    public static String digits(String number) {
        if (number == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < number.length(); i++) {
            char ch = number.charAt(i);
            if (ch >= '0' && ch <= '9') {
                if (sb.length() > 0) sb.append(' ');
                sb.append(DIGITS[ch - '0']);
            }
        }
        return sb.toString();
    }

    public static void stop() {
        try { if (tts != null) tts.stop(); } catch (Throwable ignored) { }
    }
}
