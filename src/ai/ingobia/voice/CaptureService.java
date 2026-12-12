package ai.ingobia.voice;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

/**
 * One job: put «علّم الشاشة دي» within reach from inside any app, as an action on a quiet notification
 * and, if he allows it, as a small button floating on the screen. Either one reads the screen in front
 * once and says what it learned.
 *
 * It never presses, never types and never opens anything. The only thing it changes is what the app
 * remembers about a screen he chose to teach it.
 */
public class CaptureService extends Service {

    public static final String ACTION_START = "ai.ingobia.voice.CAPTURE_START";
    public static final String ACTION_STOP = "ai.ingobia.voice.CAPTURE_STOP";
    public static final String ACTION_NOW = "ai.ingobia.voice.CAPTURE_NOW";
    public static final String PREFS = "ingobia_capture";
    public static final String FLOAT = "float_on";

    private static final String CHANNEL = "ingobia_capture";
    private static final int NOTE_ID = 4211;

    private static CaptureService live;
    private WindowManager windowManager;
    private View bubble;
    private String lastLine = "من غير ما تفتح البرنامج";

    public static boolean running() { return live != null; }

    /** True while an app that handles money is in front: the button hides, and a tap there is not his. */
    private static volatile boolean moneyFront = false;

    public static void setMoneyFront(boolean on) {
        moneyFront = on;
        final CaptureService s = live;
        if (s == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable() {
            public void run() {
                if (moneyFront) s.hideBubble();
                else s.showBubble();
            }
        });
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : (intent.getAction() == null ? ACTION_START : intent.getAction());
        if (ACTION_STOP.equals(action)) {
            hideBubble();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        live = this;
        createChannel();
        // on Android 14+ a foreground service must name its type; below that the plain call is right
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                startForeground(NOTE_ID, notification(lastLine),
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } catch (Throwable t) {
                startForeground(NOTE_ID, notification(lastLine));
            }
        } else {
            startForeground(NOTE_ID, notification(lastLine));
        }
        if (ACTION_NOW.equals(action)) capture();
        else if (wantsBubble(this)) showBubble();
        return START_STICKY;
    }

    @Override public void onDestroy() {
        if (live == this) live = null;
        hideBubble();
        super.onDestroy();
    }

    /** Read the screen in front once and say what happened, in the same words everywhere. */
    public static void captureNow(final Context c) {
        if (!WhatsAppStatusService.ready()) {
            say(c, "محتاج تشغّل إذن الوصول الأول — الإعدادات › إمكانية الوصول › إنجوبيا");
            return;
        }
        WhatsAppStatusService.instance().capture(new WhatsAppStatusService.Callback() {
            public void onStep(String message) { }
            public void onDone(boolean ok, String message) {
                say(c, message);
                if (live != null) {
                    live.lastLine = message;
                    live.refresh();
                }
            }
        });
    }

    private void capture() { captureNow(this); }

    private static void say(Context c, String text) {
        try { Toast.makeText(c, text, Toast.LENGTH_LONG).show(); } catch (Throwable ignored) { }
        Trail.add(c, "علّم الشاشة: " + text);
    }

    // ---- the floating control, only when he turned it on and allowed it ----

    public static boolean wantsBubble(Context c) {
        try {
            return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(FLOAT, false);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean canBubble(Context c) {
        try {
            return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(c);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void setBubble(Context c, boolean on) {
        try { c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(FLOAT, on).commit(); }
        catch (Throwable ignored) { }
    }

    private void showBubble() {
        if (bubble != null || !canBubble(this)) return;
        try {
            windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            if (windowManager == null) return;
            TextView b = new TextView(this);
            b.setText("علّم");
            b.setTextSize(15);
            b.setTextColor(0xFFFFFFFF);
            b.setGravity(Gravity.CENTER);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(0xCC141414);
            b.setBackground(d);
            b.setAlpha(0.85f);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    // SEC-4: on a money screen the bubble is hidden, and a tap that still arrives is not his:
                    // a hostile overlay can take a tap meant for this button, so it is refused rather than run
                    if (moneyFront) {
                        SafeLog.add("BUBBLE", "TAP_REFUSED", "money screen");
                        say(CaptureService.this, "الزرار مش شغال على شاشة فيها فلوس");
                        return;
                    }
                    capture();
                }
            });
            b.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    // the way out is on the button itself: it never traps him in a control he cannot remove
                    hideBubble();
                    setBubble(CaptureService.this, false);
                    say(CaptureService.this, "الزرار اتشال — تقدر ترجّعه من الإعدادات");
                    return true;
                }
            });
            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    dp(58), dp(58), type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    android.graphics.PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            lp.x = dp(8);
            windowManager.addView(b, lp);
            bubble = b;
        } catch (Throwable t) {
            Trail.add(this, "الزرار العايم ماظهرش: " + t.getClass().getSimpleName());
        }
    }

    private void hideBubble() {
        try {
            if (bubble != null && windowManager != null) windowManager.removeView(bubble);
        } catch (Throwable ignored) { }
        bubble = null;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    // ---- the notification ----

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "علّم الشاشة دي", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("زرار واحد بيخلي إنجوبيا يتعلم الشاشة اللي قدامك — من غير ما يدوس أو يكتب حاجة");
        nm.createNotificationChannel(ch);
    }

    private Notification notification(String line) {
        Intent open = new Intent(this, LearnedPage.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, flags());

        Intent now = new Intent(this, CaptureService.class);
        now.setAction(ACTION_NOW);
        PendingIntent nowPi = PendingIntent.getService(this, 1, now, flags());

        Intent stop = new Intent(this, CaptureService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 2, stop, flags());

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CHANNEL);
        else b = new Notification.Builder(this);
        b.setContentTitle("إنجوبيا — علّم الشاشة دي")
                .setContentText(line)
                .setSmallIcon(R.drawable.mic)
                .setContentIntent(pi)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "علّم الشاشة دي", nowPi).build())
                .addAction(new Notification.Action.Builder(null, "وقف", stopPi).build());
        return b.build();
    }

    private int flags() {
        return Build.VERSION.SDK_INT >= 23
                ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                : PendingIntent.FLAG_UPDATE_CURRENT;
    }

    private void refresh() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTE_ID, notification(lastLine));
        } catch (Throwable ignored) { }
    }
}
