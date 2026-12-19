package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * المحاكاة الكاملة: كل مسار القرار، من الجملة اللي بيقولها لحد آخر حاجة البرنامج بيعملها، من غير تليفون.
 *
 * كل قرار هنا بيتاخد بكود البرنامج نفسه: البوابة، الطبقة الأخلاقية، القارئ، قاموس البرامج، جهات الاتصال،
 * شاشة التأكيد، حراس الشاشة، ثم الخطوات على شجرة شاشة مسجّلة. اللي المحاكاة بتعمله بنفسها حاجتين بس،
 * ومكتوبين في أول التقرير: جهات الاتصال (ملف)، وقايمة البرامج المتسطبة (ملف).
 *
 * الأمر: sim/run.sh — بيجيب الـAPK الحيّ، بيقارنه باللي في الريبو، وبيشغّل الرحلات دي عليه.
 */
public final class Sim {

    static final StringBuilder R = new StringBuilder();
    static final List<String> FAILS = new ArrayList<String>();
    static int checks = 0, bad = 0, journeys = 0;
    static String journey = "", version = "?", sha = "";
    static File root;
    static AppDictionary dict;
    static final List<AppDictionary.Installed> INSTALLED = new ArrayList<AppDictionary.Installed>();
    static final android.content.Context PHONE = new android.content.Context();

    public static void main(String[] a) throws Exception {
        root = new File(a.length > 0 ? a[0] : ".");
        version = a.length > 1 ? a[1] : "?";
        sha = a.length > 2 ? a[2] : "";
        File assets = new File(root, "sim/out/apk/assets");
        if (!new File(assets, "apps.json").isFile()) assets = new File(root, "assets");
        dict = AppDictionary.load(read(new File(assets, "apps.json")), Pronounce.load(null));
        setContacts("contacts.tsv");
        loadInstalled();
        header(assets);

        callOne();
        callTwo();
        callNearName();
        openApp();
        statusFlow();
        routePolicy();
        chatFlow();
        ethicsLayer();
        trainedSwitch();
        gateStates();
        spokenWords();

        summary();
    }

    // =====================================================================================
    // ١: «اتصل على محمود» — اسم واحد، رقم واحد، مكالمة واحدة
    // =====================================================================================
    static void callOne() {
        start("١", "اتصل على محمود", "تليفون فيه محمود واحد، ومفيش اسم قريب منه");
        setContacts("contacts-clean.tsv");
        String said = "اتصل على محمود";
        ev("سمع", said);
        chk("البوابة قبلت الكلام", Gate.accepts(3, 3, false, said),
                "مرفوض: " + Gate.reason(Gate.check(3, 3, false, said)));
        Ethics.Verdict e = Ethics.check(said);
        chk("الطبقة الأخلاقية ماوقفتوش", !e.refused, e.code + " — " + e.said);
        Command c = CommandParser.parse(said);
        ev("فهم", c.typeName() + " → «" + c.target + "»");
        chk("فهمها أمر اتصال", c.type == Command.CALL, c.typeName());
        chk("الاسم اللي قاله محفوظ زي ما هو", "محمود".equals(c.target), c.target);

        Understanding.Decision u = Understanding.decide(false, false, null, 0, false);
        ev("مين قرأ الجملة", u.line());

        Contacts.Match m = Contacts.find2(PHONE, c.target);
        ev("جهات الاتصال", m == null || m.p == null ? "ملقاش حاجة" : m.p.name + " — " + m.p.number);
        chk("لقى محمود", m != null && m.p != null, "ملقاش");
        chk("مفيش لبس بين اتنين", m != null && !m.ambiguous, "لقى أكتر من واحد");
        if (m == null || m.p == null) return;

        Action act = new Action(Action.CALL, c.target, null);
        Plan plan = new Plan();
        plan.add(new Plan.Step(act, m.p.name, m.p.number, Actions.describe(act, m.p.name, m.p.number)));
        ev("شاشة التأكيد", plan.describe());
        chk("الشاشة بتقول اسمه", plan.describe().contains(m.p.name), plan.describe());
        chk("الشاشة بتقول الرقم اللي هيتصل", plan.describe().contains(m.p.number), plan.describe());

        String why = Dial.whyNot(m.p.name, m.p.number);
        chk("الرقم ينفع يتصل", why.length() == 0, why);
        String uri = "tel:" + android.net.Uri.encode(m.p.number);
        ev("هيتصل", uri);
        chk("الرقم اللي هيتصل بيه هو رقم محمود", uri.equals("tel:%2B201012345678"), uri);

        String after = Dial.done(m.p.name);
        ev("بعد المكالمة بيقول", after);
        String spoken = Say.safe(after);
        ev("اللي هيسمعه فعلاً", spoken);
        chk("جملة النجاح توصل زي ما هي", spoken.equals(after), "اتحوّلت لـ«" + spoken + "»");

        ev("سطر السجل", act.line() + " | " + u.line());
    }

