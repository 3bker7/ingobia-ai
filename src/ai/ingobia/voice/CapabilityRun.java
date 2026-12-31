package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;

/**
 * The phone's own commands, actually done: the torch, the volume, the mute, the camera, the panels.
 *
 * <p>{@link Capability} decides which id is what and what he hears; this class makes the call and says the
 * truth about what happened. Every path is guarded: a phone with no torch, a camera another program is holding,
 * an Android version that will not open a panel - each answers with a sentence, because a silent press is the
 * worst answer.
 *
 * <p>Nothing here is measured by the suite (it needs a phone); what the suite measures is that every id has a
 * handler and that no id reaches the program lookup - the two defects that let this ship broken.
 */
public final class CapabilityRun {

    private CapabilityRun() { }

    /** The torch as the phone last reported it: -1 unknown, 0 off, 1 on. */
    private static volatile int torchOn = -1;
    private static CameraManager watched;

    /** Run it, and return the sentence he hears. */
    public static String run(Context ctx, String id) {
        return run(ctx, id, "");
    }

    /**
     * Run it with the sentence he said, for the commands whose target is a word inside the sentence and not the id:
     * «زود الرنة» and «زود الصوت» are the same id, and two different streams in the phone.
     */
    public static String run(Context ctx, String id, String said) {
        String kind = Capability.kind(id);
        if (Capability.APP.equals(kind)) return "";     // the caller opens the phone's own program by its word
        try {
            if (Capability.TORCH.equals(kind)) return torch(ctx, Utilities.TORCH_ON.equals(id));
            if (Capability.TORCH_STATE.equals(kind)) return torchState(ctx);
            if (Capability.VOLUME.equals(kind)) return volume(ctx, id, said);
            if (Capability.MUTE.equals(kind)) return mute(ctx, id);
            if (Capability.MUTE_STATE.equals(kind)) return muteState(ctx);
            if (Capability.CAMERA.equals(kind)) return camera(ctx);
            if (Capability.PANEL.equals(kind)) return panel(ctx, id);
        } catch (Throwable t) {
            return "حصلت مشكلة وأنا بنفذها — جرب تاني";
        }
        return Capability.missing(id);
    }

    // ---- the torch ------------------------------------------------------------------------------------------

    private static String torch(Context ctx, boolean on) {
        CameraManager m = manager(ctx);
        if (m == null) return "مفيش كشاف في التليفون ده";
        String cam = backCamera(m);
        if (cam.length() == 0) return "مفيش كشاف في التليفون ده";
        try {
            m.setTorchMode(cam, on);
            torchOn = on ? 1 : 0;
            return Capability.said(on ? Utilities.TORCH_ON : Utilities.TORCH_OFF);
        } catch (Throwable t) {
            // another program is holding the camera: the torch is not ours to switch right now
            return on ? "مش عارف أولّع الكشاف — الكاميرا مشغولة" : "مش عارف أطفي الكشاف — الكاميرا مشغولة";
        }
    }

    private static String torchState(Context ctx) {
        watch(ctx);
        int v = torchOn;
        if (v == 1) return "الكشاف شغال";
        if (v == 0) return "الكشاف مقفول";
        return StateAsk.torchLine();
    }

    private static CameraManager manager(Context ctx) {
        if (watched != null) return watched;
        try {
            watched = (CameraManager) ctx.getApplicationContext().getSystemService(Context.CAMERA_SERVICE);
        } catch (Throwable ignored) {
            watched = null;
        }
        return watched;
    }

