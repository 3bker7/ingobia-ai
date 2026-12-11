package ai.ingobia.voice;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

/**
 * One plan, one button, in order. Every step was resolved before the screen opened: the person and the
 * number come from his own contacts, the app comes from the app list, and the text is exactly what he
 * dictated. Nothing here asks the model anything again, and nothing runs until the screen hands back the
 * pending plan. A step that fails stops the walk and says which step it was and what did not run.
 */
public final class PlanRun {

    private PlanRun() { }

    /** The sentences the screen shows, with the note the parser wanted said, if any. */
    public static String screenText(Plan p, String note) {
        StringBuilder sb = new StringBuilder();
        if (note != null && note.length() > 0) sb.append(note).append('\n');
        sb.append(p.describe());
        return sb.toString();
    }

    /** Resolves every step against his phone. Returns null and says why when one step cannot be resolved. */
    public static Plan prepare(Context c, Brain.Proposal p) {
        List<Action> steps = p.steps.isEmpty()
                ? java.util.Collections.singletonList(p.action) : p.steps;
        Plan plan = new Plan();
        for (int i = 0; i < steps.size(); i++) {
            Action a = steps.get(i);
            String name = "";
            String number = "";
            String resolved = a.target;
            if (Action.CALL.equals(a.verb) || Action.SEND.equals(a.verb)) {
                Contacts.Match m = Contacts.find2(c, a.target);
                if (m == null || m.p == null) return null;
                if (m.ambiguous) return null;      // never a guess: he picks the person, then confirms
                name = m.p.name;
                number = m.p.number;
            } else if (Action.OPEN.equals(a.verb) || Action.SEARCH.equals(a.verb)) {
                AppDictionary.Answer an = Apps.resolve(c, a.target);
                if (an == null || !an.opens()) return null;
                resolved = an.key;
                name = an.label;
            }
            plan.add(new Plan.Step(a, name, number, Actions.describe(a, name, number)));
        }
        return plan;
    }

    /** Opens the one screen that lists every step, and stores the plan it is showing. */
    public static String show(Context c, Plan plan, String note) {
        String id = Pending.put(plan, System.currentTimeMillis());
        Intent i = new Intent(c, ConfirmPlan.class);
        i.putExtra(ConfirmPlan.EXTRA_ID, id);
        i.putExtra(ConfirmPlan.EXTRA_TEXT, screenText(plan, note));
        i.putExtra(ConfirmPlan.EXTRA_PLAN, plan.encode());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
        return id;
    }

    /** Walks the confirmed plan. Runs off the main thread; the last thing it does is speak the outcome. */
    public static void run(final Context c, final Plan plan) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                int total = plan.steps.size();
                for (int i = 0; i < total; i++) {
                    Plan.Step s = plan.steps.get(i);
                    String why = one(c, s);
                    if (why != null) {
                        int left = total - i - 1;
                        String line = "وقفت عند الخطوة " + (i + 1) + " من " + total + ": " + s.line
                                + " — " + why + (left > 0 ? " والباقي ماتنفذش" : "");
                        Trail.add(c, "الخطة: " + line);
                        Speak.say(c, line);
                        return;
                    }
                }
                String done = total == 1 ? "خلصت: " + plan.steps.get(0).line
                        : "خلصت الـ" + total + " خطوات كلها";
                Trail.add(c, "الخطة: " + done);
                Speak.say(c, done);
            }
        });
        t.setDaemon(true);
        t.start();
    }

    /** One step. Null when it happened, otherwise the Arabic reason it did not. */
    private static String one(Context c, Plan.Step s) {
        Action a = s.action;
        if (Action.OPEN.equals(a.verb)) {
            AppIndex.Hit h = AppIndex.hitFor(c, a.target, s.name);
            if (h == null) return "مش لاقي البرنامج";
            try {
                c.startActivity(h.intent);
                return null;
            } catch (Throwable t) {
                return "مش قادر أفتحه";
            }
        }
        if (Action.CALL.equals(a.verb)) {
            if (c.checkSelfPermission(android.Manifest.permission.CALL_PHONE)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return "إذن الاتصال مقفول";
            if (s.number == null || s.number.trim().length() == 0) return "مفيش رقم";
            try {
                Intent i = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(s.number)));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
                return null;
            } catch (Throwable t) {
                return "مش قادر أتصل";
            }
        }
        if (Action.SEND.equals(a.verb)) {
            if (!Wa.installed(c)) return "واتساب مش متسطب";
            return Wa.openChat(c, s.number, a.arg(0)) ? null : "مش قادر أفتح واتساب";
        }
        if (Action.STATUS.equals(a.verb)) {
            WhatsAppStatusService svc = WhatsAppStatusService.instance();
            if (svc == null) return "الحالة محتاجة إذن الوصول";
            final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            final boolean[] ok = {false};
            final Context ctx = c;
            svc.postStatus(a.arg(0), new WhatsAppStatusService.Callback() {
                public void onStep(String message) { Trail.add(ctx, "الحالة: " + message); }
                public void onDone(boolean good, String message) { ok[0] = good; latch.countDown(); }
            });
            try { latch.await(30, java.util.concurrent.TimeUnit.SECONDS); }
            catch (InterruptedException e) { return "اتقطعت"; }
            return ok[0] ? null : "الحالة ماتنشرتش";
        }
        if (Action.SEARCH.equals(a.verb)) {
            Media.Result r = Media.searchIn(c, s.name, a.arg(0));
            return r.code == Media.OK ? null : "مش قادر أدور جواه";
        }
        return "خطوة مش معروفة";
    }
}