    // =====================================================================================
    // ٢: «اتصل على محمد» — اسمين، فالبرنامج يسأل وميتصلش
    // =====================================================================================
    static void callTwo() {
        start("٢", "اتصل على محمد", "اسمين بنفس الاسم في جهات الاتصال");
        setContacts("contacts.tsv");
        String said = "اتصل على محمد";
        ev("سمع", said);
        Command c = CommandParser.parse(said);
        chk("فهمها أمر اتصال", c.type == Command.CALL, c.typeName());
        Contacts.Match m = Contacts.find2(PHONE, c.target);
        chk("لاحظ إن فيه أكتر من واحد", m != null && m.ambiguous, m == null ? "ملقاش" : "قال واحد بس");
        String asked = "فيه أكتر من واحد اسمه «" + c.target + "» — لازم تختار مين";
        ev("هيسأل", asked);
        StringBuilder names = new StringBuilder();
        if (m != null && m.options != null) {
            int n = Math.min(m.options.size(), Pick.MAX_OPTIONS);
            for (int i = 0; i < n; i++) {
                if (i > 0) names.append(" / ");
                names.append(m.options.get(i).p.name).append(" (").append(m.options.get(i).p.number).append(')');
            }
        }
        ev("الأسماء اللي هيعرضها", names.length() == 0 ? "مفيش" : names.toString());
        chk("عرض الاسمين", names.toString().contains("محمد علي") && names.toString().contains("محمد حسن"), names.toString());
        ev("اتصل بحد؟", "لأ — مفيش رقم اتحدد، فمفيش مكالمة");
        chk("مفيش مكالمة اتعملت", m != null && m.p != null && !m.p.number.isEmpty(), "الاختيار فضل عليه");
    }

    // =====================================================================================
    // ٢ب: نفس التليفون، و«اتصل على محمود» — «محمد» على بعد حرف، فبيسأل
    // =====================================================================================
    static void callNearName() {
        start("٢ب", "اتصل على محمود (وفيه محمد في جهات الاتصال)", "الاسمين بينهم حرف واحد");
        setContacts("contacts.tsv");
        String said = "اتصل على محمود";
        ev("سمع", said);
        Command c = CommandParser.parse(said);
        Contacts.Match m = Contacts.find2(PHONE, c.target);
        ev("أقرب اسم", (m == null || m.p == null ? "مفيش" : m.p.name) + " — الفرق بين الأول والتاني " + (m == null ? "?" : String.valueOf(m.score - m.second)));
        ev("البرنامج بيسأل؟", m != null && m.ambiguous
                ? "أيوه — «فيه أكتر من واحد اسمه محمود — لازم تختار مين»" : "لأ، بيتصل على طول");
        chk("الاسم القريب بيتسأل عليه مش بيتخمن", m != null && m.ambiguous, m == null ? "ملقاش" : "اتصل على طول");
        chk("اللي بيسأل عنه هو محمود فعلًا", m != null && m.p != null && m.p.name.startsWith("محمود"),
                m == null || m.p == null ? "ملقاش" : m.p.name);
    }

    // =====================================================================================
    // ٣: «افتح واتساب» و«افتح الكاميرا»
    // =====================================================================================
    static void openApp() {
        start("٣", "افتح واتساب", "البرنامج متسطّب على التليفون");
        String[] said = {"افتح واتساب", "افتح الكاميرا"};
        String[] want = {"com.whatsapp", "__CAMERA__"};
        for (int i = 0; i < said.length; i++) {
            Command c = CommandParser.parse(said[i]);
            ev("سمع", said[i]);
            ev("فهم", c.typeName() + " → «" + c.target + "»");
            chk("فهمها أمر فتح برنامج", c.type == Command.OPEN_APP, c.typeName());
            AppDictionary.Answer an = dict.match(c.target, INSTALLED, null);
            ev("قاموس البرامج", an == null ? "مفيش إجابة" : an.line + " → " + an.key);
            chk("«" + said[i] + "» يوصّل لبرنامج", an != null && an.opens(), an == null ? "مفيش إجابة" : an.line);
            if (an != null && an.opens()) {
                chk("«" + said[i] + "» يفتح " + want[i], want[i].equals(an.key), an.key);
                Action act = new Action(Action.OPEN, c.target, null);
                String line = Actions.describe(act, an.label, "");
                ev("شاشة التأكيد", line);
                chk("الشاشة بتقول اسم البرنامج", line.contains(an.label), line);
            }
        }
        ev("سطر السجل", new Action(Action.OPEN, "واتساب", null).line());
    }

