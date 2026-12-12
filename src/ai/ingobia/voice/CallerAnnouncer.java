package ai.ingobia.voice;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telephony.TelephonyManager;

/** Says who is calling when the phone rings, and «رقم مجهول» for a number that is not saved. */
public class CallerAnnouncer extends BroadcastReceiver {

    @Override public void onReceive(Context c, Intent i) {
        // a ring is a broadcast with a deadline of its own, and the answer is a contacts query. The query
        // runs on a thread of its own with the broadcast kept open, so the phone's ringing screen never
        // waits for it and the announcement is not cut off halfway.
        final PendingResult pending = goAsync();
        final Context app = c == null ? null : c.getApplicationContext();
        final String number;
        try {
            if (app == null || i == null || !TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(i.getAction())) {
                pending.finish();
                return;
            }
            String state = i.getStringExtra(TelephonyManager.EXTRA_STATE);
            if (!TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
                pending.finish();
                return;
            }
            number = i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
        } catch (Throwable t) {
            pending.finish();
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                try {
                    if (number == null || number.trim().length() == 0) {
                        Speak.say(app, "مكالمة من رقم مجهول");
                        return;
                    }
                    String name = Contacts.nameForNumber(app, number);
                    if (name.length() == 0) Speak.say(app, "مكالمة من رقم مجهول");
                    else Speak.say(app, "مكالمة من " + name);
                } catch (Throwable ignored) {
                } finally {
                    pending.finish();
                }
            }
        }).start();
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
