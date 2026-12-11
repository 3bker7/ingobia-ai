package ai.ingobia.voice;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

/** The app works offline; this only tells the few features that truly need the network. */
public final class Net {

    private Net() { }

    public static boolean online(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return true;
        }
    }
}