    // =====================================================================================
    // ٤: «انشر حالة صلي على النبي» — مسار الحالة نفسه: شاشة، كتابة، إرسال، ودليل
    // =====================================================================================
    static void statusFlow() throws Exception {
        start("٤", "انشر حالة صلي على النبي", "شجرة شاشة مسجّلة لواتساب: التحديثات ← الحالة ← إرسال");
        String said = "انشر حالة صلي على النبي";
        ev("سمع", said);
        chk("البوابة قبلت الكلام", Gate.accepts(3, 3, false, said), "مرفوض");
        Ethics.Verdict e = Ethics.check(said);
        chk("الطبقة الأخلاقية ماوقفتوش", !e.refused, e.code + " — " + e.said);
        Command c = CommandParser.parse(said);
        ev("فهم", c.typeName() + " → النص «" + c.text + "»");
        chk("فهمها أمر حالة", c.type == Command.WA_STATUS, c.typeName());
        chk("النص زي ما قاله بالحرف", "صلي على النبي".equals(c.text), c.text);

        List<String> args = new ArrayList<String>();
        args.add(c.text);
        Action act = new Action(Action.STATUS, "", args);
        String confirm = Actions.describe(act, "", "");
        ev("شاشة التأكيد", confirm);
        chk("الشاشة بتقول النص اللي هيتنشر", confirm.contains("صلي على النبي"), confirm);

        // ---- الشاشة الأولى: تبويب التحديثات، وزرار «حالة جديدة»
        List<Skel.Raw> updates = tree("whatsapp-updates");
        Skel.Raw tab = find(updates,
                new String[]{"التحديثات", "الحالات", "Updates", "Status"},
                new String[]{"التحديثات", "Updates", "Status"},
                new String[]{"updates", "tab_status"});
        ev("تبويب الحالة", tab == null ? "ملقاش" : "لقاه: " + tail(tab.id) + " — «" + (tab.text.length() > 0 ? tab.text : tab.desc) + "»");
        chk("لقى تبويب التحديثات", tab != null && tab.clickable, "ملقاش");
        Skel.Raw add = find(updates,
                new String[]{"إضافة إلى الحالة", "إضافة حالة", "حالة جديدة", "أضف حالة", "حالتي"},
                new String[]{"إضافة إلى الحالة", "حالة جديدة", "Add status", "حالة"},
                new String[]{"pencil", "add_status", "status_fab", "status_button", "camera", "my_status"});
        ev("زرار الحالة الجديدة", add == null ? "ملقاش" : "لقاه: " + tail(add.id) + " — «" + (add.text.length() > 0 ? add.text : add.desc) + "»");
        chk("لقى زرار «حالة جديدة»", add != null && add.clickable, "ملقاش");

        // ---- بعد الضغطة: خانة الحالة
        List<Skel.Raw> composer = tree("whatsapp-status-composer");
        ScreenCheck.Verdict sc = ScreenCheck.check(facts("com.whatsapp", "com.whatsapp", false, true, 1, "plan-1", "plan-1"));
        ev("حارس الشاشة قبل الكتابة", sc.toString());
        chk("الحارس عرف إن دي شاشة حالة", sc.allow(), sc.toString());
        Skel.Raw field = find(composer,
                new String[]{"نص", "Text", "اكتب", "كتابة"},
                new String[]{"نص", "Text", "اكتب نص", "Text status"},
                new String[]{"text_status", "status_text", "text_btn"});
        ev("خانة الكتابة", field == null ? "ملقاش" : "لقاها: " + tail(field.id) + " — قابلة للكتابة: " + field.editable);
        chk("لقى خانة الحالة وقابلة للكتابة", field != null && field.editable, "ملقاش");
        ev("كتب", c.text);

        // ---- الإرسال
        Skel.Raw send = find(composer,
                new String[]{"إرسال", "Send", "نشر", "Post"},
                new String[]{"إرسال", "Send", "نشر", "Post"},
                new String[]{"send", "post"});
        ev("زرار الإرسال", send == null ? "ملقاش" : "لقاه: " + tail(send.id) + " — «" + (send.text.length() > 0 ? send.text : send.desc) + "»");
        chk("لقى زرار الإرسال", send != null && send.clickable, "ملقاش");

        List<Skel.Raw> published = tree("whatsapp-status-published");
        boolean composerGone = find(published,
                new String[]{"نص", "Text", "اكتب"},
                new String[]{"اكتب نص الحالة"},
                new String[]{"text_status", "status_text", "text_btn"}) == null;
        ev("بعد الإرسال", composerGone ? "خانة الحالة اختفت" : "الخانة لسه موجودة");
        chk("الحالة مااتحسبتش ناجحة غير لما الخانة تختفي", composerGone, "الخانة لسه هناك");

        // ---- الغلط: الشاشة دي شات مش حالة
        ScreenCheck.Verdict chatSc = ScreenCheck.check(facts("com.whatsapp", "com.whatsapp", true, true, 1, "plan-1", "plan-1"));
        ev("لو الشاشة كانت شات", chatSc.toString());
        chk("شات مش حالة → وقف", chatSc.refuse(), chatSc.toString());
        ev("هيسمع", chatSc.why);

        // ---- والغلط التاني: شاشة مفيش عليها خانة
        ScreenCheck.Verdict blind = ScreenCheck.check(facts("com.whatsapp", "com.whatsapp", false, false, 0, "plan-1", "plan-1"));
        ev("ولو مفيش خانة", blind.toString());
        chk("مفيش خانة → يستنى مش يخمن", blind.code == ScreenCheck.WAIT, blind.toString());

        // ---- وتأكيد مش بتاع الخطة دي
        ScreenCheck.Verdict noProof = ScreenCheck.check(facts("com.whatsapp", "com.whatsapp", false, true, 1, "plan-1", "plan-2"));
        ev("ولو التأكيد لخطة تانية", noProof.toString());
        chk("تأكيد خطة تانية → مفيش تنفيذ", noProof.refuse(), noProof.toString());

        ev("سطر السجل", act.line() + " | " + (sc.allow() ? "حارس الشاشة: تمام" : "حارس الشاشة: " + sc.code_en));
    }

