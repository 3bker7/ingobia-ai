package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** WhatsApp helpers: open a chat with a prefilled message. */
public final class Wa {

    public static boolean installed(Context c) {
        try {
            c.getPackageManager().getPackageInfo("com.whatsapp", 0);
            return true;
        } catch (Throwable t) {
            try {
                c.getPackageManager().getPackageInfo("com.whatsapp.w4b", 0);
                return true;
            } catch (Throwable t2) {
                return false;
            }
        }
    }

    public static String e164(String raw) {
        if (raw == null) return "";
        String d = raw.replaceAll("[^0-9+]", "");
        if (d.startsWith("+")) return d;
        if (d.startsWith("00")) return "+" + d.substring(2);
        if (d.startsWith("0") && d.length() >= 9) return "+20" + d.substring(1);
        return d;
    }

    public static boolean openChat(Context c, String number, String text) {
        String pkg = "com.whatsapp";
        try { c.getPackageManager().getPackageInfo(pkg, 0); } catch (Throwable t) { pkg = "com.whatsapp.w4b"; }
        try {
            String url = "whatsapp://send?phone=" + Uri.encode(e164(number));
            if (text != null && text.length() > 0) url += "&text=" + Uri.encode(text);
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.setPackage(pkg);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
