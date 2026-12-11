package ai.ingobia.voice;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;

/** Says who is calling when the phone rings, and «رقم مجهول» for a number that is not saved. */
public class CallerAnnouncer extends BroadcastReceiver {

    @Override public void onReceive(Context c, Intent i) {
        try {
            if (i == null || !TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(i.getAction())) return;
            String state = i.getStringExtra(TelephonyManager.EXTRA_STATE);
            if (!TelephonyManager.EXTRA_STATE_RINGING.equals(state)) return;
            String number = i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
            if (number == null || number.trim().length() == 0) {
                Speak.say(c, "مكالمة من رقم مجهول");
                return;
            }
            String name = null;
            for (Contacts.P p : Contacts.all(c)) {
                if (p.number != null && sameNumber(p.number, number)) { name = p.name; break; }
            }
            if (name == null) Speak.say(c, "مكالمة من رقم مجهول");
            else Speak.say(c, "مكالمة من " + name);
        } catch (Throwable ignored) { }
    }

    private static boolean sameNumber(String a, String b) {
        String x = digits(a);
        String y = digits(b);
        if (x.length() < 7 || y.length() < 7) return false;
        if (x.equals(y)) return true;
        int n = Math.min(x.length(), y.length());
        return x.substring(x.length() - n).equals(y.substring(y.length() - n));
    }

    private static String digits(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') sb.append(ch);
        }
        return sb.toString();
    }
}