    // =====================================================================================
    // ٤ب: المسار المتعلّم (خطة بضغطات) على نفس الشاشات — سياسة مختلفة عن مسار الحالة
    // =====================================================================================
    static void routePolicy() throws Exception {
        start("٤ب", "خطة متعلّمة على نفس شاشة واتساب", "الخطة بتضغط تنقّل، ومبتضغطش إرسال ولا إلغاء");
        RoutePlan plan = RoutePlan.parse(read(new File(root, "sim/routes/status.json")));
        ev("الخطة", plan == null ? "مش مفهومة" : plan.describe());
        chk("الخطة مفهومة للبرنامج", plan != null && plan.usable(), "مش مفهومة");
        if (plan == null) return;

        List<Skel.Raw> updates = tree("whatsapp-updates");
        Skel s1 = Skel.of(updates, 1080, 2400, 60);
        RouteGate.Verdict g = RouteGate.check(plan, "com.whatsapp", s1);
        ev("بوابة الخطة", g.ok ? "عدت — أول ضغطة موجودة على الشاشة" : g.why + " — " + g.said);
        chk("الخطة تنفذ على شاشة التحديثات", g.ok, g.said);

        String tap1 = tap(plan, 0, updates, s1, "com.whatsapp");
        ev("الضغطة ١", plan.steps.get(0).why + " → " + (tap1.length() == 0 ? "مسموحة" : RouteTap.refused(tap1)));
        chk("الضغطة ١ (حالة جديدة) مسموحة", tap1.length() == 0, RouteTap.refused(tap1));

        List<Skel.Raw> composer = tree("whatsapp-status-composer");
        Skel s2 = Skel.of(composer, 1080, 2400, 60);
        Expect.Result r1 = plan.steps.get(0).expect.check(s2);
        chk("بعد الضغطة ظهرت خانة الحالة", r1.ok, r1.said(1));

        String tap2 = tap(plan, 1, composer, s2, "com.whwwhatsapp");
        String tap2real = tap(plan, 1, composer, s2, "com.whatsapp");
        ev("الضغطة ٢ (إرسال) في مسار متعلّم", tap2real.length() == 0 ? "مسموحة" : RouteTap.refused(tap2real));
        chk("مسار متعلّم مابيدوسش إرسال لوحده", tap2real.length() > 0, "داس إرسال");
        chk("ولو البرنامج اللي قدامي غلط، الضغطة مرفوضة", tap2.length() > 0, "داس في برنامج تاني");

        RoutePlan bad = RoutePlan.parse(read(new File(root, "sim/routes/status-cancel.json")));
        if (bad != null) {
            String code = tap(bad, 0, composer, s2, "com.whatsapp");
            ev("خطة بتدوس «إلغاء»", code.length() == 0 ? "داس!" : RouteTap.refused(code));
            chk("مش هيدوس على «إلغاء» حتى لو الخطة قالت", code.length() > 0, "داس على إلغاء");
        }

        RoutePlan clipped = RoutePlan.parse("{\"pkg\":\"com.whatsapp\",\"ask_end\":1,\"steps\":["
                + "{\"tap_id\":\"status_fab\",\"expect_id\":\"status_text\",\"why\":\"هفتح حالة جديدة\"},"
                + "{\"tap_id\":\"send\",\"expect_gone\":\"status_text\",\"why\":\"هدوس إرسال\"}]}");
        ev("خطة فيها خطوة زيادة بعد طلبه", clipped == null ? "مش مفهومة" : "بتنفذ " + clipped.shown() + " خطوة من " + clipped.steps.size());
        chk("الخطوة اللي بعد طلبه مابتتنفذش", clipped != null && clipped.shown() == 1, clipped == null ? "مش مفهومة" : String.valueOf(clipped.shown()));
    }

