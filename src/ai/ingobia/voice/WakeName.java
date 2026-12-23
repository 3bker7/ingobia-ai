package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The name he calls the app, as the app really hears it.
 *
 * <p>Ahmed, 16 December: «إعدادات الكلام والذكاء» was saving a name that nothing listened for - the screen said «يا أحمد» and
 * the app only answered «يا إنجوبيا». So the name in the settings is the one place this comes from, and the app's
 * own name stays a way in forever: a rename can never lock him out of his own app.
 */
public final class WakeName {

    /** The app's own name, in the shapes the recogniser writes it. */
    public static final String[] OWN = {"انجوبيا", "انجوبيه", "انجوبية", "ingobia", "ingobiya"};

    private WakeName() {
    }

    /** Every shape the wake word may arrive in: his chosen name first, then the app's own name. */
    public static List<String> variants(String chosen) {
        List<String> out = new ArrayList<String>();
        String c = ArabicText.normText(AiSettingsPlan.cleanName(chosen));
        // a name that normalises to nothing is not a name: the app's own name is what is left
        if (c.length() > 0 && !c.equals("يا")) out.add(c);
        for (int i = 0; i < OWN.length; i++) {
            String o = ArabicText.normText(OWN[i]);
            if (!out.contains(o)) out.add(o);
        }
        return out;
    }

    /** True when he called the app by name anywhere in the sentence. */
    public static boolean has(String text, String chosen) {
        if (text == null) return false;
        String n = ArabicText.normText(text);
        for (String v : variants(chosen)) {
            if (v.length() > 1 && n.contains(v)) return true;
        }
        return false;
    }

    /** The sentence with the call taken off the front, or the sentence unchanged when there was no call. */
    public static String strip(String text, String chosen) {
        if (text == null) return "";
        String n = ArabicText.normText(text);
        int cut = -1;
        for (String v : variants(chosen)) {
            if (v.length() <= 1) continue;
            int at = n.indexOf(v);
            if (at >= 0) {
                cut = at + v.length();
                break;
            }
        }
        if (cut < 0) return text.trim();
        ArabicText.Norm norm = ArabicText.norm(text);
        if (cut >= norm.map.length) return "";
        int rawCut = norm.map[cut];
        return text.substring(Math.min(rawCut, text.length())).trim();
    }
}
