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
        /**
         * Handed to a screen he has to answer: not a result, and nothing may be learned from it. The default
         * is a non-success so an older caller can never turn "a screen opened" into "it worked".
         */
        default void handed(String message) { done(false, message); }
    }

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();

    // ---- one rule: nothing is dialled without the confirmation screen ----
    static final int REQ_CONTACTS = 51;
    static final int REQ_CALLLOG = 52;
    static final int REQ_CONTACTS_MSG = 53;

    public static void onPermissionAnswer(Context ctx, int req, int[] res) {
        boolean ok = res != null && res.length > 0 && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        // only the command that asked with this exact code, and only if it is still fresh
        Ask.Req waiting = Ask.take(req);
        boolean expired = Ask.lastExpired();
        if (!ok) {
            Speak.say(ctx, "من غير الاذن مش هينفع");
            return;
        }
        if (waiting == null) {
            // an answer to something that is no longer waiting runs nothing, and says so when it went stale
            if (expired) Speak.say(ctx, "الأمر فات — قوله تاني");
            return;
        }
        if (waiting.sink instanceof Sink) execute(ctx, waiting.cmd, (Sink) waiting.sink);
    }

    private static void ask(Context ctx, Command c, Sink sink, String perm, int code, String why) {
        Home h = Home.live;
        if (h == null) {
            // no screen to ask on: say what is missing instead of keeping the command waiting forever
            Ask.clear();
            sink.say(why);
            Speak.say(ctx, why);
            return;
        }
        Ask.put(c, sink, code);
        Speak.say(ctx, why);
        try { h.requestPermissions(new String[]{perm}, code); } catch (Throwable ignored) { }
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
                // every command reports its own verdict here, so this is the one place the attempt counter learns
                // whether the request was carried out or only started (16 December: a call is not a proof)
                Attempts.finished(System.currentTimeMillis(), ok);
                MAIN.post(new Runnable() { public void run() { sink.done(ok, message); } });
            }
            public void handed(final String message) {
                MAIN.post(new Runnable() { public void run() { sink.handed(message); } });
            }
        };
        POOL.execute(new Runnable() {
            public void run() {
                try {
                    runNow(ctx, c, ui);
                } catch (Throwable t) {
                    // a command that threw did not finish, whatever it looked like from the outside
                    Attempts.finished(System.currentTimeMillis(), false);
                    ui.say("حصل خطأ وأنا بنفّذ الأمر");
                }
            }
        });
    }

    private static void runNow(Context ctx, Command c, Sink sink) {
        switch (c.type) {
            case Command.CALL:
                // two names in one call: the app asks which one first instead of dialling a name that is not a person
                if (c.text != null && c.text.length() > 0) { sink.say(c.text); break; }
                call(ctx, c.target, sink);
                break;
            case Command.DIAL: dial(ctx, c.target, sink); break;
            case Command.OPEN_APP: open(ctx, c, c.target, sink); break;
            case Command.WA_STATUS: status(ctx, c.text, c.raw, sink); break;
            case Command.WA_MESSAGE:
                // THE SEND GATE, at the one place a message leaves (main's order, 22 December, after «بعت طرد» sent an
                // empty message on the phone): no words, no send; a sentence the money guard knows is not a message.
                // This is here rather than in the service because the service has more than one way into a command,
                // and the phone proved it - the gate in the local path did not stop a message the model proposed.
                if (c.text == null || c.text.trim().length() == 0) {
                    sink.say("أبعت إيه؟");
                    sink.done(false, "أبعت إيه؟");
                    return;
                }
                if (c.raw != null && MoneyGuard.is(c.raw)) {
                    sink.say(MoneyGuard.LINE);
                    sink.done(false, MoneyGuard.LINE);
                    return;
                }
                message(ctx, c.target, c.text, sink); break;
            case Command.LAST_CALL: lastCall(ctx, sink); break;
            case Command.MISSED_CALLS: missedCalls(ctx, sink); break;
            case Command.SEARCH_IN: searchIn(ctx, c.target, c.text, sink); break;
            case Command.BROWSE: browse(ctx, c.target, sink); break;
            case Command.UPDATE: update(ctx, sink); break;
            case Command.REMEMBER: remember(ctx, c.text, sink); break;
            case Command.RECALL: recall(ctx, c.text, sink); break;
            case Command.UNDO: undo(ctx, c, sink); break;
            case Command.SHOT: shot(ctx, sink); break;
            case Command.LOCK: lock(ctx, c, sink); break;
            case Command.SETTING: sink.say(SettingRun.open(ctx, c.target)); break;
            case Command.LAST_OUT: lastOut(ctx, sink); break;
            case Command.CALLS_FROM: callsFrom(ctx, c.target, sink); break;
            case Command.SAY: sink.say(c.text == null || c.text.length() == 0 ? "مش فاهم" : c.text); break;
            default: sink.say("مش فاهم الأمر");
        }
    }

    /**
     * «اقفل الشاشة»: the power button, said out loud. A lock setting is refused by name; a missing permission is said
     * once with where to turn it on, and never asked for by the app itself.
     */
    private static void lock(Context ctx, Command c, Sink sink) {
        if (c != null && c.text != null && c.text.length() > 0) { sink.say(c.text); return; }
        sink.say(LockRun.lock(ctx));
    }

    /**
     * «خد لقطة شاشة»: the screen as a picture. The taking itself belongs to the accessibility service that is already
     * running; below Android 11 the phone has no way to do it without him holding the screen, and the app says so
     * instead of taking something that is not the screen.
     */
    private static void shot(Context ctx, final Sink sink) {
        if (android.os.Build.VERSION.SDK_INT < 30) { sink.say(Shot.OLD); return; }
        WhatsAppStatusService svc = WhatsAppStatusService.instance();
        if (svc == null) { sink.say(Shot.NO_ACCESS); return; }
        sink.say(Shot.TAKING);
        svc.shot(new java.util.function.Consumer<String>() {
            public void accept(String line) { sink.say(line == null || line.length() == 0 ? Shot.FAILED : line); }
        });
    }

    /**
     * «ارجع اللي عملته»: the last reminder the app set is taken off his phone. Anything else is named and refused -
     * a message that has left cannot be brought back, and pretending otherwise is worse than saying so.
     */
    private static void undo(Context ctx, Sink sink) {
        undo(ctx, null, sink);
    }

    private static void undo(Context ctx, Command c, Sink sink) {
        // a day that has passed: said out loud, and nothing is taken back
        if (c != null && c.text != null && c.text.length() > 0) { sink.say(c.text); return; }
        long now = System.currentTimeMillis();
        if (!Undo.has(now)) { sink.say(Undo.NOTHING); return; }
        String kind = Undo.kind(now);
        if (Undo.REMINDER.equals(kind)) {
            long at = Undo.at(now);
            String what = Undo.what(now);
            try {
                if (ReminderStore.undo(ctx, Undo.reminderId(now))) sink.say(Undo.line(at, what));
                else sink.say("التذكير ده مش موجود عندي دلوقتي");
                Undo.clear();
            } catch (RuntimeException e) {
                sink.say("مش قادر أشيل التذكير دلوقتي");
            }
            return;
        }
        Undo.clear();
        sink.say(Undo.CANNOT);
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
            // say what was not found, then ask the question he can answer (main, 23 December)
            String line = Roles.notFound(name);
            sink.say(line);
            Speak.say(ctx, line);
            return;
        }
        if (m.ambiguous) {
            // more than one person fits, or the name is not certain: he picks, then confirms
            choose(ctx, name, m, ChooseContact.MODE_CALL, null, sink);
            return;
        }
        // nothing dials from here: the confirmation screen decides
        try {
            Intent i = new Intent(ctx, ConfirmCall.class);
            i.putExtra(ConfirmCall.EXTRA_TOKEN, Token.put("call",
                    (m.p.name == null ? "" : m.p.name) + "\u0001" + (m.p.number == null ? "" : m.p.number),
                    System.currentTimeMillis()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            sink.say("اتأكد من المكالمة");
        } catch (Throwable t) {
            sink.say("مش قادر أفتح شاشة التأكيد");
            Speak.say(ctx, "مش قادر أفتح شاشة التأكيد");
        }
    }

    /** The one road past an unclear name: names and numbers on screen, then the usual confirmation. */
    private static void choose(Context ctx, String asked, Contacts.Match m, String mode, String text, Sink sink) {
        int n = Math.min(m.options.size(), Pick.MAX_OPTIONS);
        if (n == 0) {
            sink.say("مش لاقي حد اسمه " + asked);
            Speak.say(ctx, "مش لاقي حد اسمه " + asked);
            return;
        }
        String[] names = new String[n];
        String[] numbers = new String[n];
        for (int i = 0; i < n; i++) {
            names[i] = m.options.get(i).p.name;
            numbers[i] = m.options.get(i).p.number;
        }
        try {
            Intent i = new Intent(ctx, ChooseContact.class);
            i.putExtra(ChooseContact.EXTRA_NAMES, names);
            i.putExtra(ChooseContact.EXTRA_NUMBERS, numbers);
            i.putExtra(ChooseContact.EXTRA_ASKED, asked);
            i.putExtra(ChooseContact.EXTRA_MODE, mode);
            if (text != null) i.putExtra(ChooseContact.EXTRA_TEXT, text);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            // the screen says it once; speaking here too made two voices talk over each other
            sink.say(n == 1 ? "أكد الاسم" : "مين فيهم؟");
        } catch (Throwable t) {
            sink.say("مش قادر أفتح شاشة الأسماء");
            Speak.say(ctx, "مش قادر أفتح شاشة الأسماء");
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

    /** «شغل» asks for something to play; «افتح» asks for an app. Only the first may end up in a media app. */
    private static boolean playVerb(Command c) {
        String n = ArabicText.normText(c == null ? "" : c.raw);
        return n.startsWith("شغل") || n.startsWith("غني") || n.startsWith("سمعني") || n.contains("شغل لي");
    }

    private static void open(Context ctx, Command cmd, String name, Sink sink) {
        if (name == null || name.trim().length() == 0) { sink.say("مفيش اسم تطبيق"); return; }
        // A command of the phone is never looked up as a program. Owner order, 17 December: «شغل الكشاف» and
        // «علي الصوت» ended at «مش لاقي تطبيق اسمه TORCH_ON», because a capability id was handed to the program
        // table. The gate is here, at the one place that looks a program up, and it is the only one: an id with
        // a handler runs, an id without one answers «مش بعرف أنفذها» - never a program name he will not find.
        if (Capability.handles(name)) {
            String app = Capability.appWord(name);
            // the phone's own program behind the id: the alarm, the calculator. Opened by its Arabic word.
            if (app.length() > 0) { open(ctx, cmd, app, sink); return; }
            String line = CapabilityRun.run(ctx, name, cmd.raw);
            sink.log("من التليفون: " + Capability.kind(name) + " «" + name + "»");
            sink.say(line);
            Speak.say(ctx, line);
            // a panel is not a change: the app opened it and the press is his, so this is not a success
            boolean did = !Capability.PANEL.equals(Capability.kind(name));
            sink.done(did, line);
            return;
        }
        // «افتح الملف الشخصي جوه فيسبوك»: a place inside an app, not a second app - opened and then pressed
        String[] chat = PersonAsk.of(name);
        if (chat != null) { openChat(ctx, chat[0], chat[1], sink); return; }
        String[] place = ProfileTap.splitDest(name);
        if (place != null) { openPlace(ctx, place[0], place[1], sink); return; }
        if (ProfileTarget.is(name)) { sink.say(ProfileTap.needApp()); return; }
        // the dictionary first: exact name, then a near name, then what is installed — and it says why
        AppDictionary.Answer known = Apps.resolve(ctx, name);
        if (known != null && known.opens()) {
            AppIndex.Hit quick = AppIndex.hitFor(ctx, known.key, name);
            if (quick != null) { launch(ctx, quick, name, sink); return; }
        }
        if (known != null && known.kind == AppDictionary.CHOOSE) {
            java.util.List<AppIndex.Hit> shortlist = new java.util.ArrayList<AppIndex.Hit>();
            for (int i = 0; i < known.choices.size(); i++) {
                AppIndex.Hit h = AppIndex.hitFor(ctx, known.choices.get(i).pkg, name);
                if (h != null) shortlist.add(h);
            }
            if (!shortlist.isEmpty()) { ChooseApp.show(ctx, name, shortlist, sink); return; }
        }
        // the engine often hands over the rest of the sentence with the app name, so try the whole
        // thing, then two words, then one: «افتح الواتساب ومن شرحالة…» must still find واتساب
        String[] words = name.trim().split("\\s+");
        AppIndex.Hit h = null;
        for (int take = words.length; take >= 1 && h == null; take--) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < take; i++) { if (i > 0) sb.append(' '); sb.append(words[i]); }
            String candidate = sb.toString();
            h = AppIndex.resolve(ctx, candidate);
            if (h != null) break;
            java.util.List<AppIndex.Hit> all = AppIndex.rank(ctx, candidate);
            if (all.size() == 1) { h = all.get(0); break; }
            if (all.size() > 1) {
                // genuinely close: he picks once from a short list, and that pick is remembered
                ChooseApp.show(ctx, candidate, all.subList(0, Math.min(3, all.size())), sink);
                return;
            }
        }
        if (h != null) { launch(ctx, h, name, sink); return; }
        if (playVerb(cmd)) {
            // «شغل قرآن» is not an app: it is something to play in whatever app he chose for that
            Media.Result r = Media.play(ctx, name);
            sink.say(r.message);
            sink.log(r.message);
            if (r.code == Media.NEEDS_PICK) { ChooseApp.ask(ctx, name, sink); return; }
            if (r.code == Media.OK) Speak.say(ctx, r.message);
            return;
        }
        sink.say("مش لاقي تطبيق اسمه " + name);
        Speak.say(ctx, "مش لاقي تطبيق اسمه " + name);
    }

    /**
     * Opens the app and presses the profile inside it, off the main thread, and says what happened either way.
     *
     * <p>«فتحت» is not a proof and neither is a press that never happened: the sentence that comes back is the
     * walk's own, or the place it stopped at.
     */
    /** A person by name inside an app: open, search, type, press - and say where it stopped if it did. */
    private static void openChat(final Context ctx, final String appName, final String person, final Sink sink) {
        sink.say(PersonAsk.line(person, appName));
        sink.log("شات جوه برنامج: " + person + " في " + appName);
        Thread t = new Thread(new Runnable() {
            public void run() {
                String why = PersonRun.run(ctx, appName, person, true);
                if (why.length() == 0) {
                    String done = PersonAsk.reached(person, appName);
                    sink.say(done);
                    sink.done(true, done);
                    return;
                }
                sink.say(why);
                sink.done(false, why);
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static void openPlace(final Context ctx, final String appName, final String dest, final Sink sink) {
        sink.say(ProfileTap.planLine(dest, appName));
        sink.log("بروفايل جوه برنامج: " + appName);
        Thread t = new Thread(new Runnable() {
            public void run() {
                String why = ProfileRun.run(ctx, appName, dest, true);
                if (why.length() == 0) {
                    String done = ProfileTap.reachedFor(dest, appName, "");
                    sink.say(done);
                    sink.done(true, done);
                    return;
                }
                sink.say(why);
                sink.done(false, why);
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static void launch(final Context ctx, final AppIndex.Hit h, final String name, final Sink sink) {
        try {
            ctx.startActivity(h.intent);
            sink.say("فتحت " + h.label);
            sink.log("فتحت تطبيق: " + h.label);
            // «فتحت» is what the app did, not what happened: the proof is which package is in front a moment later,
            // the same rule the routine engine uses (16 December: a call is not a proof)
            MAIN.postDelayed(new Runnable() {
                public void run() {
                    String front = WhatsAppStatusService.lastFrontPkg();
                    boolean ok = Launcher.opened(front, pkgOf(h.intent));
                    sink.done(ok, ok ? "التطبيق في المقدمة: " + h.label : "التطبيق ماجاش في المقدمة");
                }
            }, 1200);
        } catch (Throwable t) {
            sink.say("مش قادر أفتح «" + name + "»");
            sink.done(false, "مش قادر أفتح «" + name + "»");
        }
    }

    /** The package an intent is going to open, or "" when the intent does not say. */
    static String pkgOf(Intent i) {
        if (i == null) return "";
        try {
            if (i.getComponent() != null && i.getComponent().getPackageName() != null) return i.getComponent().getPackageName();
            if (i.getPackage() != null) return i.getPackage();
        } catch (Throwable ignored) { }
        return "";
    }



    private static void status(Context ctx, String text, String raw, final Sink sink) {
        // the same question the parser path asks when a status carries no text (ListeningService, «انشر حالة» alone):
        // a mangled verb like «انززل حالة تصبح على خير» reaches here through the model, and «مفيش نص» tells him
        // nothing he can answer (19 December, decision 174)
        if (text == null || text.trim().length() == 0) { sink.say(Body.ASK_STATUS); return; }
        WhatsAppStatusService service = WhatsAppStatusService.instance();
        if (service == null) { sink.say("الحالة محتاجة إذن"); return; }
        // nothing is published from here: the screen asks first, and only its «انشر» posts
        try {
            Intent confirm = new Intent(ctx, ConfirmStatus.class);
            confirm.putExtra(ConfirmStatus.EXTRA_TOKEN,
                    Token.put("status", text, System.currentTimeMillis()));
            confirm.putExtra(ConfirmStatus.EXTRA_RAW, raw == null ? "" : raw);
            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(confirm);
            sink.log("فاتح تأكيد الحالة: " + text);
            // opening a screen is not a result: nothing is learned here. What he actually posted comes back
            // from the service that posted it, and only then may the phrase become a habit.
            sink.handed("اتأكد من الحالة الأول");
        } catch (Throwable t) {
            sink.done(false, "مش قادر أفتح شاشة التأكيد");
        }
    }

    private static void message(Context ctx, String name, String text, Sink sink) {
        if (name == null || name.trim().length() == 0) { sink.say("مفيش اسم"); return; }
        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            Command again = new Command();
            again.type = Command.WA_MESSAGE;
            again.target = name;
            again.text = text;
            ask(ctx, again, sink, Manifest.permission.READ_CONTACTS, REQ_CONTACTS_MSG, "محتاج جهات الاتصال");
            return;
        }
        Contacts.Match m2 = Contacts.find2(ctx, name);
        if (m2 == null) { sink.say("مش لاقي «" + name + "» في جهات الاتصال"); return; }
        if (m2.ambiguous) { choose(ctx, name, m2, ChooseContact.MODE_MESSAGE, text, sink); return; }
        Contacts.P p = m2.p;
        // one gate for both paths: a name that fitted one person and a name he picked from a list
        int route = SendGate.route(Wa.installed(ctx), text);
        if (route == SendGate.NOTHING) { sink.say("واتساب مش متسطب على التليفون"); return; }
        if (route == SendGate.OPEN_CHAT) {
            // nothing to send yet: open the chat so he can type it himself
            sink.say(Wa.openChat(ctx, p.number, "") ? "فتحت شات " + p.name : "مش قادر أفتح واتساب");
            return;
        }
        // one gate: the confirmation screen names the person and the words, and only then does anything send
        PlanRun.show(ctx, SendGate.plan(p.name, p.number, text), "");
        sink.say("اتأكد من الرسالة");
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
                    null, null, android.provider.CallLog.Calls.DATE + " DESC");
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
            sink.log("آخر مكالمة: اتقرأت (النوع " + type + ")");
            sink.log("سجل المكالمات: " + line);
            Speak.say(ctx, line);
        } catch (Throwable t) {
            // the permission was granted to get this far, so this is the read itself failing
            String why = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
            Trail.add(ctx, "سجل المكالمات: القراءة فشلت — " + why);
            sink.say("القراءة نفسها فشلت: " + why);
        } finally {
            if (cur != null) cur.close();
        }
    }

    /**
     * «مين آخر حد كلمته»: the last call he made (Muse's fifth set, S11, 19 December). Read from the same log as the
     * other two questions, with the type that means outgoing.
     */
    private static void lastOut(Context ctx, Sink sink) {
        if (!allowed(ctx, Manifest.permission.READ_CALL_LOG)) {
            Command again = new Command();
            again.type = Command.LAST_OUT;
            ask(ctx, again, sink, Manifest.permission.READ_CALL_LOG, REQ_CALLLOG, "محتاج سجل المكالمات");
            return;
        }
        android.database.Cursor cur = null;
        try {
            cur = ctx.getContentResolver().query(android.provider.CallLog.Calls.CONTENT_URI,
                    new String[]{android.provider.CallLog.Calls.NUMBER,
                                 android.provider.CallLog.Calls.CACHED_NAME,
                                 android.provider.CallLog.Calls.DATE},
                    android.provider.CallLog.Calls.TYPE + " = " + android.provider.CallLog.Calls.OUTGOING_TYPE,
                    null, android.provider.CallLog.Calls.DATE + " DESC");
            if (cur == null || !cur.moveToNext()) { sink.say("مفيش مكالمات طالعة من عندك"); return; }
            String number = cur.getString(0);
            String name = cur.getString(1);
            String who = name != null && name.trim().length() > 0 ? name
                    : (number == null || number.trim().length() == 0 ? "رقم مجهول" : number);
            String ago = (String) android.text.format.DateUtils.getRelativeTimeSpanString(cur.getLong(2),
                    System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS);
            sink.say("آخر حد كلمته " + who + " — " + ago);
        } catch (Throwable t) {
            sink.say("مقدرتش أقرا سجل المكالمات");
        } finally {
            if (cur != null) try { cur.close(); } catch (Throwable ignored) { }
        }
    }

    /**
     * «فيه مكالمات من محمود»: the calls from one person (S12). The log is searched by the name he said, and when the
     * name is in none of them the app says so instead of staying silent.
     */
    private static void callsFrom(Context ctx, String who, Sink sink) {
        if (who == null || who.trim().length() == 0) { sink.say("مكالمات من مين؟"); return; }
        if (!allowed(ctx, Manifest.permission.READ_CALL_LOG)) {
            Command again = new Command();
            again.type = Command.CALLS_FROM;
            again.target = who;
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
                    null, null, android.provider.CallLog.Calls.DATE + " DESC");
            if (cur == null) { sink.say("مقدرتش أقرا سجل المكالمات"); return; }
            String wanted = NameSlot.norm(Normalize.of(who));
            int count = 0;
            String lastWhen = "";
            while (cur.moveToNext() && count < 500) {
                String name = cur.getString(1);
                String number = cur.getString(0);
                String n = NameSlot.norm(Normalize.of(name == null ? "" : name));
                if (n.length() == 0 || !n.contains(wanted)) continue;
                count++;
                if (count == 1) {
                    lastWhen = (String) android.text.format.DateUtils.getRelativeTimeSpanString(cur.getLong(3),
                            System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS);
                }
            }
            if (count == 0) { sink.say("مفيش مكالمات من " + who); return; }
            sink.say("فيه " + Calc.toArabicDigits("" + count) + " مكالمة من " + who + " — آخرها " + lastWhen);
        } catch (Throwable t) {
            sink.say("مقدرتش أقرا سجل المكالمات");
        } finally {
            if (cur != null) try { cur.close(); } catch (Throwable ignored) { }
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
                    null, android.provider.CallLog.Calls.DATE + " DESC");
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
            // the log keeps the count, never who called him: he forwards this log to someone else
            sink.log("مكالمات فايتة: " + n);
            Speak.say(ctx, line);
        } catch (Throwable t) {
            // the permission was granted to get this far, so this is the read itself failing
            String why = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
            Trail.add(ctx, "سجل المكالمات: القراءة فشلت — " + why);
            sink.say("القراءة نفسها فشلت: " + why);
        } finally {
            if (cur != null) cur.close();
        }
    }

    /**
     * Reading about something on the web, on the screen.
     *
     * <p>The browser is opened with a URL, then the screen is read and one step at a time is taken. The sentence
     * that comes back is the run's verdict, which says the count behind a choice, or why it stopped, or that the
     * loop ran and learned nothing - so a run is never reported as progress it did not make.
     */
    /** «افتكر إن …»: his words are written before they are said back, and a failed write says so. */
    private static void remember(Context ctx, String text, Sink sink) {
        String body = Facts.body(text);
        if (body.length() == 0) { sink.say(Facts.nothingToKeep()); return; }
        Facts f = FactsFile.load(ctx);
        if (f == null) {
            String m = "مش قادر أقرا اللي محفوظ عندك — مأضفتش حاجة عشان مايضيعش اللي عندك";
            sink.say(m);
            sink.done(false, m);
            return;
        }
        f.remember(body, System.currentTimeMillis());
        String said = FactsFile.save(ctx, f) ? Facts.kept(body) : Facts.notSaved();
        sink.say(said);
        sink.log(said);
        sink.done(FactsFile.load(ctx) != null, said);
    }

    /** «فاكر إيه عن …»: answered from what was kept, and an empty answer is a sentence, never silence. */
    private static void recall(Context ctx, String topic, Sink sink) {
        Facts f = FactsFile.load(ctx);
        if (f == null) { sink.say("مش قادر أقرا اللي محفوظ عندك — جرب تاني"); return; }
        String said;
        if (f.empty()) {
            said = Facts.nothingKept();
        } else if (topic == null || topic.trim().length() == 0) {
            java.util.List<String> last = f.recent(5);
            StringBuilder sb = new StringBuilder("فاكر: ");
            for (int i = 0; i < last.size(); i++) { if (i > 0) sb.append("، "); sb.append(last.get(i)); }
            said = sb.toString();
        } else {
            String hit = f.recall(topic);
            said = hit.length() > 0 ? Facts.about(topic, hit) : Facts.nothingAbout(topic);
        }
        sink.say(said);
        sink.log(said);
        sink.done(true, said);
    }

    /**
     * «حدّث نفسك»: the same card he can press, opened and already asking - one button, and the answer said out
     * loud either way. No net is said plainly here, because here he asked.
     */
    private static void update(Context ctx, final Sink sink) {
        if (!Net.online(ctx)) {
            sink.say(UpdateNotice.noNet());
            sink.done(false, UpdateNotice.noNet());
            return;
        }
        try {
            Intent i = new Intent(ctx, MainActivity.class);
            i.putExtra(MainActivity.EXTRA_UPDATE, true);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            String said = "فاتح التحديث — بيسأل على أحدث نسخة، والزرار تحت";
            sink.say(said);
            sink.done(true, said);
        } catch (Throwable t) {
            String said = UpdateNotice.failed("مش قادر أفتح شاشة التحديث");
            sink.say(said);
            sink.done(false, said);
        }
    }

    private static void browse(Context ctx, String goal, Sink sink) {
        if (goal == null || goal.trim().length() == 0) {
            sink.say("مش عارف أقرا عن إيه");
            return;
        }
        if (!Browser.open(ctx, goal)) {
            String m = "مش قادر أفتح المتصفح";
            sink.say(m);
            Speak.say(ctx, m);
            return;
        }
        sink.say("فاتح أدور على «" + goal.trim() + "»");
        // THE PAGE IS A CONDITION (rule 34): the browser has drawn something to read when it has drawn it, so the
        // wait is for a screen with nodes, not for two settle-times added together
        final WhatsAppStatusService waitSvc = WhatsAppStatusService.instance();
        Wait.until(new Wait.Cond() {
            public boolean holds() { return waitSvc != null && waitSvc.cands() != null && !waitSvc.cands().isEmpty(); }
        }, Wait.STEP_MS, Wait.CAP_MS);
        WhatsAppStatusService svc = WhatsAppStatusService.instance();
        if (svc == null) {
            String m = "خدمة القراءة مش شغالة — افتح إنجوبيا وشغّلها";
            sink.say(m);
            Speak.say(ctx, m);
            return;
        }
        LinkStore store = new LinkStore(new java.io.File(ctx.getFilesDir(), "links.tsv"));
        BrainLog brain = new BrainLog(new java.io.File(ctx.getFilesDir(), "brain.jsonl"));
        // two modes, chosen from the request itself (his rule 22:04): an explanation is a conversation, a named thing
        // wants the pages. A deep read that found almost nothing hands over to the conversation, and either way every
        // sentence carries the source it came from.
        String chain = "chain-" + System.currentTimeMillis();
        String answer;
        // the service watches WhatsApp only; the page to read is in the browser, so it is widened for the read
        // and narrowed in the finally, whichever way the read ends (measured 15 December: it was never widened)
        WhatsAppStatusService.setBrowsing(true);
        try {
            if (Deep.FAST.equals(Deep.mode(goal))) {
                answer = Browser.fast(svc, goal.trim(), brain, verCode(ctx), chain);
            } else {
                answer = Browser.deep(svc, goal.trim(), store, brain, verCode(ctx));
            }
        } finally {
            WhatsAppStatusService.setBrowsing(false);
        }
        sink.say(answer);
        sink.log(answer);
        Speak.say(ctx, answer);
    }

    /** The app's own version code, for the brain's record. Zero when it cannot be read. */
    private static int verCode(Context ctx) {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionCode;
        } catch (Throwable t) {
            return 0;
        }
    }

    private static void searchIn(Context ctx, String app, String query, Sink sink) {
        Media.Result r = Media.searchIn(ctx, app, query);
        sink.say(r.message);
        sink.log(r.message);
        if (r.code == Media.OK) Speak.say(ctx, r.message);
    }
}