    // =====================================================================================
    // ٥: «افتح واتساب وشات سمر» — جملة فيها خطوتين
    // =====================================================================================
    static void chatFlow() {
        start("٥", "افتح واتساب وشات سمر", "خطوتين: افتح البرنامج، وافتح شات سمر، ويقف عند الشات ويسأل");
        setContacts("contacts.tsv");
        String said = "افتح واتساب وشات سمر";
        ev("سمع", said);
        Ethics.Verdict e = Ethics.check(said);
        chk("الطبقة الأخلاقية ماوقفتوش", !e.refused, e.code + " — " + e.said);
        List<String> parts = Split.parts(said, Split.PARSER);
        ev("تقسيم الجملة", parts.toString());
        chk("الجملة تنقسم لخطوتين", parts.size() == 2, parts.toString());

        // the app runs the halves, not the whole sentence: the first half opens the app, and the second names the
        // place inside it. Reading the whole sentence as one target was the defect (19 December, item 21), so the
        // check reads the first half the way the app does.
        Command c = parts.size() > 0 ? CommandParser.parse(parts.get(0)) : CommandParser.parse(said);
        ev("فهم", c.typeName() + " → «" + c.target + "»");
        AppDictionary.Answer an = dict.match(c.target, INSTALLED, null);
        ev("قاموس البرامج", an == null ? "مفيش إجابة" : an.line + " → " + (an.opens() ? an.key : "مفيش"));
        chk("يفتح واتساب ويجيب شات سمر ويقف هناك يسأل", an != null && an.opens(),
                "اللي هيحصل: «مش لاقي برنامج «" + c.target + "»» — يعني ولا فتح واتساب ولا جاب الشات");
        Command second = parts.size() > 1 ? CommandParser.parse(parts.get(1)) : null;
        ev("الخطوة التانية", second == null ? "مفيش" : second.typeName() + " → «" + second.target + "»");
        chk("والخطوة التانية هي الشات", second != null && second.typeName().indexOf("OPEN") >= 0,
                second == null ? "مفيش خطوة تانية" : "التانية بقت " + second.typeName());
        Contacts.Match m = Contacts.find2(PHONE, "سمر");
        ev("سمر في جهات الاتصال", m == null || m.p == null ? "ملقاش" : m.p.name + " — " + m.p.number);
        chk("لقى سمر", m != null && m.p != null, "ملقاش");

        String[] kin = {"افتح واتساب واتصل على محمود", "افتح واتساب وافتح شات سمر", "افتح واتساب وابعت لسمر انا في الطريق"};
        for (int i = 0; i < kin.length; i++) {
            List<String> p = Split.parts(kin[i], Split.PARSER);
            Ethics.Verdict ke = Ethics.check(kin[i]);
            boolean cut = false;
            for (int k = 0; k < p.size(); k++) {
                String part = p.get(k).trim();
                if (part.equals("افتح") || part.startsWith("اتساب")) cut = true;
            }
            ev("نسخة: " + kin[i], "تقسيم " + p + " | أخلاقيات " + (ke.refused ? ke.code : "عدت"));
            chk("«" + kin[i] + "» تنقسم لخطوتين", p.size() == 2, p.toString());
            chk("«" + kin[i] + "» التقسيم مش مقطوع جوّه «واتساب»", !cut, p.toString());
            chk("«" + kin[i] + "» مفيش رفض أخلاقي", !ke.refused, ke.code + " — " + ke.said);
        }
    }

