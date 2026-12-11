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

    public static void say(Context c, String text) {
        if (text == null || text.trim().length() == 0) return;
        init(c);
        if (broken) return;
        try {
            if (!ready) { pending = text; return; }
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ingobia");
        } catch (Throwable ignored) { }
    }

    public static void stop() {
        try { if (tts != null) tts.stop(); } catch (Throwable ignored) { }
    }
}
