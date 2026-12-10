package ai.ingobia.voice;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs one parsed command. Shared by the screen and by the background listening service. */
public final class Runner {

    public interface Sink {
        void say(String message);
        void log(String line);
        void done(boolean ok, String message);
    }

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Runner() { }

    /** Slow work (contacts, installed apps, launching) runs off the main thread; callbacks come back on it. */
    public static void execute(final Context ctx, final Command c, final Sink sink) {
        final Sink ui = new Sink() {
            public void say(final String message) {
                MAIN.post(new Runnable() { public void run() { sink.say(message); } });
            }
            public void log(final String line) {
                MAIN.post(new Runnable() { public void run() { sink.log(line); } });
            }
            public void done(final boolean ok, final String message) {
                MAIN.post(new Runnable() { public void run() { sink.done(ok, message); } });
            }
        };
        POOL.execute(new Runnable() {
            public void run() {
                try {
                    runNow(ctx, c, ui);
                } catch (Throwable t) {
                    ui.say("حصل خطأ وأنا بنفّذ الأمر");
                }
            }
        });
    }

    private static void runNow(Context ctx, Command c, Sink sink) {
        switch (c.type) {
            case Command.CALL: call(ctx, c.target, sink); break;
            case Command.DIAL: dial(ctx, c.target, sink); break;
            case Command.OPEN_APP: open(ctx, c.target, sink); break;
            case Command.WA_STATUS: status(ctx, c.text, sink); break;
            case Command.WA_MESSAGE: message(ctx, c.target, c.text, sink); break;
            default: sink.say("مش فاهم الأمر");
        }
    }

    private static boolean allowed(Context ctx, String perm) {
        return ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private static void call(Context ctx, String name, Sink sink) {
        if (name == null || name.trim().length() == 0) { sink.say("قول اسم مين أعمل له اتصال"); return; }
        Contacts.P p = Contacts.find(ctx, name);
        if (p == null) { sink.say("مش لاقي «" + name + "» في جهات الاتصال"); return; }
        if (!allowed(ctx, Manifest.permission.CALL_PHONE)) { sink.say("محتاج إذن الاتصال من البرنامج"); return; }
        try {
            Intent i = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(p.number)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            sink.say("بتكلم " + p.name);
            sink.log("اتصال: " + p.name + " — " + p.number);
        } catch (Throwable t) {
            sink.say("مش قادر أعمل اتصال");
        }
    }

    private static void dial(Context ctx, String number, Sink sink) {
        try {
            Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            sink.say("فتحت الرقم " + number);
        } catch (Throwable t) {
            sink.say("مش قادر أفتح الرقم");
        }
    }

    private static void open(Context ctx, String name, Sink sink) {
        if (name == null || name.trim().length() == 0) { sink.say("قول اسم التطبيق"); return; }
        AppIndex.Hit h = AppIndex.resolve(ctx, name);
        if (h == null) { sink.say("مش لاقي تطبيق «" + name + "» على التليفون"); return; }
        try {
            ctx.startActivity(h.intent);
            sink.say("فتحت " + h.label);
            sink.log("فتحت تطبيق: " + h.label);
        } catch (Throwable t) {
            sink.say("مش قادر أفتح «" + name + "»");
        }
    }

    private static void status(Context ctx, String text, final Sink sink) {
        if (text == null || text.trim().length() == 0) { sink.say("قول النص اللي عايز تنشره بعد كلمة «حالة»"); return; }
        WhatsAppStatusService service = WhatsAppStatusService.instance();
        if (service == null) { sink.say("محتاج تفعّل صلاحية نشر الحالة من إعدادات إمكانية الوصول"); return; }
        sink.log("بنشر حالة: " + text);
        sink.say("بنشر الحالة...");
        service.postStatus(text, new WhatsAppStatusService.Callback() {
            public void onStep(String message) { sink.log("• " + message); sink.say(message); }
            public void onDone(boolean ok, String message) { sink.done(ok, message); }
        });
    }

    private static void message(Context ctx, String name, String text, Sink sink) {
        if (name == null || name.trim().length() == 0) { sink.say("قول لمين أبعت الرسالة"); return; }
        Contacts.P p = Contacts.find(ctx, name);
        if (p == null) { sink.say("مش لاقي «" + name + "» في جهات الاتصال"); return; }
        if (!Wa.installed(ctx)) { sink.say("واتساب مش متسطب على التليفون"); return; }
        boolean ok = Wa.openChat(ctx, p.number, text == null ? "" : text);
        if (ok) {
            sink.say(text == null || text.length() == 0 ? "فتحت شات " + p.name : "جهزت الرسالة لـ " + p.name + " — دوس إرسال");
            sink.log("واتساب: " + p.name + " — " + p.number);
        } else {
            sink.say("مش قادر أفتح واتساب");
        }
    }
}
