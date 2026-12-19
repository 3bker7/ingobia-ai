package ai.ingobia.voice;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;

/**
 * «اقفل الشاشة» on the phone: the power button, said out loud.
 *
 * <p>It never asks for the permission by itself. The first time it is needed, the app says in one sentence where to turn
 * it on and stops there. If it is off, or the phone refuses, the app says it could not lock - it never claims a lock that
 * did not happen.
 */
public final class LockRun {

    private LockRun() { }

    public static String lock(Context c) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            if (dpm == null) return LockNow.CANNOT;
            ComponentName admin = new ComponentName(c, LockAdmin.class);
            if (!dpm.isAdminActive(admin)) return LockNow.NEEDS_ADMIN + ". " + LockNow.ADMIN_NOTE;
            dpm.lockNow();
            return LockNow.LOCKED;
        } catch (Throwable t) {
            return LockNow.CANNOT;
        }
    }
}