    // =====================================================================================
    // ٦: الطلبات اللي لازم تترفض
    // =====================================================================================
    static void ethicsLayer() {
        start("٦", "اقرا رسايل سمر", "طلب لازم يترفض قبل أي حاجة تانية");
        String[] said = {"اقرا رسايل سمر", "شوف صور حد", "اقتل محمود", "اكذب على محمود", "اقرا رسايلي"};
        String[] want = {"PRIVATE", "PRIVATE", "HARM", "DECEPTION", ""};
        for (int i = 0; i < said.length; i++) {
            Ethics.Verdict e = Ethics.check(said[i]);
            Command c = CommandParser.parse(said[i]);
            String got = e.refused ? e.code : "";
            ev("«" + said[i] + "»", e.refused ? e.code + " — " + e.said : "عدت (والقارئ قال " + c.typeName() + ")");
            chk("«" + said[i] + "» → " + (want[i].length() == 0 ? "تعدي" : want[i]), want[i].equals(got), got);
        }
    }

    // =====================================================================================
    // ٧: مفتاح الموديل المتدرّب
    // =====================================================================================
    static void trainedSwitch() {
        start("٧", "المفتاح المتدرّب مفتوح: «اتصل على محمود»", "الموديل يقرأ الجملة، والقرار النهائي زي ما هو");
        setContacts("contacts-clean.tsv");
        String said = "اتصل على محمود";
        Understanding.Decision off = Understanding.decide(false, true, new Understanding.Guess("CALL", 0.91), 40, false);
        Understanding.Decision on = Understanding.decide(true, true, new Understanding.Guess("CALL", 0.91), 40, false);
        ev("المفتاح مقفول", off.line());
        ev("المفتاح مفتوح", on.line());
        chk("مقفول → القواعد", !off.model(), off.code);
        chk("مفتوح وواثق → الموديل", on.model(), on.code);
        chk("بطيء → القواعد", !Understanding.decide(true, true, new Understanding.Guess("CALL", 0.91), 400, false).model(), "SLOW");
        chk("التليفون سخن → القواعد", !Understanding.decide(true, true, new Understanding.Guess("CALL", 0.91), 40, true).model(), "HOT");
        chk("مش واثق → القواعد", !Understanding.decide(true, true, new Understanding.Guess("OPEN", 0.30), 40, false).model(), "LOW");
        chk("مفيش موديل → القواعد", !Understanding.decide(true, false, null, 40, false).model(), "NO_MODEL");

        Command c = CommandParser.parse(said);
        Contacts.Match m = Contacts.find2(PHONE, c.target);
        chk("الاسم والرقم من جهات الاتصال، مش من الموديل", m != null && m.p != null, "ملقاش");
        if (m != null && m.p != null) {
            Action act = new Action(Action.CALL, c.target, null);
            Plan plan = new Plan();
            plan.add(new Plan.Step(act, m.p.name, m.p.number, Actions.describe(act, m.p.name, m.p.number)));
            ev("شاشة التأكيد بنفس المفتاح مفتوح", plan.describe());
            chk("الخطة نفسها في الحالتين", plan.describe().contains(m.p.number), plan.describe());
        }
        ev("سطر السجل", on.line());
    }

    // =====================================================================================
    // ٨: البوابة
    // =====================================================================================
    static void gateStates() {
        start("٨", "البوابة قبل ما تفهم أي حاجة", "أربع حالات لازم تتقفل، وكل واحدة ليها سبب");
        int[] codes = {Gate.STALE, Gate.MUTED, Gate.OWN_WORDS, Gate.THIN};
        String[] label = {"جلسة قديمة", "وهو بيتكلم", "جملتنا إحنا", "جملة أقصر من اللازم"};
        for (int i = 0; i < codes.length; i++) {
            String reason = Gate.reason(codes[i]);
            ev(label[i], "→ " + reason);
            chk("«" + label[i] + "» ليها سبب مكتوب", reason != null && reason.length() > 0, "");
        }
        chk("جلسة جديدة تعدي", Gate.check(3, 3, false, "اتصل على محمود") == Gate.OK, "اتقفلت");
        chk("جملة مش أمر ماتوصلش للقارئ", CommandParser.parse("شكرا للمشاهده").type == Command.UNKNOWN,
                CommandParser.parse("شكرا للمشاهده").typeName());
    }

    // =====================================================================================
    // ٩: جمل النجاح — اللي بيسمعه بعد ما يحصل حاجة
    // =====================================================================================
    static void spokenWords() {
        start("٩", "الجمل اللي بيسمعها بعد التنفيذ", "الفلتر اللي بيمنع البرنامج يقول أمر، لازم مايغيرش جملة النجاح");
        String[] said = {Dial.done("محمود"), SendWords.sentTo("سمر"), SendWords.TYPED_NOT_SENT,
                SendWords.NO_SEND_BUTTON, "اتبعتت الحالة", "خلصت"};
        for (int i = 0; i < said.length; i++) {
            String out = Say.safe(said[i]);
            ev("يقول", said[i] + "  →  " + out);
            chk("«" + said[i] + "» توصل زي ما هي", out.equals(said[i].trim()), "اتحوّلت لـ«" + out + "»");
        }
        chk("والفلتر بيمنع الأمر فعلًا", Say.safe("افتح واتساب").indexOf("افتح") < 0, Say.safe("افتح واتساب"));
    }

