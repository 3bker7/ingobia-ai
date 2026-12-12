package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

/**
 * One utterance, one plan: the model is asked what to do, its answer becomes data, the owner sees every
 * step on one screen, and only then does the app do it. The model never decides who to call or
 * what number: the name is looked up in his own contacts, and a name that is not there is asked about,
 * never guessed. A reply that is not usable JSON is reported and nothing happens.
 */
public final class BrainRun {

    /** The local answer taking over, with the reason the model did not give one. */
    public interface Fallback {
        void run(String why);
    }

    public interface Report {
        void onStep(String line);
        void onDone(String message);
    }

    private BrainRun() { }

    /** Runs on its own thread; every step goes to the report and to the log. */
    public static void ask(final Context c, final String said, final Report r) {
        ask(c, said, r, null);
    }

    /**
     * The same, with a local answer to fall back on. When the model cannot be reached, or answers with
     * something unusable, the local parse of the same text runs instead of the command being dropped.
     */
    public static void ask(final Context c, final String said, final Report r, final Fallback fallback) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                try { askNow(c, said, r, fallback); }
                catch (Throwable e) {
                    Trail.add(c, "العقل وقع: " + e.getClass().getSimpleName());
                    done(c, r, "حصلت مشكلة — مفيش حاجة اتنفذت");
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static void askNow(Context c, String said, Report r, Fallback fallback) {
        String key = KeyRing.key(c);
        if (!Providers.canCall(key)) { fall(c, r, fallback, "مفيش مفتاح — الزقه في الخانة الأول"); return; }
        if (!Net.online(c)) { fall(c, r, fallback, "مفيش نت — دي حاجة محتاجة نت"); return; }
        String providerId = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).getString("cloud_provider", "groq");
        String base = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).getString("cloud_base", "");
        String model = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE).getString("cloud_model", "");
        if (model.length() == 0) { fall(c, r, fallback, "اختار موديل الأول من «هات الموديلات»"); return; }

        // what may leave the phone about his apps is decided per call, not taken for granted: nothing when
        // his sentence names an app, a few fitting names when it names none, a count when none fit
        List<String> labels = new ArrayList<String>();
        try {
            List<AppDictionary.App> all = Apps.dictionary(c).apps();
            for (int i = 0; i < all.size(); i++) labels.add(all.get(i).label());
        } catch (Throwable ignored) { }
        CloudApps.Out apps = CloudApps.choose(said, labels);
        String prompt = apps.kind == CloudApps.COUNT
                ? Brain.planPromptCount(apps.total, said)
                : Brain.planPrompt(apps.labels, said);
        // one line in his own log for every cloud call: what went out, in categories
        Trail.add(c, CloudApps.line(apps.kind));
        SafeLog.add("CLOUD", CloudApps.code(apps.kind));
        long t0 = System.currentTimeMillis();
        step(c, r, "بنسأل الموديل عن: «" + said + "»");
        Cloud.Result reply = Cloud.chat(c, Providers.resolve(providerId, base), model, key, prompt);
        long ms = System.currentTimeMillis() - t0;
        if (!reply.ok) {
            if (reply.text != null && reply.text.startsWith("اتأخر")) {
                step(c, r, "الموديل اتأخر — بنفذ محلي");
                fall(c, r, fallback, "الموديل اتأخر — فهمت محلي");
                return;
            }
            fall(c, r, fallback, "الموديل مش راضي: " + reply.text);
            return;
        }
        step(c, r, "رد في " + ms + " مللي");

        // his words went to the model once, and the model's answer is data from here on: it is never
        // sent back as an instruction, and the text he dictated is only ever a message body
        Brain.Proposal p = Brain.parsePlan(reply.text);
        if (!p.ok) {
            fall(c, r, fallback, "الموديل مردّش أمر مفهوم (" + p.why + ")");
            return;
        }
        if (Action.SAY.equals(p.action.verb)) {
            // words with nothing to run: he sees and hears them, and no button is offered
            done(c, r, p.action.target);
            return;
        }
        if (Action.ASK.equals(p.action.verb)) {
            done(c, r, "الموديل بيسأل: " + p.action.target);
            return;
        }
        if (p.note.length() > 0) step(c, r, p.note);

        PlanRun.Out out = PlanRun.prepare(c, p);
        if (out.plan == null || out.plan.empty()) {
            // a name that fits several people is a question for him, not a missing contact
            if (out.several != null && out.several.options.size() > 1 && p.steps.size() == 1) {
                try {
                    PlanRun.askWhich(c, out.several, out.asked);
                    done(c, r, out.why);
                    return;
                } catch (Throwable t) {
                    // falls through to the plain message
                }
            }
            done(c, r, out.why + " — مفيش حاجة اتنفذت");
            return;
        }
        Plan plan = out.plan;
        if (!permissionsOk(c, plan, r)) return;

        if (plan.steps.size() == 1 && !Brain.needsConfirm(plan.steps.get(0).action.verb)) {
            // opening an app has nothing to confirm because nothing leaves the phone; a search in an app
            // does go through the screen, and needsConfirm is what decides, not this comment
            step(c, r, "بينفذ: " + plan.steps.get(0).line);
            PlanRun.run(c, plan);
            return;
        }
        try {
            PlanRun.show(c, plan, p.note);
            done(c, r, "اتأكد: " + plan.describe());
        } catch (Throwable t) {
            done(c, r, "مش قادر أفتح شاشة التأكيد");
        }
    }

    /** The brain button lives on a screen where Runner's own permission request has nobody to ask. */
    static boolean permissionsOk(Context c, Plan plan, Report r) {
        for (int i = 0; i < plan.steps.size(); i++) {
            Action a = plan.steps.get(i).action;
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
            if (Action.SEND.equals(a.verb) && !Wa.installed(c)) {
                done(c, r, "واتساب مش متسطب على التليفون");
                return false;
            }
            if (Action.STATUS.equals(a.verb) && WhatsAppStatusService.instance() == null) {
                done(c, r, "الحالة محتاجة إذن الوصول من الإعدادات");
                return false;
            }
        }
        return true;
    }

    /** The local answer takes over, and he is told which one understood him. */
    private static void fall(Context c, Report r, Fallback fallback, String why) {
        if (fallback != null) {
            Route.record(Route.LOCAL, 0, true);
            Trail.add(c, "العقل: " + why + " — رجعت للمحلي");
            fallback.run(why);
            return;
        }
        done(c, r, why + " — مفيش حاجة اتنفذت");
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
