package ai.ingobia.voice;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * The dictionary as the app sees it: read from the bundled table, kept in memory, and reported in the log
 * so what it contributes is visible rather than assumed. When the table is not there yet, that is said in
 * one line instead of being hidden behind an empty list.
 */
public final class Dicts {

    private static Dict live;
    private static String state = "القاموس مش متحمّل لسه";

    private Dicts() { }

    public static Dict get(Context c) {
        if (live != null) return live;
        live = load(c);
        return live;
    }

    public static String state() { return state; }

    static Dict load(Context c) {
        InputStream in = null;
        try {
            in = c.getAssets().open("appdict.tsv");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            Dict d = Dict.parse(new String(out.toByteArray(), "UTF-8"));
            state = d.describe();
            return d;
        } catch (Throwable t) {
            state = "مفيش قاموس مرفق — هيتعلم من الشاشة بس";
            return Dict.parse("");
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) { }
        }
    }
}