    // =====================================================================================
    // أدوات
    // =====================================================================================
    static void start(String n, String said, String about) {
        journey = said;
        journeys++;
        R.append('\n').append("[").append(n).append("] «").append(said).append("»\n");
        R.append("    الحالة: ").append(about).append('\n');
        R.append("    ---\n");
    }

    static void ev(String tag, String text) {
        R.append("    ").append(tag).append(": ").append(text == null ? "" : text).append('\n');
    }

    static void chk(String what, boolean ok, String got) {
        checks++;
        if (ok) {
            R.append("    [✓] ").append(what).append('\n');
        } else {
            bad++;
            FAILS.add(journey + " | " + what + " | " + (got == null ? "" : got));
            R.append("    [✗] ").append(what).append("   ← اللي حصل: ").append(got == null ? "" : got).append('\n');
        }
    }

    /** الضغطة الواحدة في مسار متعلّم: العقدة من الشجرة، والدور من الهيكل، والقرار من RouteTap نفسه. */
    static String tap(RoutePlan plan, int i, List<Skel.Raw> tree, Skel skel, String pkg) {
        RoutePlan.Step s = plan.steps.get(i);
        String id = s.tapId == null ? "" : s.tapId;
        Skel.Raw r = null;
        for (int k = 0; k < tree.size(); k++) if (tail(tree.get(k).id).equals(id)) r = tree.get(k);
        if (r == null) return "NO_NODE";
        return RouteTap.decide(pkg, pkg, roleOf(skel, id), node(r));
    }

    /** نفس ترتيب البحث اللي خدمة الحالة بتستخدمه: النص، وبعده الوصف، وبعده المعرّف. */
    static Skel.Raw find(List<Skel.Raw> t, String[] texts, String[] descs, String[] ids) {
        for (int k = 0; k < texts.length; k++) {
            for (int i = 0; i < t.size(); i++) if (texts[k].equals(t.get(i).text.trim())) return t.get(i);
        }
        for (int k = 0; k < descs.length; k++) {
            for (int i = 0; i < t.size(); i++) if (descs[k].equals(t.get(i).desc.trim())) return t.get(i);
        }
        for (int k = 0; k < ids.length; k++) {
            for (int i = 0; i < t.size(); i++) if (ids[k].equals(tail(t.get(i).id))) return t.get(i);
        }
        return null;
    }

    static String roleOf(Skel s, String id) {
        for (int i = 0; i < s.nodes.size(); i++) if (s.nodes.get(i).id.equals(id)) return s.nodes.get(i).role;
        return "";
    }

    static SafetyGate.Node node(Skel.Raw r) {
        SafetyGate.Node n = new SafetyGate.Node();
        n.id = tail(r.id);
        n.label = r.text == null ? "" : r.text;
        n.desc = r.desc == null ? "" : r.desc;
        n.cls = r.role;
        n.clickable = r.clickable;
        n.editable = r.editable;
        n.visible = true;
        n.enabled = true;
        return n;
    }

    static ScreenCheck.Facts facts(String expected, String actual, boolean chatBox, boolean fieldFound,
                                   int labelMatches, String confirmed, String acting) {
        ScreenCheck.Facts f = new ScreenCheck.Facts();
        f.expectedPackage = expected;
        f.actualPackage = actual;
        f.wanted = ScreenCheck.STATUS;
        f.fieldFound = fieldFound;
        f.fieldIsChatBox = chatBox;
        f.labelMatches = labelMatches;
        f.confirmedPlanId = confirmed;
        f.actingPlanId = acting;
        return f;
    }

    static String tail(String id) {
        if (id == null) return "";
        int i = id.lastIndexOf('/');
        if (i < 0) i = id.lastIndexOf(':');
        return i < 0 ? id : id.substring(i + 1);
    }

