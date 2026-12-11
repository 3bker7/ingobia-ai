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

    // ---- one rule: nothing is dialled without the confirmation screen ----
    static final int REQ_CONTACTS = 51;
    static final int REQ_CALLLOG = 52;

    public static void onPermissionAnswer(Context ctx, int req, int[] res) {
        boolean ok = res != null && res.length > 0 && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (!ok) {
            waitingCmd = null;
            waitingSink = null;
            Speak.say(ctx, "من غير الاذن مش هينفع");
            return;
        }
        if (waitingCmd != null && waitingSink != null) {
            final Command c = waitingCmd;
            final Sink sink = waitingSink;
            waitingCmd = null;
            waitingSink = null;
            execute(ctx, c, sink);
        }
    }

    private static Command waitingCmd;
    private static Sink waitingSink;

    private static void ask(Context ctx, Command c, Sink sink, String perm, int code, String why) {
        waitingCmd = c;
        waitingSink = sink;
        Speak.say(ctx, why);
        Home h = Home.live;
        if (h != null) {
            try { h.requestPermissions(new String[]{perm}, code); } catch (Throwable ignored) { }
        }
    }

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
            case Command.LAST_CALL: lastCall(ctx, sink); break;
            case Command.MISSED_CALLS: missedCalls(ctx, sink); break;
            case Command.SEARCH_IN: searchIn(ctx, c.target, c.text, sink); break;
            default: sink.say("مش فاهم الأمر");
        }
    }

    private static boolean allowed(Context ctx, String perm) {
        return ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private static void call(Context ctx, String name, Sink sink) {
        if (name == null || name.trim().length() == 0) {
            sink.say("مفيش اسم");
            Speak.say(ctx, "مفيش اسم");
            return;
        }
        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Command again = new Command();
            again.type = Command.CALL;
            again.target = name;
            ask(ctx, again, sink, Manifest.permission.READ_CONTACTS, REQ_CONTACTS, "محتاج جهات الاتصال");
            return;
        }
        Contacts.Match m = Contacts.find2(ctx, name);
        if (m == null) {
            sink.say("مش لاقي حد اسمه " + name);
            Speak.say(ctx, "مش لاقي حد اسمه " + name);
            return;
        }
        // nothing dials from here: the confirmation screen decides
        try {
            Intent i = new Intent(ctx, ConfirmCall.class);
            i.putExtra(ConfirmCall.EXTRA_NAME, m.p.name);
            i.putExtra(ConfirmCall.EXTRA_NUMBER, m.p.number);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            sink.say("اتأكد من المكالمة");
        } catch (Throwable t) {
            sink.say("مش قادر أفتح شاشة التأكيد");
            Speak.say(ctx, "مش قادر أفتح شاشة التأكيد");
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
        if (name == null || name.trim().length() == 0) { sink.say("مفيش اسم تطبيق"); return; }
        AppIndex.Hit h = AppIndex.resolve(ctx, name);
        if (h == null) {
            // not an app name: treat it as something to play or search for, e.g. «شغل قرآن»
            Media.Result r = Media.play(ctx, name);
            sink.say(r.message);
            sink.log(r.message);
            if (r.code == Media.NEEDS_PICK) {
                MainActivity act = MainActivity.live;
                if (act != null) act.askMusicApp(name);
                return;
            }
            if (r.code == Media.OK) Speak.say(ctx, r.message);
            return;
        }
        try {
            ctx.startActivity(h.intent);
            sink.say("فتحت " + h.label);
            sink.log("فتحت تطبيق: " + h.label);
        } catch (Throwable t) {
            sink.say("مش قادر أفتح «" + name + "»");
        }
    }

    private static void status(Context ctx, String text, final Sink sink) {
        if (text == null || text.trim().length() == 0) { sink.say("مفيش نص"); return; }
        WhatsAppStatusService service = WhatsAppStatusService.instance();
        if (service == null) { sink.say("الحالة محتاجة إذن"); return; }
        sink.log("بنشر حالة: " + text);
        sink.say("بنشر الحالة...");
        service.postStatus(text, new WhatsAppStatusService.Callback() {
            public void onStep(String message) { sink.log("• " + message); sink.say(message); }
            public void onDone(boolean ok, String message) { sink.done(ok, message); }
        });
    }

    private static void message(Context ctx, String name, String text, Sink sink) {
        if (name == null || name.trim().length() == 0) { sink.say("مفيش اسم"); return; }
        Contacts.Match m2 = Contacts.find2(ctx, name);
        if (m2 == null) { sink.say("مش لاقي «" + name + "» في جهات الاتصال"); return; }
        if (m2.ambiguous) { sink.say("أكتر من واحد بنفس الاسم"); return; }
        Contacts.P p = m2.p;
        if (!Wa.installed(ctx)) { sink.say("واتساب مش متسطب على التليفون"); return; }
        boolean ok = Wa.openChat(ctx, p.number, text == null ? "" : text);
        if (ok) {
            sink.say(text == null || text.length() == 0 ? "فتحت شات " + p.name : "جهزت الرسالة لـ " + p.name);
            sink.log("واتساب: " + p.name + " — " + p.number);
        } else {
            sink.say("مش قادر أفتح واتساب");
        }
    }

    private static void lastCall(Context ctx, Sink sink) {
        if (!allowed(ctx, Manifest.permission.READ_CALL_LOG)) {
            Command again = new Command();
            again.type = Command.LAST_CALL;
            ask(ctx, again, sink, Manifest.permission.READ_CALL_LOG, REQ_CALLLOG, "محتاج سجل المكالمات");
            return;
        }
        android.database.Cursor cur = null;
        try {
            cur = ctx.getContentResolver().query(android.provider.CallLog.Calls.CONTENT_URI,
                    new String[]{android.provider.CallLog.Calls.NUMBER,
                                 android.provider.CallLog.Calls.CACHED_NAME,
                                 android.provider.CallLog.Calls.TYPE,
                                 android.provider.CallLog.Calls.DATE},
                    null, null, android.provider.CallLog.Calls.DATE + " DESC LIMIT 1");
            if (cur == null || !cur.moveToNext()) { sink.say("سجل المكالمات فاضي"); return; }
            String number = cur.getString(0);
            String name = cur.getString(1);
            int type = cur.getInt(2);
            long when = cur.getLong(3);
            String who = name != null && name.trim().length() > 0 ? name
                    : (number == null || number.trim().length() == 0 ? "رقم مجهول" : number);
            String kind;
            if (type == android.provider.CallLog.Calls.MISSED_TYPE) kind = "آخر مكالمة فايتة من ";
            else if (type == android.provider.CallLog.Calls.INCOMING_TYPE) kind = "آخر حد كلمك ";
            else kind = "آخر مكالمة كانت مع ";
            String ago = (String) android.text.format.DateUtils.getRelativeTimeSpanString(when,
                    System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS);
            String line = kind + who + " — " + ago;
            sink.say(line);
            sink.log("سجل المكالمات: " + line);
            Speak.say(ctx, line);
        } catch (Throwable t) {
            sink.say("مش قادر أقرا سجل المكالمات");
        } finally {
            if (cur != null) cur.close();
        }
    }

    private static void missedCalls(Context ctx, Sink sink) {
        if (!allowed(ctx, Manifest.permission.READ_CALL_LOG)) {
            Command again = new Command();
            again.type = Command.MISSED_CALLS;
            ask(ctx, again, sink, Manifest.permission.READ_CALL_LOG, REQ_CALLLOG, "محتاج سجل المكالمات");
            return;
        }
        android.database.Cursor cur = null;
        try {
            cur = ctx.getContentResolver().query(android.provider.CallLog.Calls.CONTENT_URI,
                    new String[]{android.provider.CallLog.Calls.NUMBER,
                                 android.provider.CallLog.Calls.CACHED_NAME,
                                 android.provider.CallLog.Calls.DATE},
                    android.provider.CallLog.Calls.TYPE + " = " + android.provider.CallLog.Calls.MISSED_TYPE,
                    null, android.provider.CallLog.Calls.DATE + " DESC LIMIT 5");
            if (cur == null || !cur.moveToNext()) { sink.say("مفيش مكالمات فايتة"); return; }
            StringBuilder sb = new StringBuilder("مكالمات فايتة: ");
            int n = 0;
            do {
                String number = cur.getString(0);
                String name = cur.getString(1);
                String who = name != null && name.trim().length() > 0 ? name
                        : (number == null || number.trim().length() == 0 ? "رقم مجهول" : number);
                if (n > 0) sb.append("، ");
                sb.append(who);
                n++;
            } while (cur.moveToNext() && n < 5);
            String line = sb.toString();
            sink.say(line);
            sink.log(line);
            Speak.say(ctx, line);
        } catch (Throwable t) {
            sink.say("مش قادر أقرا سجل المكالمات");
        } finally {
            if (cur != null) cur.close();
        }
    }

    private static void searchIn(Context ctx, String app, String query, Sink sink) {
        Media.Result r = Media.searchIn(ctx, app, query);
        sink.say(r.message);
        sink.log(r.message);
        if (r.code == Media.OK) Speak.say(ctx, r.message);
    }
}
