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

    /** True once the phone was asked and had no Arabic voice at all: the screen must say so, not stay silent. */
    private static boolean noArabic;

    /**
     * Picks the voice: Egyptian Arabic first, then any Arabic voice the phone has, and nothing else. Returns false
     * when there is no Arabic voice at all, which is the case the screen has to say out loud instead of going quiet.
     */
    private static boolean chooseVoice() {
        if (tts == null) return false;
        int r = tts.setLanguage(new Locale("ar", "EG"));
        if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) return true;
        r = tts.setLanguage(new Locale("ar"));
        if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) return true;
        // any installed Arabic voice, whatever region it names
        try {
            for (Locale l : Locale.getAvailableLocales()) {
                if (!"ar".equals(l.getLanguage())) continue;
                int q = tts.setLanguage(l);
                if (q != TextToSpeech.LANG_MISSING_DATA && q != TextToSpeech.LANG_NOT_SUPPORTED) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    /** Whether this phone has an Arabic voice at all. False also when it has not been asked yet and cannot. */
    public static boolean hasArabic(Context c) {
        init(c);
        if (ready) return true;
        if (broken && noArabic) return false;
        return ready;
    }

    /** What to put on a screen when the phone cannot speak Arabic: a sentence, not silence. */
    public static final String NO_VOICE_LINE = "التليفون ده مالوش صوت عربي — الكلام مكتوب قدامك، ولو عايز تسمعه زوّد صوت عربي من إعدادات التليفون";

    private static void init(Context c) {
        if (tts != null || broken) return;
        try {
            tts = new TextToSpeech(c.getApplicationContext(), new TextToSpeech.OnInitListener() {
                public void onInit(int status) {
                    if (status != TextToSpeech.SUCCESS) { broken = true; return; }
                    try {
                        // he speaks Egyptian Arabic, so the Egyptian voice is asked for first and MSA is the
                        // fallback, not the other way round. A slower rate is set because the default reads a
                        // short sentence too fast to follow for someone who is not a fast reader.
                        if (!chooseVoice()) {
                            broken = true;
                            noArabic = true;
                            return;
                        }
                        try { tts.setSpeechRate(0.8f); } catch (Throwable ignored) { }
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
    /** The last sentence the app spoke, so «كرر» can say it again (owner's list, 18 December). */
    private static volatile String lastSaid = "";
    private static volatile int questions = 0;

    public static long lastSaidAt() { return lastSaidAt; }

    /** What the app said last, in the words he heard, or "" when it has said nothing yet. */
    public static String lastSaid() { return lastSaid == null ? "" : lastSaid; }

    /** How many questions the app has asked out loud, so a turn can tell whether it left him a question. */
    public static int questionsAsked() { return questions; }

    public static void say(Context c, String rawText) {
        // «يتكلم بصوت» in «إعدادات الكلام والذكاء»: when it is off the app says nothing aloud, and the words stay on screen
        if (c != null && !AiSettings.speak(c)) return;
        lastSaidAt = System.currentTimeMillis();
        if (rawText == null || rawText.trim().length() == 0) return;
        // a question spoken is a turn he has to answer: the attempt counter takes it here, because this is the one
        // place every question leaves the app through (Muse's session measure, 16 December)
        String trimmed = rawText.trim();
        // kept before it is spoken: a repeat request asks for the words, and the voice being off does not make them
        // not have been said on the screen
        lastSaid = trimmed;
        if (trimmed.endsWith("؟") || trimmed.endsWith("?")) { questions++; Attempts.asked(lastSaidAt); }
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
