package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.List;

/**
 * Every key he has saved, with its provider and a short label, and which one is in use. The list and
 * the choice come from Keys; the key text itself only ever exists as ciphertext in a KeyVault slot, and
 * is decrypted on the way to the network call, not to the screen.
 *
 * The one key that existed before this list is folded into it on first open, so nothing he already
 * saved is lost.
 */
public final class KeyRing {

    private static final String PREFS = "ingobia_keys";
    private static final String MIGRATED = "migrated";
    private static final String LEGACY_LABEL = "المفتاح القديم";

    private KeyRing() { }

    private static Keys.Store store(final Context c) {
        final SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return new Keys.Store() {
            public String get(String name) { return p.getString(name, ""); }
            public void put(String name, String value) { p.edit().putString(name, value).commit(); }
        };
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** The single key of older versions becomes the first entry of the list, once. */
    static void migrate(Context c) {
        try {
            if (prefs(c).getBoolean(MIGRATED, false)) return;
            Keys.Store s = store(c);
            if (Keys.all(s).size() == 0 && KeyVault.has(c)) {
                SharedPreferences app = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE);
                Keys.Entry e = Keys.add(s, LEGACY_LABEL,
                        app.getString("cloud_provider", "groq"),
                        app.getString("cloud_base", ""),
                        app.getString("cloud_model", ""));
                if (e != null) {
                    String key = KeyVault.load(c);
                    // only once the copy is really in the new slot does the old one go, so a refused
                    // keystore leaves the key where it was instead of losing it
                    if (key.length() > 0 && KeyVault.save(c, Keys.slotFor(e.id), key)) KeyVault.clear(c);
                }
            }
            prefs(c).edit().putBoolean(MIGRATED, true).commit();
        } catch (Throwable ignored) { }
    }

    public static List<Keys.Entry> all(Context c) {
        migrate(c);
        return Keys.all(store(c));
    }

    public static Keys.Entry selected(Context c) {
        migrate(c);
        return Keys.selected(store(c));
    }

    public static String selectedId(Context c) {
        migrate(c);
        return Keys.selectedId(store(c));
    }

    /** The key in use, decrypted for the call that needs it. "" when there is none. */
    public static String key(Context c) {
        Keys.Entry e = selected(c);
        return e == null ? "" : KeyVault.load(c, Keys.slotFor(e.id));
    }

    public static String keyOf(Context c, Keys.Entry e) {
        return e == null ? "" : KeyVault.load(c, Keys.slotFor(e.id));
    }

    public static boolean invalidated(Context c) {
        Keys.Entry e = selected(c);
        if (e == null) return false;
        return !KeyVault.has(c, Keys.slotFor(e.id));
    }

    /** The key did not save: the list is full, the keystore refused it, or nothing was typed. */
    public static final int ADD_FAILED = 0;
    /** The key saved and the app knows which provider it belongs to. */
    public static final int ADD_OK = 1;
    /** The key saved, but the app still does not know its provider, so the cloud side is dead until he picks. */
    public static final int ADD_SAVED_NO_PROVIDER = 2;

    /** Adds a key and makes it the one in use. The three answers are the three things he can be told. */
    public static int add(Context c, String label, String provider, String base, String model, String key) {
        migrate(c);
        if (key == null || key.trim().length() == 0) return ADD_FAILED;
        Keys.Store s = store(c);
        String name = label == null ? "" : label.trim();
        if (name.length() == 0) name = Keys.providerName(provider);
        Keys.Entry e = Keys.add(s, name, provider, base, model);
        if (e == null) return ADD_FAILED;
        if (!KeyVault.save(c, Keys.slotFor(e.id), key)) {
            Keys.remove(s, e.id);
            return ADD_FAILED;
        }
        return syncLegacy(c, e) ? ADD_OK : ADD_SAVED_NO_PROVIDER;
    }

    /** Switches the key in use, and the provider, base and model that go with it. */
    public static boolean select(Context c, String id) {
        migrate(c);
        Keys.Store s = store(c);
        if (!Keys.select(s, id)) return false;
        Keys.Entry e = Keys.selected(s);
        syncLegacy(c, e);
        return true;
    }

    public static boolean delete(Context c, String id) {
        migrate(c);
        if (id == null || id.length() == 0) return false;
        KeyVault.clear(c, Keys.slotFor(id));
        Keys.Store s = store(c);
        boolean gone = Keys.remove(s, id);
        // nothing left in the list means the older single slot has nothing to stand for either
        if (gone && Keys.all(s).size() == 0) KeyVault.clear(c);
        Keys.Entry now = Keys.selected(s);
        if (gone) syncLegacy(c, now);
        return gone;
    }

    /** Every key goes: the ciphertext of each, the list, the choice, and the keystore key itself. */
    public static void wipeAll(Context c) {
        migrate(c);
        List<Keys.Entry> list = Keys.all(store(c));
        for (int i = 0; i < list.size(); i++) KeyVault.clear(c, Keys.slotFor(list.get(i).id));
        Keys.wipe(store(c));
        KeyVault.clear(c);          // the older single slot too
        KeyVault.clearKeystore();
        syncLegacy(c, null);
    }

    /** The label and the tail, which is all a list row may show. */
    public static String rowText(Context c, Keys.Entry e) {
        if (e == null) return "";
        String tail = Keys.maskTail(keyOf(c, e));
        String prov = Keys.providerName(e.provider);
        return e.label + " · " + prov + " · " + tail;
    }

    /**
     * The rest of the app reads the provider, base and model from the app preferences, so keep them in step.
     *
     * False means the key is in the keystore and the rest of the app still does not know which provider it
     * belongs to - a key that looks saved with a cloud feature that is dead. He is told that in its own
     * sentence, because from where he sits it is the same failure as a key that did not save at all.
     */
    private static boolean syncLegacy(Context c, Keys.Entry e) {
        try {
            SharedPreferences.Editor ed = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).edit();
            if (e == null) {
                ed.remove("key_ok_at");
            } else {
                ed.putString("cloud_provider", e.provider);
                if (e.base == null || e.base.length() == 0) ed.remove("cloud_base");
                else ed.putString("cloud_base", e.base);
                if (e.model != null && e.model.length() > 0) ed.putString("cloud_model", e.model);
                ed.remove("key_ok_at");   // a different key is a different question: the dot starts unproven
            }
            // the answer used to be thrown away: he pastes a key, the write fails, and the app goes on as if
            // the key is stored. A key that did not save is the one failure that makes the app look broken in
            // a way he cannot see, so the failure is recorded and the caller can say it.
            if (!ed.commit()) {
                Diagnostics.add("keys", "المزوّد ماظبطش", "", 0, "failed", "commit");
                return false;
            }
            return true;
        } catch (Throwable t) {
            Diagnostics.add("keys", "المزوّد ماظبطش", "", 0, "failed", t.getClass().getSimpleName());
            return false;
        }
    }
}
