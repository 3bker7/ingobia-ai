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

    /** The three outcomes of a message live in one place so a test can hold them apart. */
    public static final String TYPED_NOT_SENT = SendWords.TYPED_NOT_SENT;
    public static final String NO_SEND_BUTTON = SendWords.NO_SEND_BUTTON;

    /** Set by the step that just ran, when it has a sentence of its own to say instead of «خلصت». */
    private static String lastSent = "";

    /** The sentences the screen shows, with the note the parser wanted said, if any. */
    public static String screenText(Plan p, String note) {
        StringBuilder sb = new StringBuilder();
        if (note != null && note.length() > 0) sb.append(note).append('\n');
        sb.append(p.describe());
        return sb.toString();
    }

    /** What came back from reading the plan against his phone: a plan, or the reason there is none. */
    public static final class Out {
        public final Plan plan;
        public final String why;
        /** Set when the only problem is that more than one contact fits, so he can be asked which one. */
        public final Contacts.Match several;
        public final Action asked;
        Out(Plan p, String why, Contacts.Match several, Action asked) {
            this.plan = p; this.why = why; this.several = several; this.asked = asked;
        }
    }

    /** Resolves every step against his phone, and says which kind of no it is when a step cannot be resolved. */
    public static Out prepare(Context c, Brain.Proposal p) {
        List<Action> steps = p.steps.isEmpty()
                ? java.util.Collections.singletonList(p.action) : p.steps;
        // «افتح فيسبوك وافتح الملف الشخصي» is one visit: the profile is folded into the app it lives in, so the
        // plan opens the app once and presses the profile instead of looking for a second program
        steps = ProfileTap.merge(steps);
        Plan plan = new Plan();
        for (int i = 0; i < steps.size(); i++) {
            Action a = steps.get(i);
            String name = "";
            String number = "";
            String resolved = a.target;
            // the sentence named the action and not the thing: ask, instead of reporting that «» was not found
            String ask = Actions.askForMissing(a.verb, a.target);
            if (ask.length() > 0) return new Out(null, ask, null, a);
            if (Action.CALL.equals(a.verb) || Action.SEND.equals(a.verb)) {
                Contacts.Match m = Contacts.find2(c, a.target);
                if (m == null || m.p == null) {
                    return new Out(null, "مش لاقي «" + a.target + "» في جهات اتصالك", null, a);
                }
                if (m.ambiguous) {
                    // never a guess: several people fit, so he is asked which one, not told it is missing
                    return new Out(null, "فيه أكتر من واحد اسمه «" + a.target + "» — لازم تختار مين", m, a);
                }
                name = m.p.name;
                number = m.p.number;
                if (Action.CALL.equals(a.verb)) {
                    String why = Dial.whyNot(name, number);
                    if (why.length() > 0) return new Out(null, why, null, a);
                }
            } else if (Action.OPEN.equals(a.verb) || Action.SEARCH.equals(a.verb) || Action.PUBLISH_POST.equals(a.verb)) {
                // «الصفحة الشخصية» is a place inside an app: looking for a program with that name found none,
                // and the sentence now says what it is instead of pretending the program is missing
                if (Action.OPEN.equals(a.verb) && ProfileTarget.is(a.target)) {
                    return new Out(null, ProfileTarget.sentence(a.target), null, a);
                }
                AppDictionary.Answer an = Apps.resolve(c, a.target);
                if (an == null || !an.opens()) {
                    // the name it looked for travels with the sentence: «قولي اسمه زي ما هو على الشاشة»
                    return new Out(null, "مش لاقي برنامج اسمه «" + a.target
                            + "» — قولي اسمه زي ما هو على الشاشة", null, a);
                }
                resolved = an.key;
                name = an.label;
            }
            String line = Actions.describe(a, name, number);
            String place = ProfileTap.lineFor(name, a);
            if (place.length() > 0) line = place;
            plan.add(new Plan.Step(a, name, number, line));
        }
        return new Out(plan, "", null, null);
    }

    /** The names on screen so he picks one himself, when more than one person fits what he said. */
    public static void askWhich(Context c, Contacts.Match m, Action a) {
        int n = Math.min(m.options.size(), Pick.MAX_OPTIONS);
        String[] names = new String[n];
        String[] numbers = new String[n];
        for (int i = 0; i < n; i++) {
            names[i] = m.options.get(i).p.name;
            numbers[i] = m.options.get(i).p.number;
        }
        Intent i = new Intent(c, ChooseContact.class);
        i.putExtra(ChooseContact.EXTRA_NAMES, names);
        i.putExtra(ChooseContact.EXTRA_NUMBERS, numbers);
        i.putExtra(ChooseContact.EXTRA_ASKED, a.target);
        i.putExtra(ChooseContact.EXTRA_MODE, Action.CALL.equals(a.verb)
                ? ChooseContact.MODE_CALL : ChooseContact.MODE_MESSAGE);
        if (Action.SEND.equals(a.verb)) i.putExtra(ChooseContact.EXTRA_TEXT, a.arg(0));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }

    /**
     * A compound sentence becomes one plan: the same screen, one press, steps in order, stopping at the
     * first failure. Returns false when the sentence is not a clean split, so the caller keeps the old
     * single-command behaviour.
     */
    public static boolean fromParts(Context c, String sentence) { return fromParts(c, sentence, Split.PARSER); }

    /**
     * The same, with a reader that can also ask the intent model what a half means. The model never runs
     * anything: it only says whether a half is a request at all, and the plan it produces goes through the
     * same single confirmation and the same contact resolution as any other plan.
     */
    public static boolean fromParts(Context c, String sentence, Split.Read read) {
        Out o = plan(c, sentence, read);
        if (o == null) return false;
        return apply(c, o);
    }

    /**
     * The half of a compound sentence that touches his phone: the split, the model's opinion of each half, and
     * every step resolved against contacts and installed apps. All of it is IPC or file reading, so it is kept in
     * one place with nothing that draws in it, and the caller decides which thread it runs on.
     */
    static Out plan(Context c, String sentence, Split.Read read) {
        List<String> parts = Split.parts(sentence, read);
        if (parts.size() < 2) return null;
        Brain.Proposal p = SplitPlan.proposal(parts, read);
        if (p == null) return null;
        return prepare(c, p);
    }

    /** The half he sees: one screen, one question, or one sentence. Runs on the thread that draws. */
    static boolean apply(Context c, Out o) {
        if (o.plan == null) {
            if (o.several != null) { askWhich(c, o.several, o.asked); return true; }
            String why = o.why == null ? "مش قادر أجهز الخطوات" : o.why;
            Trail.add(c, "الخطة: " + why);
            Speak.say(c, why);
            return true;
        }
        show(c, o.plan, "");
        return true;
    }

    /** Told whether the sentence was handled, back on the thread that draws. */
    public interface Answered {
        void answered(boolean handled);
    }

    /**
     * The same decision as fromParts, for a caller standing on the thread that draws: the phone is read off that
     * thread and the answer comes back to it. The order is the whole point - the reading finishes first, then the
     * screen opens - so nothing is ever shown before it is ready, and the screen keeps drawing in between.
     */
    public static void fromPartsAsync(final Context c, final String sentence, final Answered then) {
        Later.off(new Runnable() {
            public void run() {
                Out got = null;
                try {
                    got = plan(c, sentence, Split.PARSER);
                } catch (Throwable t) {
                    got = null;   // a sentence that could not be read is not a plan, and the old path keeps it
                }
                final Out o = got;
                Later.main(new Runnable() {
                    public void run() {
                        boolean handled = false;
                        if (o != null) handled = apply(c, o);
                        if (then != null) then.answered(handled);
                    }
                });
            }
        });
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
        run(c, plan, SendOnce.freshId(System.currentTimeMillis()));
    }

    /**
     * The same, with the confirmation this run belongs to. The send record is keyed on it, so one press is one
     * send and a second press on the same screen is absorbed, while an identical message later is a new press.
     */
    public static void run(final Context c, final Plan plan, final String confirmationId) {
        Notice.begin(plan.steps.size() == 1 ? plan.steps.get(0).line : plan.steps.size() + " خطوات");
        Thread t = new Thread(new Runnable() {
            public void run() {
                int total = plan.steps.size();
                for (int i = 0; i < total; i++) {
                    Plan.Step s = plan.steps.get(i);
                    // one record per step: a plan may carry two sends, and the second must not be refused by
                    // the record of the first. One press is still one send per step.
                    String why = one(c, s, confirmationId + "#" + i);
                    if (why != null) {
                        int left = total - i - 1;
                        String line = "وقفت عند الخطوة " + (i + 1) + " من " + total + ": " + s.line
                                + " — " + why + (left > 0 ? " والباقي ماتنفذش" : "");
                        Trail.add(c, "الخطة: " + line);
                        Notice.failed(line);
                        Speak.say(c, line);
                        return;
                    }
                }
                String said = lastSent;
                lastSent = "";
                String done = said.length() > 0 ? said
                        : (total == 1 ? "خلصت: " + plan.steps.get(0).line
                        : "خلصت الـ" + total + " خطوات كلها");
                Trail.add(c, "الخطة: " + done);
                Notice.result(done);
                Speak.say(c, done);
            }
        });
        t.setDaemon(true);
        t.start();
    }

    /**
     * Starts the self-explorer toward «search» in this app, and waits for it. True when it finished cleanly,
     * which means the way in is now learned; the search itself is then his next request, never typed here.
     */
    private static boolean learnWayIn(Context c, String appName) {
        WhatsAppStatusService svc = WhatsAppStatusService.instance();
        if (svc == null) return false;
        AppIndex.Hit h = AppIndex.hitFor(c, appName, appName);
        if (h == null || h.intent == null || h.intent.getComponent() == null) return false;
        final String pkg = h.intent.getComponent().getPackageName();
        if (pkg == null || pkg.length() == 0) return false;
        // a route it already learned is walked first, and the confirmation screen he just pressed is the
        // confirmation an OBSERVED route needs. Only when there is no route at all does it learn one.
        if (hasRoute(c, pkg)) {
            final java.util.concurrent.CountDownLatch wl = new java.util.concurrent.CountDownLatch(1);
            final boolean[] walked = {false};
            svc.walk(pkg, Dest.SEARCH, appName, true, new WhatsAppStatusService.Callback() {
                public void onStep(String message) { }
                public void onDone(boolean good, String message) { walked[0] = good; wl.countDown(); }
            });
            try { wl.await(20, java.util.concurrent.TimeUnit.SECONDS); }
            catch (InterruptedException ignored) { }
            if (walked[0]) return true;
        }
        if (!WhatsAppStatusService.selfExploreOn(c)) return false;
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final boolean[] ok = {false};
        svc.selfExplore(pkg, appName, Dest.SEARCH, new WhatsAppStatusService.Callback() {
            public void onStep(String message) { }
            public void onDone(boolean good, String message) { ok[0] = good; latch.countDown(); }
        });
        try { latch.await(20, java.util.concurrent.TimeUnit.SECONDS); }
        catch (InterruptedException e) { return false; }
        return ok[0];
    }

    /**
     * Types into the search field a route named, and returns "" when the words went in. Anything else comes
     * back as the sentence to say. It never invents a field: the route has to have recorded one for search.
     */
    private static String typeSearch(Context c, String appName, String phrase, String stepVerb) {
        WhatsAppStatusService svc = WhatsAppStatusService.instance();
        if (svc == null || phrase == null || phrase.trim().length() == 0) return Typing.NO_FIELD;
        AppIndex.Hit h = AppIndex.hitFor(c, appName, appName);
        if (h == null || h.intent == null || h.intent.getComponent() == null) return Typing.NO_FIELD;
        String pkg = h.intent.getComponent().getPackageName();
        java.util.List<AppMap.Screen> all = Maps.screens(c);
        for (int i = 0; i < all.size(); i++) {
            AppMap.Screen sc = all.get(i);
            if (!sc.pkg.equals(pkg)) continue;
            // the mapped screen has to be the screen in front: a field with the same id on a screen that is
            // only similar is a field he never saw, and typing into it is typing into something unknown
            String now = svc.screenSignature();
            if (sc.signature.length() > 0 && now.length() > 0 && !sc.signature.equals(now)) continue;
            java.util.List<Typing.Field> fields = new java.util.ArrayList<Typing.Field>();
            for (int j = 0; j < sc.nodes.size(); j++) {
                AppMap.Node n = sc.nodes.get(j);
                fields.add(new Typing.Field(n.id, n.label, n.kind));
            }
            // the step's own verb, not a constant: a guard that is always handed "SEARCH" can never fire
            Typing.Decision d = Typing.forSearch(stepVerb, fields);
            if (!d.typing()) continue;
            String why = svc.typeInto(pkg, d.field.id, phrase.trim());
            if (why.length() == 0) return "";
            return why;
        }
        return Typing.NO_FIELD;
    }

    /** True when this phone has already learned a screen for that app. */
    private static boolean hasRoute(Context c, String pkg) {
        java.util.List<AppMap.Screen> all = Maps.screens(c);
        for (int i = 0; i < all.size(); i++) if (all.get(i).pkg.equals(pkg)) return true;
        return false;
    }

    /** The number he approved, checked against the contacts as they are now. "" when it may go ahead. */
    private static String revalidated(Context c, String name, String number) {
        java.util.List<String[]> live = new java.util.ArrayList<String[]>();
        try {
            java.util.List<Contacts.P> now = Contacts.fresh(c);
            for (int i = 0; i < now.size(); i++) live.add(new String[]{now.get(i).name, now.get(i).number});
        } catch (Throwable t) {
            live = null;
        }
        return Revalidate.said(Revalidate.check(name, number, live), name);
    }

    /** One step. Null when it happened, otherwise the Arabic reason it did not. */
    private static String one(Context c, Plan.Step s, String confirmationId) {
        Action a = s.action;
        if (Action.OPEN.equals(a.verb)) {
            // the app opens and the profile is pressed inside it: the press is the step, not the launch
            if (Dest.PROFILE.equals(a.arg(0))) {
                String why = ProfileRun.run(c, a.target, true);
                if (why.length() > 0) return why;
                lastSent = ProfileTap.reached(s.name, "");
                return null;
            }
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
            // the number he approved, checked once more against the contacts as they are now: the list he was
            // resolved from can be two minutes old, and a number that changed is not the one he approved
            String moved = revalidated(c, s.name, s.number);
            if (moved.length() > 0) { Trail.add(c, "الرقم: " + moved); return moved; }
            // three different reasons, three different sentences: a missing number is his to fix, a refused
            // permission is a settings trip, and a refused dial is neither
            String why = Dial.whyNot(s.name, s.number);
            if (why.length() > 0) return why;
            if (c.checkSelfPermission(android.Manifest.permission.CALL_PHONE)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return Dial.NO_PERMISSION;
            try {
                Intent i = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(s.number)));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
                return null;
            } catch (Throwable t) {
                Trail.add(c, "الاتصال فشل: " + t.getClass().getSimpleName());
                return Dial.failure(t);
            }
        }
        if (Action.SEND.equals(a.verb)) {
            if (!Wa.installed(c)) return "واتساب مش متسطب";
            // the same live check before a message: a number that moved is not the one he approved
            String moved = revalidated(c, s.name, s.number);
            if (moved.length() > 0) { Trail.add(c, "الرقم: " + moved); return moved; }
            WhatsAppStatusService svc = WhatsAppStatusService.instance();
            if (svc == null) {
                // without the accessibility service the app can only prefill the box, and it says exactly that
                return Wa.openChat(c, s.number, a.arg(0)) ? TYPED_NOT_SENT : "مش قادر أفتح واتساب";
            }
            final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            final String[] code = {"TYPED"};
            svc.sendMessage(s.number, s.name, a.arg(0), confirmationId, new WhatsAppStatusService.Callback() {
                public void onStep(String message) { Trail.add(c, "الرسالة: " + message); }
                public void onDone(boolean good, String message) { code[0] = message; latch.countDown(); }
            });
            try { latch.await(35, java.util.concurrent.TimeUnit.SECONDS); }
            catch (InterruptedException e) { Attempts.finished(System.currentTimeMillis(), false); return TYPED_NOT_SENT; }
            // the send is the one place the app knows the outcome for certain: "SENT" or it is not done, and the
            // attempt counter closes on that and not on the call having been made (16 December)
            Attempts.finished(System.currentTimeMillis(), "SENT".equals(code[0]));
            if ("SENT".equals(code[0])) { lastSent = SendWords.sentTo(s.name); return null; }
            if ("NOBUTTON".equals(code[0])) return NO_SEND_BUTTON;
            // "TYPED" is the only case where something really was typed. Anything else the service says is its
            // own sentence about what happened - already sent, unknown, the wrong chat - and it is the truth, so
            // it is returned as it is instead of being replaced by "I typed it and could not press send".
            if ("TYPED".equals(code[0])) return TYPED_NOT_SENT;
            return code[0] == null || code[0].length() == 0 ? "مفيش حاجة اتبعتت" : code[0];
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
            Attempts.finished(System.currentTimeMillis(), ok[0]);
            try { latch.await(30, java.util.concurrent.TimeUnit.SECONDS); }
            catch (InterruptedException e) { return "اتقطعت"; }
            return ok[0] ? null : "الحالة ماتنشرتش";
        }
        if (Action.SEARCH.equals(a.verb)) {
            // the plan's own search step may type, and only here: the phrase from his request, into the
            // field a learned route named for search, in the app he named, behind the confirmation he
            // already pressed. The walker's refusal of edit nodes is untouched.
            String typed = typeSearch(c, s.name, a.arg(0), a.verb);
            if ("".equals(typed)) return null;
            Media.Result r = Media.searchIn(c, s.name, a.arg(0));
            if (r.code == Media.OK) return null;
            // the deep link did not work. If the app is the one in front, let it learn the way in once,
            // inside its bounds: this is the only place the self-explorer is ever started, and only
            // because he asked for something inside this app.
            if (learnWayIn(c, s.name)) return null;
            return "مش قادر أدور جواه";
        }
        return "خطوة مش معروفة";
    }
}
