package ai.ingobia.voice;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * The owner's own API key, kept on his phone and nowhere else: encrypted with a key that lives in the
 * Android keystore and cannot be read out, so the stored text is useless on another phone and in a
 * backup. Never in the repo, never in a log, never in the APK. Clearing it wipes the ciphertext.
 */
public final class KeyVault {

    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "ingobia_cloud_key_v1";
    private static final String PREFS = "ingobia_secrets";
    private static final String SLOT = "cloud_key";

    private KeyVault() { }

    public static boolean has(Context c) { return load(c).length() > 0; }

    public static boolean has(Context c, String slot) { return load(c, slot).length() > 0; }

    /** Saves the key encrypted. Returns false when the phone's keystore refuses: nothing is stored then. */
    public static boolean save(Context c, String key) {
        return save(c, SLOT, key);
    }

    /** The same scheme, one slot per saved key: same keystore key, different ciphertext. */
    public static boolean save(Context c, String slot, String key) {
        if (key == null || key.trim().length() == 0) return false;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey());
            byte[] iv = cipher.getIV();
            byte[] ct = cipher.doFinal(key.trim().getBytes("UTF-8"));
            byte[] all = new byte[1 + iv.length + ct.length];
            all[0] = (byte) iv.length;
            System.arraycopy(iv, 0, all, 1, iv.length);
            System.arraycopy(ct, 0, all, 1 + iv.length, ct.length);
            prefs(c).edit().putString(slot == null ? SLOT : slot, Base64.encodeToString(all, Base64.NO_WRAP)).commit();
            return true;
        } catch (Throwable t) {
            Trail.add(c, "مفتاح الـAPI ماتخزنش: " + t.getClass().getSimpleName());
            return false;
        }
    }

    /** The key back, or "" when there is none (or the keystore entry was lost). */
    public static String load(Context c) {
        return load(c, SLOT);
    }

    public static String load(Context c, String slot) {
        try {
            String stored = prefs(c).getString(slot == null ? SLOT : slot, "");
            if (stored == null || stored.length() == 0) return "";
            byte[] all = Base64.decode(stored, Base64.NO_WRAP);
            if (all.length < 2) return "";
            int ivLen = all[0] & 0xff;
            byte[] iv = new byte[ivLen];
            byte[] ct = new byte[all.length - 1 - ivLen];
            System.arraycopy(all, 1, iv, 0, ivLen);
            System.arraycopy(all, 1 + ivLen, ct, 0, ct.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(ct), "UTF-8");
        } catch (Throwable t) {
            return "";
        }
    }

    /** One slot: its ciphertext goes, the keystore key stays for the others. */
    public static void clear(Context c, String slot) {
        try { prefs(c).edit().remove(slot == null ? SLOT : slot).commit(); } catch (Throwable ignored) { }
    }

    /** Removes the ciphertext and the keystore entry itself, so nothing about the key is left behind. */
    public static void clear(Context c) {
        try { prefs(c).edit().remove(SLOT).commit(); } catch (Throwable ignored) { }
        try {
            java.security.KeyStore ks = java.security.KeyStore.getInstance(KEYSTORE);
            ks.load(null);
            if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS);
        } catch (Throwable ignored) { }
    }

    /** The keystore key itself, for the one case that wants it gone: wiping every saved key. */
    public static void clearKeystore() {
        try {
            java.security.KeyStore ks = java.security.KeyStore.getInstance(KEYSTORE);
            ks.load(null);
            if (ks.containsAlias(ALIAS)) ks.deleteEntry(ALIAS);
        } catch (Throwable ignored) { }
    }

    /** True when something is stored but the keystore will not open it any more (key invalidated). */
    public static boolean invalidated(Context c) {
        try {
            String stored = prefs(c).getString(SLOT, "");
            if (stored == null || stored.length() == 0) return false;
            return load(c).length() == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static SecretKey secretKey() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE);
        ks.load(null);
        if (ks.containsAlias(ALIAS)) {
            java.security.KeyStore.Entry e = ks.getEntry(ALIAS, null);
            if (e instanceof java.security.KeyStore.SecretKeyEntry) {
                return ((java.security.KeyStore.SecretKeyEntry) e).getSecretKey();
            }
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        kg.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }
}