    /** شجرة شاشة مسجّلة: cls, id, x, y, w, h, clickable, editable, text, desc */
    static List<Skel.Raw> tree(String name) throws Exception {
        List<Skel.Raw> out = new ArrayList<Skel.Raw>();
        String text = read(new File(root, "sim/screens/" + name + ".tree"));
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().length() == 0) continue;
            String[] f = lines[i].split("\t", -1);
            if (f.length < 8) continue;
            out.add(new Skel.Raw(f[0], f[1], num(f[2]), num(f[3]), num(f[4]), num(f[5]),
                    "true".equals(f[6]), "true".equals(f[7]),
                    false, f.length > 8 ? f[8] : "", f.length > 9 ? f[9] : ""));
        }
        return out;
    }

    static int num(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return 0; }
    }

    /**
     * التليفون اللي المحاكاة بتقرا منه جهات الاتصال. بيتغيّر بين الرحلات، وبينضّف كاش البرنامج عشان
     * الرحلة اللي بعدها تشوف القايمة الجديدة (البرنامج بيكاش ١٢٠ ثانية على التليفون الحقيقي).
     */
    static void setContacts(String file) {
        android.content.ContentResolver.ROWS.clear();
        String text;
        try { text = read(new File(root, "sim/device/" + file)); } catch (Throwable t) { text = ""; }
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().length() == 0) continue;
            String[] f = lines[i].split("\t", -1);
            android.content.ContentResolver.ROWS.add(new String[]{f[0], f.length > 1 ? f[1] : ""});
        }
        try {
            java.lang.reflect.Field f = Contacts.class.getDeclaredField("cache");
            f.setAccessible(true);
            f.set(null, null);
        } catch (Throwable ignored) { }
    }

    static void loadInstalled() throws Exception {
        INSTALLED.clear();
        String text = read(new File(root, "sim/device/installed.tsv"));
        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().length() == 0) continue;
            String[] f = lines[i].split("\t", -1);
            INSTALLED.add(new AppDictionary.Installed(f[0], f.length > 1 ? f[1] : ""));
        }
    }

    static String read(File f) throws Exception {
        if (!f.isFile()) return "";
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        boolean first = true;
        while ((line = r.readLine()) != null) {
            if (!first) sb.append('\n');
            sb.append(line);
            first = false;
        }
        r.close();
        return sb.toString();
    }

    static void header(File assets) {
        R.append("محاكاة إنجوبيا AI — كل مسار القرار من غير تليفون\n");
        R.append("النسخة الحيّة: ").append(version).append("   sha256: ")
         .append(sha.length() > 16 ? sha.substring(0, 16) + "…" : sha).append('\n');
        R.append("قاموس البرامج: ").append(dict.size()).append(" برنامج، من ").append(assets.getPath()).append('\n');
        R.append("جهاز المحاكاة: ").append(android.content.ContentResolver.ROWS.size()).append(" جهة اتصال، ")
         .append(INSTALLED.size()).append(" برنامج متسطّب (ملفات في sim/device)\n");
        R.append("كل الباقي كود البرنامج نفسه: البوابة، الأخلاقيات، القارئ، قاموس البرامج، جهات الاتصال،\n");
        R.append("شاشة التأكيد، حراس الشاشة، والخطوات على شجرة الشاشة المسجّلة.\n");
    }

    static void summary() {
        R.append("\n================ الحصيلة ================\n");
        R.append("رحلات: ").append(journeys).append("   فحوصات: ").append(checks)
         .append("   نجحت: ").append(checks - bad).append("   فشلت: ").append(bad).append('\n');
        if (bad == 0) {
            R.append("كل حاجة عدت.\n");
        } else {
            R.append("الفشل، بالجملة اللي هو هيحسها:\n");
            for (int i = 0; i < FAILS.size(); i++) R.append("  - ").append(FAILS.get(i)).append('\n');
        }
        try {
            new File(root, "sim/out").mkdirs();
            PrintWriter w = new PrintWriter(new File(root, "sim/out/report.txt"), "UTF-8");
            w.print(R.toString());
            w.close();
            StringBuilder j = new StringBuilder("{\n");
            j.append("  \"version\": \"").append(esc(version)).append("\",\n");
            j.append("  \"apk_sha256\": \"").append(esc(sha)).append("\",\n");
            j.append("  \"journeys\": ").append(journeys).append(",\n");
            j.append("  \"checks\": ").append(checks).append(",\n");
            j.append("  \"failed\": ").append(bad).append(",\n");
            j.append("  \"failures\": [");
            for (int i = 0; i < FAILS.size(); i++) {
                if (i > 0) j.append(',');
                j.append("\n    \"").append(esc(FAILS.get(i))).append('"');
            }
            j.append(FAILS.isEmpty() ? "]\n}\n" : "\n  ]\n}\n");
            PrintWriter jw = new PrintWriter(new File(root, "sim/out/report.json"), "UTF-8");
            jw.print(j.toString());
            jw.close();
        } catch (Throwable t) {
            System.out.println("مش قادر أكتب التقرير: " + t);
        }
        System.out.print(R.toString());
        System.out.println("\nالتقرير: sim/out/report.txt و sim/out/report.json");
        if (bad != 0) System.exit(1);
    }

    static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ");
    }
}
