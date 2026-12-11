package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

/**
 * One utterance, one action: the model is asked what to do, its answer becomes data, the owner sees
 * exactly what will happen, and only then does the app do it. The model never decides who to call or
 * what number: the name is looked up in his own contacts, and a name that is not there is asked about,
 * never guessed. A reply that is not usable JSON is reported and nothing happens.
 */
public final class BrainRun {

    public interface Report {
        void onStep(String line);
        void onDone(String message);
    }

    private BrainRun() { }

    /** Runs on its own thread; every step goes to the report and to the log. */
    public static void ask(final Context c, final String said, final Report r) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                try { askNow(c, said, r); }
                catch (Throwable e) {
                    Trail.add(c, "العقل وقع: " + e.getClass().getSimpleName());
                    done(c, r, "حصلت مشكلة — مفيش حاجة اتنفذت");
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static void askNow(Context c, String said, Report r) {
        String key = KeyVault.load(c);
        if (!Providers.canCall(key)) { done(c, r, "مفيش مفتاح — الزقه في الخانة الأول"); return; }
        if (!Net.online(c)) { done(c, r, "مفيش نت — دي حاجة محتاجة نت"); return; }
        String providerId = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).getString("cloud_provider", "groq");
        String model = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).getString("cloud_model", "");
        if (model.length() == 0) { done(c, r, "اختار موديل الأول من «هات الموديلات»"); return; }

        List<String> apps = new ArrayList<String>();
        try {
            List<AppDictionary.App> all = Apps.dictionary(c).apps();
            for (int i = 0; i < all.size() && i < 40; i++) apps.add(all.get(i).label());
        } catch (Throwable ignored) { }

        String prompt = Brain.prompt(apps, said);
        long t0 = System.currentTimeMillis();
        step(c, r, "بنسأل الموديل عن: «" + said + "»");
        Cloud.Result reply = Cloud.chat(c, Providers.byId(providerId), model, key, prompt);
        long ms = System.currentTimeMillis() - t0;
        if (!reply.ok) { done(c, r, "الموديل مش راضي: " + reply.text); return; }
        step(c, r, "رد في " + ms + " مللي");

        Brain.Proposal p = Brain.parse(reply.text);
        if (!p.ok) {
            // a reply that is not usable JSON is said out loud and nothing happens: no retry, no guessing
            done(c, r, "الموديل مردّش أمر مفهوم (" + p.why + ") — مفيش حاجة اتنفذت");
            return;
        }
        step(c, r, "فهمت: " + p.action.line());

        if (Action.ASK.equals(p.action.verb)) {
            done(c, r, "الموديل بيسأل: " + p.action.target);
            return;
        }
        String name = "";
        String number = "";
        String resolved = p.action.target;
        if (Action.CALL.equals(p.action.verb) || Action.SEND.equals(p.action.verb)) {
            Contacts.Match m = Contacts.find2(c, p.action.target);
            if (m == null || m.p == null) {
                done(c, r, "مش لاقي «" + p.action.target + "» في جهات اتصالك — قولّي اسم تاني");
                return;
            }
            if (m.ambiguous) {
                done(c, r, "فيه أكتر من «" + p.action.target + "» في جهات اتصالك — قول الاسم كامل");
                return;
            }
            name = m.p.name;
            number = m.p.number;
        } else if (Action.OPEN.equals(p.action.verb)) {
            AppDictionary.Answer a = Apps.resolve(c, p.action.target);
            if (a == null || !a.opens()) { done(c, r, "مش لاقي برنامج «" + p.action.target + "»"); return; }
            resolved = a.key;
            name = a.label;
        }

        final String what = Actions.describe(p.action, name, number);
        if (!p.needsConfirm || Action.CALL.equals(p.action.verb) || Action.STATUS.equals(p.action.verb)) {
            // opening an app has no button, and a call or a status has the app's own confirmation
            // screen (ConfirmCall / ConfirmStatus): one confirmation, never two in a row
            execute(c, p.action, resolved, name, number, r);
            return;
        }
        try {
            Intent i = new Intent(c, ConfirmAction.class);
            i.putExtra(ConfirmAction.EXTRA_WHAT, what);
            i.putExtra(ConfirmAction.EXTRA_VERB, p.action.verb);
            i.putExtra(ConfirmAction.EXTRA_TARGET, resolved);
            i.putExtra(ConfirmAction.EXTRA_NAME, name);
            i.putExtra(ConfirmAction.EXTRA_NUMBER, number);
            i.putExtra(ConfirmAction.EXTRA_TEXT, p.action.arg(0));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            done(c, r, "اتأكد: " + what);
        } catch (Throwable t) {
            done(c, r, "مش قادر أفتح شاشة التأكيد");
        }
    }

    /** Runs the confirmed action through the paths the app already had, and says what really happened. */
    static void execute(final Context c, final Action a, String target, String name, String number, final Report r) {
        final Command cmd = Actions.toCommand(a, target, number);
        if (cmd == null) { done(c, r, "الأمر ده مش مدعوم للتنفيذ"); return; }
        if (!permissionsOk(c, a, r)) return;
        Trail.add(c, "تنفيذ من العقل: " + a.line());
        Runner.execute(c, cmd, new Runner.Sink() {
            public void say(String message) { step(c, r, message); }
            public void log(String line) { Trail.add(c, "العقل: " + line); }
            public void done(boolean ok, String message) { BrainRun.done(c, r, message); }
        });
    }

    /** The brain button lives on a screen where Runner's own permission request has nobody to ask. */
    static boolean permissionsOk(Context c, Action a, Report r) {
        if (Action.CALL.equals(a.verb)) {
            if (c.checkSelfPermission(android.Manifest.permission.CALL_PHONE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                done(c, r, "إذن الاتصال مقفول — افتح الإعدادات واسمحله");
                return false;
            }
            if (c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                done(c, r, "إذن جهات الاتصال مقفول — افتح الإعدادات واسمحله");
                return false;
            }
        }
        if (Action.SEND.equals(a.verb)) {
            AppDictionary.Answer wa = Apps.resolve(c, "واتساب");
            if (wa == null || !wa.opens()) {
                done(c, r, "واتساب مش متسطب على التليفون");
                return false;
            }
        }
        return true;
    }

    private static void step(Context c, Report r, String line) {
        Diagnostics.add("brain", "", "", 0, "step", line);
        if (r != null) r.onStep(line);
    }

    private static void done(Context c, Report r, String line) {
        Trail.add(c, "العقل: " + line);
        Diagnostics.add("brain", "", "", 0, "done", line);
        if (r != null) r.onDone(line);
    }
}
