package ai.ingobia.voice;

import android.content.Context;

/**
 * Asks a model to plan inside an app the app has never seen, and lets the phone decide whether anything of
 * that answer may exist.
 *
 * The order is fixed and none of it is optional: the session guard first, so a screen that failed twice is
 * not asked about again; then the request, which carries his sentence, what he asked for, the package and
 * the skeleton, and nothing else; then RoutePlan.parse(), so a malformed or over-reaching answer never
 * becomes an object; then RouteGate, so a plan for another app or for something not on his screen is
 * refused. What comes back is a plan that passed all of it, or a refusal with his sentence. Running it is
 * RouteExec's job, one step at a time, and only a run whose every expectation was met may be learned.
 */
public final class RouteAsk {

    public interface Back {
        /** A plan that passed the parser and the gate. Still nothing has run. */
        void planned(RoutePlan plan);
        /** Nothing usable came back, and the sentence says why in his words. */
        void refused(String said, String code);
    }

    private RouteAsk() { }

    public static void ask(final Context c, final String said, final String goal, final String pkg,
                           final Skel now, final Back back) {
        if (RouteSession.refused(pkg, now)) {
            // two failures on this screen: asking a third time is a loop, and loops are how a confident
            // model wastes his time
            Trail.add(c, RouteSession.STOPPED);
            SafeLog.add("ROUTE", "STOPPED", digestOf(now));
            if (back != null) back.refused(RouteSession.STOPPED, "STOPPED");
            return;
        }
        final String key = digestOf(now);
        Thread t = new Thread(new Runnable() {
            public void run() {
                String code = "";
                String why = "";
                RoutePlan plan = null;
                try {
                    String prompt = RoutePrompt.build(said, goal, pkg, now);
                    SafeLog.add("ROUTE", "ASK", key);
                    Trail.add(c, "بسأل الموديل يخطط الشاشة: " + key);
                    String model = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE)
                            .getString("cloud_model", "");
                    String providerId = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE)
                            .getString("cloud_provider", "groq");
                    String base = c.getSharedPreferences("ingobia", Context.MODE_PRIVATE)
                            .getString("cloud_base", "");
                    String apiKey = KeyRing.key(c);
                    if (model.length() == 0 || !Providers.canCall(apiKey)) {
                        refuse(c, back, model.length() == 0
                                ? "مفيش موديل متظبط — هفتحلك الإعدادات تظبطه"
                                : "مفيش مفتاح — الخطة السحابية محتاجة مفتاح، هفتحلك الإعدادات تزقه", "NO_KEY");
                        return;
                    }
                    Cloud.Result r = Cloud.chat(c, Providers.resolve(providerId, base), model, apiKey, prompt);
                    if (!r.ok) {
                        // a refused key and a broken provider are two different problems and he is told which
                        String fail = r.rejected() ? "BAD_KEY" : "PROVIDER";
                        note(pkg, now, fail);
                        refuse(c, back, r.rejected()
                                ? "المزوّد رفض المفتاح — المفتاح نفسه مش النت"
                                : "المزوّد مردّش: " + r.text, fail);
                        return;
                    }
                    plan = RoutePlan.parse(r.text);
                    if (plan == null) {
                        note(pkg, now, "MALFORMED");
                        refuse(c, back, "الخطة اللي رجعت مش مظبوطة — مش هنفذ حاجة", "MALFORMED");
                        return;
                    }
                    RouteGate.Verdict v = RouteGate.check(plan, pkg, now);
                    if (!v.ok) {
                        note(pkg, now, v.why);
                        refuse(c, back, v.said, v.why);
                        return;
                    }
                    // one line per cloud plan: what was asked, what came back, what the phone accepted
                    SafeLog.add("ROUTE", "OK", key + " " + plan.steps.size() + "S");
                    Trail.add(c, "خطة من السحابة: " + plan.steps.size() + " خطوة، وعدت الفحص");
                    plan.skelDigest = key;
                    if (back != null) back.planned(plan);
                } catch (Throwable e) {
                    note(pkg, now, "THREW");
                    refuse(c, back, "حصلت مشكلة وأنا بخطط — مش هنفذ حاجة", "THREW");
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    /** A failure is counted against the screen it happened on, so the third ask never happens. */
    /** Opens the confirmation screen for a plan that passed the gate. Nothing runs until he presses. */
    public static void show(Context c, RoutePlan plan) {
        if (c == null || plan == null || !plan.usable()) return;
        try {
            android.content.Intent i = new android.content.Intent(c, ConfirmRoute.class);
            i.putExtra(ConfirmRoute.EXTRA_PKG, plan.pkg);
            i.putExtra(ConfirmRoute.EXTRA_TOKEN,
                    Token.put("route", plan.encode(), System.currentTimeMillis()));
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            Trail.add(c, "شاشة الخطة مش بتفتح: " + t.getClass().getSimpleName());
        }
    }

    private static void note(String pkg, Skel now, String code) {
        RouteSession.noteFailure(pkg, now);
        SafeLog.add("ROUTE", "REFUSED", code + " " + digestOf(now));
    }

    private static void refuse(Context c, Back back, String said, String code) {
        Trail.add(c, "التخطيط: " + said);
        SafeLog.add("ROUTE", "SAID", code);
        if (back != null) back.refused(said, code);
    }

    private static String digestOf(Skel s) { return s == null ? "?" : s.digest(); }
}