    /** The torch lives on the back camera, and a phone with two of them has it on the first one. */
    private static String backCamera(CameraManager m) {
        try {
            String[] ids = m.getCameraIdList();
            for (int i = 0; i < ids.length; i++) {
                android.hardware.camera2.CameraCharacteristics ch = m.getCameraCharacteristics(ids[i]);
                Boolean flash = ch.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = ch.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING);
                boolean hasFlash = flash != null && flash.booleanValue();
                boolean facesBack = facing != null
                        && facing.intValue() == android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK;
                if (hasFlash && facesBack) return ids[i];
            }
            for (int i = 0; i < ids.length; i++) {
                Boolean flash = m.getCameraCharacteristics(ids[i])
                        .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (flash != null && flash.booleanValue()) return ids[i];
            }
        } catch (Throwable ignored) { }
        return "";
    }

    /**
     * Learn the torch's state from the phone itself, once.
     *
     * <p>A question about the torch is answered with what the phone says, not with what this app remembers:
     * he may have switched it from the panel. The callback reports the state the moment it is registered.
     */
    private static void watch(Context ctx) {
        if (watched != null) return;
        CameraManager m = manager(ctx);
        if (m == null || Build.VERSION.SDK_INT < 23) return;
        try {
            m.registerTorchCallback(new CameraManager.TorchCallback() {
                @Override public void onTorchModeChanged(String cameraId, boolean enabled) {
                    torchOn = enabled ? 1 : 0;
                }
                @Override public void onTorchModeUnavailable(String cameraId) {
                    torchOn = -1;
                }
            }, new Handler(Looper.getMainLooper()));
        } catch (Throwable ignored) { }
    }

    // ---- the volume -----------------------------------------------------------------------------------------

    private static String volume(Context ctx, String id, String said) {
        AudioManager am = (AudioManager) ctx.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return "مش لاقي الصوت في التليفون";
        if (Utilities.MUTE.equals(id)) {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0);
            return Capability.said(id);
        }
        // «الرنة» is the ring stream, not the music: measured 31 December on the 816 foreign sentences, where
        // «زود الرنة» and «خفت الرنة» asked a question. The word decides the stream, the id only the direction.
        boolean ring = Volume.ring(said);
        int stream = ring ? AudioManager.STREAM_RING : AudioManager.STREAM_MUSIC;
        String what = ring ? "الرنة" : "الصوت";
        int level = am.getStreamVolume(stream);
        int max = am.getStreamMaxVolume(stream);
        boolean up = Utilities.VOLUME_UP.equals(id);
        // already where he wants it: say the truth instead of stepping and reporting a change that did not happen
        // (owner order, 17 December). One step per request, and at the end of the range the end is the answer.
        if (up && max > 0 && level >= max) return what + " على الآخر خلاص — " + StateAsk.line(level, max, what);
        if (!up && level <= 0) return what + " واقف على الصفر خلاص — " + StateAsk.line(level, max, what);
        am.adjustStreamVolume(stream, up ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI);
        // the change is what he asked for; the number after it is where the phone landed, not a claim it moved
        String done = ring ? (up ? "عليت الرنة" : "وطيت الرنة") : Capability.said(id);
        return done + " — " + StateAsk.line(am.getStreamVolume(stream), max, what);
    }

    // ---- the silent mode: the phone's own ringer mode ------------------------------------------------------

    private static String mute(Context ctx, String id) {
        AudioManager am = (AudioManager) ctx.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return "مش لاقي الصوت في التليفون";
        boolean on = Utilities.MUTE.equals(id);
        try {
            am.setRingerMode(on ? AudioManager.RINGER_MODE_SILENT : AudioManager.RINGER_MODE_NORMAL);
        } catch (Throwable t) {
            return on ? "مش عارف أخلي الموبايل صامت — جرب من الإعدادات" : "مش عارف أرجّع الصوت — جرب من الإعدادات";
        }
        return Capability.said(id);
    }

    /** What the phone says about the silent mode, not what the app remembers. */
    private static String muteState(Context ctx) {
        AudioManager am = (AudioManager) ctx.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return "مش لاقي الصوت في التليفون";
        int mode = am.getRingerMode();
        if (mode == AudioManager.RINGER_MODE_SILENT) return "الموبايل صامت";
        if (mode == AudioManager.RINGER_MODE_VIBRATE) return "الموبايل على الاهتزاز";
        return "الموبايل بيرن";
    }

    // ---- the phone's own connections ------------------------------------------------------------------------

    /** The state question, answered from what the phone reports. Never a promise: what it cannot read it says. */
    public static String phoneState(android.content.Context ctx, String which) {
        boolean wifi = false, bt = false, data = false;
        int battery = -1;
        boolean charging = false;
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                    ctx.getApplicationContext().getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
                wifi = ni != null && ni.getType() == android.net.ConnectivityManager.TYPE_WIFI;
                data = ni != null && ni.getType() == android.net.ConnectivityManager.TYPE_MOBILE;
            }
        } catch (Throwable ignored) { }
        try {
            android.bluetooth.BluetoothAdapter a = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
            bt = a != null && a.isEnabled();
        } catch (Throwable ignored) { }
        try {
            android.os.BatteryManager bm = (android.os.BatteryManager)
                    ctx.getApplicationContext().getSystemService(android.content.Context.BATTERY_SERVICE);
            if (bm != null) {
                int pct = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if (pct >= 0) battery = pct;
            }
            android.content.Intent it = ctx.getApplicationContext()
                    .registerReceiver(null, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
            if (it != null) {
                int st = it.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1);
                charging = st == android.os.BatteryManager.BATTERY_STATUS_CHARGING
                        || st == android.os.BatteryManager.BATTERY_STATUS_FULL;
            }
        } catch (Throwable ignored) { }
        String line = StateQ.line(which, wifi, bt, data, battery, charging);
        return line.length() > 0 ? line : "مش عارف أقرا الحالة دي";
    }

    // ---- the camera -----------------------------------------------------------------------------------------

    private static String camera(Context ctx) {
        try {
            Intent i = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return Capability.said(Utilities.CAMERA);
        } catch (Throwable t) {
            return "مش لاقي كاميرا في التليفون ده";
        }
    }

    // ---- the radios: a panel, because Android will not let an app toggle them --------------------------------

    private static String panel(Context ctx, String id) {
        Intent i = null;
        try {
            if (Build.VERSION.SDK_INT >= 29 && (Utilities.WIFI_ON.equals(id) || Utilities.WIFI_OFF.equals(id))) {
                i = new Intent(Settings.Panel.ACTION_WIFI);
            } else if (Utilities.WIFI_ON.equals(id) || Utilities.WIFI_OFF.equals(id)) {
                i = new Intent(Settings.ACTION_WIFI_SETTINGS);
            } else if (Utilities.BLUETOOTH_ON.equals(id) || Utilities.BLUETOOTH_OFF.equals(id)) {
                i = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
            } else if (Utilities.AIRPLANE_ON.equals(id) || Utilities.AIRPLANE_OFF.equals(id)) {
                i = new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS);
            } else {
                i = new Intent(Settings.ACTION_WIRELESS_SETTINGS);
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable t) {
            return "مش عارف أفتحلك اللوحة — افتحها بإيدك من الإعدادات";
        }
        String line = Capability.said(id);
        return line.length() > 0 ? line : "فتحتلك اللوحة — دوس عليها";
    }
}
