package ai.ingobia.voice;

import android.app.admin.DeviceAdminReceiver;

/**
 * The device-admin permission, and nothing else: it is what lets the app press the power button for him (owner's
 * decision, 19 December). No policy is used here except force-lock, and the permission is never asked for by the app -
 * he turns it on himself, once, from the phone's own settings.
 */
public class LockAdmin extends DeviceAdminReceiver { }
