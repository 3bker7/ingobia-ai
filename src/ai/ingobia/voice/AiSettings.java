package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The six rows of «إعدادات الكلام والذكاء», read and written in one place so the screen, the microphone and the voice
 * cannot disagree about what he chose.
 *
 * <p>Only rows the app really obeys have a writer here. The call name is used wherever the app says the name
 * aloud on the first screen, the ear choice is the one the recogniser reads, «يتعلم من كلامي» is the switch
 * the listening service already asks before it uses a trained path, and «يتكلم بصوت» is asked before every
 * spoken line.
 */
public final class AiSettings {

    private static final String PREFS = "ingobia";
    public static final String NAME = "wake_name";
    public static final String SPEAK = "speak_on";
    public static final String DEFAULT_NAME = "إنجوبيا";

    private AiSettings() {
    }

    static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The name he calls the app. Never empty: an empty name is not a name. */
    public static String name(Context c) {
        String n = "";
        try { n = p(c).getString(NAME, ""); } catch (Throwable ignored) { }
        n = AiSettingsPlan.cleanName(n);
        return n.length() == 0 ? DEFAULT_NAME : n;
    }

    /** Returns true only when the name was really saved, so the screen never shows a name that did not land. */
    public static boolean setName(Context c, String said) {
        String n = AiSettingsPlan.cleanName(said);
        if (n.length() == 0) return false;
        try { return p(c).edit().putString(NAME, n).commit(); } catch (Throwable t) { return false; }
    }

    public static String engine(Context c) {
        try { return Apps.chosenEngine(c); } catch (Throwable t) { return EnginePick.VOSK; }
    }

    public static boolean setEngine(Context c, String engine) {
        try { return p(c).edit().putString("engine", engine).commit(); } catch (Throwable t) { return false; }
    }

    public static boolean learn(Context c) {
        try { return p(c).getBoolean(Understanding.PREF, true); } catch (Throwable t) { return true; }
    }

    public static boolean setLearn(Context c, boolean on) {
        try { return p(c).edit().putBoolean(Understanding.PREF, on).commit(); } catch (Throwable t) { return false; }
    }

    public static boolean speak(Context c) {
        try { return p(c).getBoolean(SPEAK, true); } catch (Throwable t) { return true; }
    }

    public static boolean setSpeak(Context c, boolean on) {
        try { return p(c).edit().putBoolean(SPEAK, on).commit(); } catch (Throwable t) { return false; }
    }

    /** Everything the screen shows, gathered once. */
    public static AiSettingsPlan.State state(Context c) {
        AiSettingsPlan.State s = new AiSettingsPlan.State();
        s.name = name(c);
        s.engine = engine(c);
        s.learn = learn(c);
        s.speak = speak(c);
        int all = 0, got = 0;
        for (String kind : Perms.ALL) {
            all++;
            try { if (PermsCheck.grantedNow(c, kind)) got++; } catch (Throwable ignored) { }
        }
        s.permissionsGranted = got;
        s.permissionsAll = all;
        return s;
    }
}
