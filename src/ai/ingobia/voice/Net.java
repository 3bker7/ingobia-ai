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
            // when it cannot tell, the answer is "not online": the app then says the offline sentence and
            // takes the path that works without a network, instead of promising what it cannot do
            if (cm == null) return false;
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                // the modern answer: a network that says it has internet, whatever type it is (LTE, VPN, Wi-Fi)
                android.net.Network n = cm.getActiveNetwork();
                if (n != null) {
                    android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                    if (caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)) return true;
                }
            }
            // the old answer, kept as the fallback for phones that report capabilities oddly
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return false;
        }
    }
}
