package ai.ingobia.voice;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Brings the listening service back after the phone restarts, if the owner left it on. */
public class BootReceiver extends BroadcastReceiver {

    @Override public void onReceive(Context c, Intent i) {
        String a = i == null ? null : i.getAction();
        if (a == null) return;
        // only the two actions the system alone can send: QUICKBOOT_POWERON is not a protected broadcast, so
        // any installed app could send it and start the microphone service (SEC-3). The phone is not an HTC.
        boolean boot = a.equals(Intent.ACTION_BOOT_COMPLETED);
        boolean replaced = a.equals(Intent.ACTION_MY_PACKAGE_REPLACED);
        if (!boot && !replaced) return;
        // the phone may be a different phone, or the same one after an Android upgrade: ask again
        Profile.current(c);
        // reminders first, and whatever the microphone setting is: an alarm set through AlarmManager does not survive a
        // restart, and a reminder that dies at the first reboot was never a reminder (owner's second review, 18 December)
        try { ReminderStore.rearm(c, System.currentTimeMillis()); }
        catch (Throwable t) { Trail.add(c, "بعد التشغيل: التذكيرات ماترجعوش — " + t.getClass().getSimpleName()); }
        // the daily installment check is an alarm too, and an alarm does not survive a restart: without this line
        // the one reminder that matters would be the one that never came (main, 23 December)
        try { DuesTick.schedule(c); }
        catch (Throwable t) { Trail.add(c, "بعد التشغيل: فحص الأقساط ماتظبطش — " + t.getClass().getSimpleName()); }
        // and only if he turned always-on on himself: a press-and-hold session is not a standing permission to
        // listen after the phone restarts (measured 16 December: the engine made a command out of 48 of 80 clips of
        // ordinary speech, so an open microphone is a real risk, not a tidy default)
        if (!Mic.listening(ListeningService.continuousOn(c), false)) return;
        if (!ListeningService.shouldKeep(c)) return;
        try {
            Intent s = new Intent(c, ListeningService.class);
            s.setAction(ListeningService.ACTION_START);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(s);
            else c.startService(s);
            Trail.add(c, "بعد التشغيل: السماع الدائم اشتغل");
        } catch (Throwable t) {
            // never silent: the reason is waiting in the log behind «ادخل جوا»
            String m = t.getMessage();
            Trail.add(c, "بعد التشغيل: مش قادر أشغل السماع — " + t.getClass().getSimpleName()
                    + (m == null ? "" : ": " + m));
        }
    }
}
