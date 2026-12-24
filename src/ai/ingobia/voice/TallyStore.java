package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The tally, kept on the phone and nowhere else.
 *
 * <p>Four integers under their own file. No sentence, no timestamp, nothing that could be read back into something he
 * said - the store cannot hold what the tally never receives.
 */
public final class TallyStore {

    private static final String PREFS = "tally";
    private static final String KEY = "k";

    private TallyStore() { }

    public static void load(Context c) {
        if (c == null) return;
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int[] v = new int[Tally.KINDS + 1];
        for (int k = 1; k <= Tally.KINDS; k++) v[k] = p.getInt(KEY + k, 0);
        Tally.load(v);
    }

    public static void save(Context c) {
        if (c == null) return;
        int[] v = Tally.save();
        SharedPreferences.Editor e = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        for (int k = 1; k <= Tally.KINDS; k++) e.putInt(KEY + k, v[k]);
        e.apply();
    }
}
