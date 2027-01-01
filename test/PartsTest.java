import ai.ingobia.voice.Action;
import ai.ingobia.voice.Brain;
import ai.ingobia.voice.LogMask;
import ai.ingobia.voice.Split;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.NameSlot;
import ai.ingobia.voice.AppMap;
import ai.ingobia.voice.Calc;
import ai.ingobia.voice.Clock;
import ai.ingobia.voice.TaskState;
import ai.ingobia.voice.Habits;
import ai.ingobia.voice.IntentModel;
import ai.ingobia.voice.MapBuild;
import ai.ingobia.voice.Navigate;
import ai.ingobia.voice.Paths;
import ai.ingobia.voice.Walk;
import ai.ingobia.voice.Registry;
import ai.ingobia.voice.Signature;
import ai.ingobia.voice.Notes;
import ai.ingobia.voice.When;
import ai.ingobia.voice.Launcher;
import ai.ingobia.voice.Lexicon;
import ai.ingobia.voice.Utilities;
import ai.ingobia.voice.ScreenCheck;
import ai.ingobia.voice.SendWords;
import ai.ingobia.voice.SplitPlan;

import java.util.ArrayList;
import java.util.List;

/** A compound sentence becomes one plan with one confirmation, and the copied log loses the body. */
public class PartsTest {
    static int bad = 0;
    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }
    static ScreenCheck.Facts facts(String expected, String actual, String wanted, boolean field, boolean chatBox) {
        ScreenCheck.Facts f = new ScreenCheck.Facts();
        f.expectedPackage = expected;
        f.actualPackage = actual;
        f.wanted = wanted;
        f.fieldFound = field;
        f.fieldIsChatBox = chatBox;
        f.labelMatches = 1;
        f.confirmedPlanId = "plan-1";
        f.actingPlanId = "plan-1";
        return f;
    }

    public static void main(String[] a) {
        String two = "اتصل على محمود وانشر حالة صلي على النبي";
        List<String> parts = Split.parts(two);
        t(parts.size() == 2, "plan: two commands in one sentence -> " + parts);
        Brain.Proposal p = SplitPlan.proposal(parts);
        t(p != null, "plan: a proposal exists for two known commands");
        t(p != null && p.steps.size() == 2, "plan: one step per command, not two screens");
        t(p != null && Action.CALL.equals(p.steps.get(0).verb), "plan: the first step is the call, in order");
        t(p != null && Action.STATUS.equals(p.steps.get(1).verb), "plan: the second step is the status, after it");

        List<String> one = new ArrayList<String>();
        one.add("اتصل على محمود");
        t(SplitPlan.proposal(one) == null, "plan: one part is not a plan, it stays one command");

        List<String> junk = new ArrayList<String>();
        junk.add("اتصل على محمود");
        junk.add("ادخل على صفحتي الشخصية");
        t(SplitPlan.proposal(junk) == null, "plan: a part the app cannot do never becomes a step");

        // the copied log shows the shape of the command, never the words he dictated
        String heard = "الصوت سمع: افتح واتساب وابعت رسالة لمحمود بتقول فيها صلي على النبي · WA_MESSAGE";
        String masked = LogMask.mask(heard);
        t(!masked.contains("صلي على النبي"), "log: the dictated body is not in the copied log -> " + masked);
        t(!masked.contains("محمود"), "log: the person he messages is not named in it either -> " + masked);
        t(masked.contains("WA_MESSAGE"), "log: the command it produced survives -> " + masked);
        t(masked.contains("حرفًا"), "log: the length is kept so a report is still diagnosable -> " + masked);
        t(LogMask.mask("الصوت سمع: " + "صلي على النبي انشرها حالة" + " · WA_STATUS").indexOf("صلي") < 0,
                "log: a body placed before the verb does not slip past");
        t(LogMask.mask("الصوت سمع: ابعت لماما أنا في الطريق · WA_MESSAGE").indexOf("ماما") < 0,
                "log: a sentence with no marker word at all is still masked");
        t(LogMask.mask("النتيجة بعد 300 مللي").equals("النتيجة بعد 300 مللي"),
                "log: a result line is untouched");
        t(LogMask.maskAll("الصوت سمع: اتصل على محمود · CALL\nتم").indexOf("محمود") < 0,
                "log: maskAll covers a whole log, and the call name goes too");

        // the send outcomes: only one sentence may claim the message left
        String sent = SendWords.sentTo("محمود");
        t(SendWords.claimsSent(sent), "send: a sent message says so and names him -> " + sent);
        t(!SendWords.claimsSent(SendWords.TYPED_NOT_SENT), "send: typed but not sent never claims it left");
        t(!SendWords.claimsSent(SendWords.NO_SEND_BUTTON), "send: no send button never claims it left");
        t(!SendWords.TYPED_NOT_SENT.equals(SendWords.NO_SEND_BUTTON),
                "send: the two failures are different sentences, not one");
        t(SendWords.TYPED_NOT_SENT.contains("ابعت من هناك") && SendWords.NO_SEND_BUTTON.contains("زرار الإرسال"),
                "send: each failure says what to do next");

        // his exact failure: a muddy transcript must never become a call or a message to anyone
        Command his = CommandParser.parse("شغلي الفيسبوك وفتحيصة فهد الشخصي");
        t(his.type != Command.CALL && his.type != Command.WA_MESSAGE,
                "names: his Facebook sentence makes no call and no message -> " + his.typeName());
        t(NameSlot.clean("صفحتي").length() == 0, "names: «صفحتي» is never a person");
        t(NameSlot.clean("الحالة").length() == 0, "names: «الحالة» is never a person");
        t(NameSlot.clean("الرسالة").length() == 0, "names: «الرسالة» is never a person");
        t(NameSlot.clean("الواتساب").length() == 0, "names: «الواتساب» is never a person");
        t("محمود".equals(NameSlot.clean("محمود")), "names: a real name survives untouched");
        Command call = CommandParser.parse("اتصل على صفحتي");
        t(call.target.length() == 0, "names: «اتصل على صفحتي» asks instead of calling someone -> «" + call.target + "»");

        // the screen decision: exact package, matching screen, one label, and proof of confirmation
        t(ScreenCheck.check(facts("com.whatsapp", "com.whatsapp", ScreenCheck.CHAT, true, true)).allow(),
                "screen: the right package and a chat box is allowed");
        t(ScreenCheck.check(facts("com.whatsapp", "com.whatsapp.w4b", ScreenCheck.CHAT, true, true)).refuse(),
                "screen: WhatsApp Business is refused when the step expected WhatsApp");
        t(ScreenCheck.check(facts("com.whatsapp", "com.whatsapp", ScreenCheck.CHAT, true, false)).refuse(),
                "screen: a non-chat field is refused for a message");
        t(ScreenCheck.check(facts("com.whatsapp", "com.whatsapp", ScreenCheck.STATUS, true, true)).refuse(),
                "screen: a chat box is refused for a status");
        t(ScreenCheck.check(facts("com.whatsapp", "com.whatsapp", ScreenCheck.STATUS, true, false)).allow(),
                "screen: a status composer is allowed for a status");
        ScreenCheck.Facts other = facts("com.whatsapp", "com.android.chrome", ScreenCheck.CHAT, true, true);
        t(ScreenCheck.check(other).code == ScreenCheck.WAIT, "screen: another app in front is a wait, never a type");
        ScreenCheck.Facts wrongScreen = facts("com.whatsapp", "com.whatsapp", ScreenCheck.CHAT, true, true);
        wrongScreen.expectedSignature = "wa:chat";
        wrongScreen.actualSignature = "wa:status";
        t(ScreenCheck.check(wrongScreen).refuse(), "screen: a screen that is not the planned one is refused");
        ScreenCheck.Facts dup = facts("com.whatsapp", "com.whatsapp", ScreenCheck.CHAT, true, true);
        dup.labelMatches = 2;
        t(ScreenCheck.check(dup).refuse(), "screen: two nodes with the same label are refused, not the first one");
        ScreenCheck.Facts noProof = facts("com.whatsapp", "com.whatsapp", ScreenCheck.CHAT, true, true);
        noProof.confirmedPlanId = "";
        t(ScreenCheck.check(noProof).refuse(), "screen: no confirmation means nothing runs");
        ScreenCheck.Facts staleProof = facts("com.whatsapp", "com.whatsapp", ScreenCheck.CHAT, true, true);
        staleProof.confirmedPlanId = "plan-1";
        staleProof.actingPlanId = "plan-2";
        t(ScreenCheck.check(staleProof).refuse(), "screen: a confirmation for another plan never authorises this one");
        t("AMBIGUOUS_LABEL".equals(ScreenCheck.check(dup).code_en), "screen: a refusal carries a stable English code for the log");

        // the lexicon: his words to an app, and an app's word back to a label
        Lexicon lex = null;
        try {
            lex = Lexicon.parse(new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("assets/lexicon.tsv")), "UTF-8"));
        } catch (Exception e) {
            t(false, "lexicon: could not read assets/lexicon.tsv — " + e);
        }
        if (lex != null) {
            t(lex.appCount() >= 18, "lexicon: apps loaded -> " + lex.appCount());
            t(lex.termCount() >= 25, "lexicon: terms loaded -> " + lex.termCount());
            t(lex.packagesFor("فيس").contains("com.facebook.katana"), "lexicon: «فيس» finds Facebook");
            t(lex.packagesFor("فيس لايت").contains("com.facebook.lite"), "lexicon: «فيس لايت» finds Lite");
            t(lex.packagesFor("الواتساب").contains("com.whatsapp"), "lexicon: «الواتساب» finds WhatsApp");
            t("profile".equals(lex.action("بروفايلي")), "lexicon: «بروفايلي» means profile");
            t("status".equals(lex.action("ستوري")), "lexicon: «ستوري» means status");
            t("قصتك".equals(lex.label("com.instagram.android", "status", true)),
                    "lexicon: Instagram calls it «قصتك»");
            t("الحالة".equals(lex.label("com.whatsapp", "status", true)),
                    "lexicon: WhatsApp calls it «الحالة»");
            t("Status".equals(lex.label("com.whatsapp", "status", false)),
                    "lexicon: an English phone gets the English label");
            t(lex.action("كلام مش موجود خالص").length() == 0, "lexicon: an unknown phrase is unknown, not nearest");
            t(lex.packagesFor("برنامج مش موجود").isEmpty(), "lexicon: an unknown app name matches nothing");
        }

        // the habit store: repeated use skips the model, a correction never wins, and nothing is authorised
        Habits hb = new Habits();
        hb.learn("اتصل على محمود", "CALL", "محمود", 1000);
        t(hb.lookup("اتصل على محمود") == null, "habits: one use is not enough to skip the model");
        hb.learn("اتصل على محمود", "CALL", "محمود", 2000);
        t(hb.lookup("اتصل على محمود") != null, "habits: a repeated pattern is reused -> من الذاكرة");
        t("محمود".equals(hb.lookup("اتصل على محمود").target), "habits: it keeps the resolved target");
        hb.correct("اتصل على محمود");
        t(hb.lookup("اتصل على محمود") == null, "habits: a corrected pattern never wins again");
        Habits back = Habits.decode(hb.encode());
        t(back.find("اتصل على محمود") != null, "habits: the store survives an app restart");
        t(back.lookup("اتصل على محمود") == null, "habits: the correction survives the restart too");
        Habits cap = new Habits();
        for (int i = 0; i < Habits.CAP + 20; i++) cap.learn("أمر رقم " + i, "OPEN", "app" + i, 1000 + i);
        t(cap.entries.size() == Habits.CAP, "habits: the store respects its cap -> " + cap.entries.size());
        t(cap.find("أمر رقم 0") == null, "habits: the least used is evicted first");

        // the phone itself: a capability first, an app second, unknown last, and never a guess
        t(Utilities.TORCH_ON.equals(Utilities.capability("شغل الكشاف")), "utility: «شغل الكشاف» is the torch, not an app");
        t(Utilities.TORCH_OFF.equals(Utilities.capability("طفي النور")), "utility: «طفي النور» turns it off");
        t(Utilities.CAMERA.equals(Utilities.capability("افتح الكاميرا")), "utility: the camera is the camera");
        t(Utilities.capability("شغل الكشاف").length() > 0 && !Utilities.CAMERA.equals(Utilities.capability("شغل الكشاف")),
                "utility: a torch command never resolves to the camera app");
        t(Utilities.WIFI_ON.equals(Utilities.capability("شغل الواي فاي")), "utility: the wifi is a radio, not an app");
        t(Utilities.capability("برنامج مش موجود خالص").length() == 0, "utility: an unknown utility is unknown");
        Utilities.Resolved torch = Utilities.resolve("شغل الكشاف", "com.example.app");
        t(torch.capability.length() > 0 && torch.app.length() == 0, "utility: a capability wins over an app and carries no app");
        Utilities.Resolved app = Utilities.resolve("افتح فيسبوك", "com.facebook.katana");
        t(app.capability.length() == 0 && "com.facebook.katana".equals(app.app), "utility: a real app still resolves as an app");
        t(Utilities.resolve("حاجة مش معروفة", "").unknown, "utility: nothing at all is unknown, not a guess");
        t(Utilities.panelInstead(Utilities.WIFI_ON).contains("اللوحة"), "utility: the wifi limit is said plainly, not pretended");

        // the calculator: a safe parser, never eval, and a refusal instead of a guess
        t(Calc.value("احسب ٢٥ في ٤") != null && Math.abs(Calc.value("احسب ٢٥ في ٤").doubleValue() - 100) < 1e-9,
                "calc: «احسب ٢٥ في ٤» = ١٠٠");
        t(Math.abs(Calc.value("١٥٠ ناقص ٣٠").doubleValue() - 120) < 1e-9, "calc: «١٥٠ ناقص ٣٠» = ١٢٠");
        t(Math.abs(Calc.value("(2 زائد 3) في 4").doubleValue() - 20) < 1e-9, "calc: parentheses are respected");
        t(Math.abs(Calc.value("جذر ٨١").doubleValue() - 9) < 1e-9, "calc: the square root works");
        t(Math.abs(Calc.value("٧ تربيع").doubleValue() - 49) < 1e-9, "calc: «٧ تربيع» = ٤٩");
        t(Calc.value("اتصل على محمود") == null, "calc: a sentence that is not arithmetic is refused");
        t(Calc.UNSURE.equals(Calc.answer("كام الساعة")), "calc: it says it does not understand, it does not guess");
        t(Calc.answer("احسب ٢٥ في ٤").indexOf("١٠٠") >= 0, "calc: the answer comes back in Arabic digits");

        // the Arabic time resolver: relative phrases, and a refusal when the hour was never said
        long now = 1765480000000L; // a fixed moment, so the test is deterministic
        t(When.resolve("ضيف موعد بكرة ٥ العصر", now).ok(), "when: «بكرة ٥ العصر» resolves");
        t(When.resolve("ضيف موعد بكرة ٥ العصر", now).at > now, "when: it lands in the future");
        t(!When.resolve("ضيف موعد بكرة", now).ok(), "when: a day with no hour refuses instead of guessing");
        t(!When.resolve("ضيف موعد", now).ok(), "when: nothing at all refuses");
        t(When.resolve("فكرني الساعة ٧ الصبح", now).ok(), "when: an hour with a part of day resolves");
        t(When.resolve("موعد الخميس الجاي ٣ العصر", now).ok(), "when: «الخميس الجاي» resolves");
        t(When.resolve("موعد الخميس الجاي ٣ العصر", now).at > When.resolve("موعد بكرة ٣ العصر", now).at,
                "when: next Thursday is after tomorrow");
        t(When.readBack(now, "").length() > 0, "when: the read-back sentence exists");

        // notes: local, bounded, survives a restart
        Notes nt = new Notes();
        nt.add("اشتري فاكهة", 1000);
        nt.add("كلم الدكتور", 2000);
        t(nt.readBack(2).contains("كلم الدكتور") && nt.readBack(2).contains("اشتري فاكهة"),
                "notes: reading back gives the last notes");
        t(Notes.decode(nt.encode()).notes.size() == 2, "notes: the store survives a restart");
        t(new Notes().readBack(3).contains("مفيش"), "notes: an empty store says so");
        Notes full = new Notes();
        for (int i = 0; i < Notes.CAP + 5; i++) full.add("ملاحظة " + i, 1000 + i);
        t(full.notes.size() == Notes.CAP, "notes: the store is bounded -> " + full.notes.size());

        // alarm, timer and reminder: what to set, and the sentence that reads the concrete time back
        t(Clock.alarm("نبهني ٧ الصبح", now).at > now, "clock: «نبهني ٧ الصبح» sets a future alarm");
        t(Clock.alarm("نبهني ٧ الصبح", now).say.contains("المنبه اتظبط"), "clock: the alarm reads itself back");
        t(Clock.alarm("نبهني", now).at == 0, "clock: an alarm with no time is refused");
        t(Clock.timer("مؤقت ١٠ دقايق", now).ms == 600000L, "clock: «مؤقت ١٠ دقايق» is ten minutes");
        t(Clock.timer("مؤقت نص ساعة", now).ms == 1800000L, "clock: «نص ساعة» is thirty minutes");
        t(Clock.timer("مؤقت ١٠ دقايق", now).say.contains("هيرن"), "clock: the timer says when it will ring");
        // UNDER A MINUTE THE TIMER SAYS SECONDS (1 January): «مؤقت ١٠ ثواني» was announced «المؤقت على ٠ دقايق» - a
        // timer that tells him it is zero minutes long. The one thing a timer has to say is how long it is, and it
        // said the wrong one for every length under half a minute. The minutes are untouched: «مؤقت ١٠ دقايق» still
        // says ten minutes.
        String[][] shortTimers = {{"مؤقت ١٠ ثواني", "١٠ ثانية"}, {"مؤقت ثانية", "١ ثانية"},
                {"مؤقت ٤٥ ثانية", "٤٥ ثانية"}, {"مؤقت ٣٠ ثانية", "٣٠ ثانية"}};
        for (int i = 0; i < shortTimers.length; i++) {
            String say = Clock.timer(shortTimers[i][0], now).say;
            t(say.contains(shortTimers[i][1]) && !say.contains("٠ دقايق"),
                    "clock: «" + shortTimers[i][0] + "» says " + shortTimers[i][1] + ": " + say);
        }
        t(Clock.timer("مؤقت ١٠ دقايق", now).say.contains("١٠ دقايق"),
                "clock: and a long timer still says minutes: " + Clock.timer("مؤقت ١٠ دقايق", now).say);
        // A ZERO IS A NUMBER (1 January): «مؤقت صفر ثانية» and «مؤقت ٠ ثانية» are one sentence and they answered
        // differently - the word fell through to the bare-unit rule and became one second, while the digit gave no
        // length at all and the timer asked. A length of zero is not a length, so all three writings ask.
        String[] zeroLength = {"مؤقت صفر ثانية", "مؤقت ٠ ثانية", "مؤقت 0 ثانية", "مؤقت صفر دقيقة"};
        for (int i = 0; i < zeroLength.length; i++) {
            Clock.Timer zt = Clock.timer(zeroLength[i], now);
            t(zt.ms == 0 && zt.firesAt == 0 && zt.say.contains("المدة"),
                    "clock: «" + zeroLength[i] + "» is not a length: ms=" + zt.ms + " say=" + zt.say);
        }
        t(Clock.timer("مؤقت", now).ms == 0, "clock: a timer with no duration is refused");
        // A TIMER WITH NOTHING TO COUNT IS NOT A TIMER (1 January, mutation M04): the guard reads `ms <= 0`, and the
        // catalogue tested it by turning it into `ms < 0` - a change nothing can see, because duration() answers -1 for
        // "no duration" and never 0. So the entry measured nothing and scored SURVIVED. The rule the guard actually
        // holds is the one written here: a sentence with no length in it asks for the length and sets nothing, instead
        // of arming a timer at the moment he is standing in.
        // «مؤقت صفر ثانية» is left out on purpose: it is not "no length", it is a number that came out as one second
        // and a read-back that says «٠ دقايق» - a defect of its own, found while writing this and reported separately.
        String[] noLength = {"مؤقت", "مؤقت ٠ دقايق", "مؤقت ٠", "حط مؤقت ٠ ثانية"};
        for (int i = 0; i < noLength.length; i++) {
            Clock.Timer tm = Clock.timer(noLength[i], now);
            t(tm.ms == 0 && tm.firesAt == 0, "clock: «" + noLength[i] + "» sets no timer: ms=" + tm.ms + " at=" + tm.firesAt);
            t(tm.say.contains("المدة"), "clock: and it asks for the length: " + tm.say);
        }
        t(Clock.reminder("فكرني بعد ساعة بـ«كلم الدكتور»", now).what.contains("كلم الدكتور"),
                "clock: the reminder keeps what he wants reminding of");
        // A TIME WORD IS NEVER THE THING TO REMEMBER, AND THE «بـ» IS NOT PART OF IT (1 January): «نبهني ٧ بالليل» was
        // set for seven in the evening and the app said it would remind him of «بالليل» - the part of the day said
        // with the «ب» people put in front of it, which the time-word list did not carry. And the app's own way of
        // writing a subject, «بـ«الدوا»», kept the tatweel, so the line said «بـ«ـ«الدوا»»: the «بـ» twice.
        String[][] subjects = {{"نبهني ٧ بالليل", ""}, {"فكرني ٩ بالليل", ""}, {"فكرني ٧ بالعصر", ""},
                {"فكرني بعد ساعة بـ«الدوا»", "الدوا"}, {"فكرني بكرة الصبح بـ«كلم الدكتور»", "كلم الدكتور"}};
        for (int i = 0; i < subjects.length; i++) {
            String what = Clock.reminder(subjects[i][0], now).what;
            t(subjects[i][1].equals(what), "clock: «" + subjects[i][0] + "» remembers «" + subjects[i][1]
                    + "»: «" + what + "»");
        }
        String subjSay = Clock.reminder("فكرني بعد ساعة بـ«الدوا»", now).say;
        int openings = 0;
        for (int i = 0; i + 2 < subjSay.length(); i++) if (subjSay.startsWith("بـ«", i)) openings++;
        t(openings == 1 && subjSay.indexOf("ـ«ـ") < 0,
                "clock: and the line carries the «بـ» once, not twice: " + subjSay);
        t(Clock.reminder("فكرني بعد ساعة بـ«كلم الدكتور»", now).say.contains("هفكرك"),
                "clock: the reminder says the exact time it will fire");

        // the task state: it proposes, it never authorises, and a person is forgotten
        TaskState st = new TaskState();
        t(st.recipientFor("ابعتله كمان", now).length() == 0, "task: nothing learned yet means ask, not guess");
        st.ran("SEND", "محمود", "محمود", "0100", "plan-1", now);
        t("محمود".equals(st.recipientFor("ابعتله كمان", now)), "task: «ابعتله كمان» resolves to the last recipient");
        t("محمود".equals(st.recipientFor("تاني", now)), "task: «تاني» resolves too");
        t(st.recipientFor("ابعتله كمان", now + TaskState.RECIPIENT_TTL_MS + 1).length() == 0,
                "task: a stale recipient binding expires instead of being reused");
        st.failed("مقدرتش أبعت", now);
        t(st.recipientFor("تاني", now).length() == 0, "task: a failure clears the recipient binding");
        TaskState old = new TaskState();
        old.ran("CALL", "سارة", "سارة", "0111", "plan-2", now);
        old.expire(now + TaskState.PERSON_TTL_MS + 1);
        t(old.lastRecipient.length() == 0, "task: anything naming a person is forgotten after the window");
        TaskState auth = new TaskState();
        auth.ran("SEND", "محمود", "محمود", "0100", "plan-3", now);
        t(auth.lastPlanId.equals("plan-3") && !auth.lastPlanId.equals("plan-4"),
                "task: the state carries the plan id, and a different plan is never the same authorisation");
        t(!auth.describe().contains("0100"), "task: the description he sees carries no number");

        // the local classifier v2: normalised by matched features, capped and decaying, with negative evidence
        java.util.List<String[]> heldOut = new java.util.ArrayList<String[]>();
        String[][] ho = {
                {"افتح التليفون", "OPEN"}, {"شغل الكاميرا", "OPEN"}, {"ابعت لسارة رسالة", "SEND"},
                {"انشر ستوري جديد", "STATUS"}, {"احسب ١٠ زايد ٥", "CALC"}, {"نبهني بكرة الصبح", "ALARM"},
                {"مؤقت ربع ساعة", "TIMER"}, {"فكرني بعد ساعتين", "REMIND"}, {"اكتب ملاحظة بكرة", "NOTE"},
                {"ضيف موعد الخميس", "CALENDAR"}, {"وطي الصوت", "VOLUME"}, {"كلم بابا", "CALL"}
        };
        for (int i = 0; i < ho.length; i++) heldOut.add(ho[i]);
        // the fit set chooses the threshold; the report set is the only one that is a number. They are
        // disjoint on purpose: a threshold fitted on the phrases it is then scored on is not a measurement.
        java.util.List<String[]> fit = new java.util.ArrayList<String[]>(heldOut.subList(0, 6));
        java.util.List<String[]> report = new java.util.ArrayList<String[]>(heldOut.subList(6, heldOut.size()));
        IntentModel model = new IntentModel().seed(1000L);
        double t = model.calibrateOn(fit, 1000L);
        int[] acc = model.accuracy(report, 1000L);
        System.out.println("     model: " + model.measure(fit, report, 1000L));
        t(acc[0] >= 4, "model: reported accuracy on the untouched half " + acc[0] + "/" + acc[1] + " at fitted threshold " + t);
        // the fitted threshold must survive a save and a reload, or calibration is silently undone
        IntentModel kept = IntentModel.decode(model.encode());
        t(Math.abs(kept.threshold() - t) < 1e-9,
                "model: the fitted threshold survives a reload -> " + kept.threshold());
        t(kept.classify("افتح واتساب", 1000L).intent.equals("OPEN"),
                "model: the reloaded model still answers");
        IntentModel.Guess g1 = model.classify("افتح واتساب", 1000L);
        IntentModel.Guess g2 = model.classify("افتح واتساب", 1000L);
        t(g1.intent.equals(g2.intent) && g1.score == g2.score, "model: the same sentence gives the same answer");
        t("OPEN".equals(g1.intent), "model: «افتح واتساب» is an open -> " + g1.intent);
        t(!model.classify("كلام ملوش معنى خالص", 1000L).sure(), "model: nonsense is unsure, not a guess");
        // defect 1: a long sentence that matches strong features is not punished for its length
        t(model.classify("يا انجوبيا افتح برنامج واتساب بتاع الشات دلوقتي", 1000L).intent.equals("OPEN"),
                "model: a long sentence is not scored as uncertain for being long");
        // defect 2: weights are capped, so confirming the same phrase many times cannot run away
        IntentModel capped = new IntentModel().seed(1000L);
        for (int i = 0; i < 50; i++) capped.learn("OPEN", "افتح واتساب", 1000L + i);
        t(capped.classify("افتح واتساب", 1000L).score <= 1.0, "model: a repeated confirmation cannot push the score past 1");
        // defect 2b: decay is lazy and halves over the half-life
        IntentModel ageing = new IntentModel().seed(1000L);
        double before = ageing.classify("افتح واتساب", 1000L).score;
        double after = ageing.classify("افتح واتساب", 1000L + IntentModel.HALF_LIFE_MS).score;
        t(after < before, "model: an untouched feature decays with time -> " + before + " → " + after);
        // defect 3: a correction gives negative evidence to the wrong intent
        IntentModel corr = new IntentModel().seed(1000L);
        double wrongBefore = corr.classify("شغل الكشاف", 1000L).score;
        corr.correct("TORCH", "OPEN", "شغل الكشاف");
        t(corr.classify("شغل الكشاف", 1000L).intent.equals("OPEN"), "model: a correction can move the answer");
        t(wrongBefore > 0, "model: the wrong intent had a score to lose");
        // defect 4: a reloaded model remembers its evidence
        IntentModel reloaded = IntentModel.decode(corr.encode());
        t(reloaded.examplesOf("OPEN") == corr.examplesOf("OPEN"), "model: the example count survives a reload");
        t(reloaded.classify("شغل الكشاف", 1000L).intent.equals(corr.classify("شغل الكشاف", 1000L).intent),
                "model: the reloaded model answers the same");
        // defect 5: seeding twice doubles nothing
        IntentModel twice = new IntentModel().seed(1000L).seed(1000L);
        t(twice.classify("افتح واتساب", 1000L).score == new IntentModel().seed(1000L).classify("افتح واتساب", 1000L).score,
                "model: seeding twice changes nothing");
        // the everyday phrasings, still a bug in the seed if any of them misses
        String[][] plain = {
                {"افتح واتساب", "OPEN"}, {"الرسايل", "OPEN"}, {"الكاميرا", "OPEN"},
                {"شغل النور", "TORCH"}, {"طفي النور", "TORCH"},
                {"اكتب ملاحظة", "NOTE"}, {"فكرني بكرة", "REMIND"}, {"نبهني ٧ الصبح", "ALARM"},
                {"احسب ٢٥ في ٤", "CALC"}, {"انشر حالة", "STATUS"}, {"اتصل على محمود", "CALL"},
                {"ابعت رسالة لمحمود", "SEND"}
        };
        int hit = 0;
        StringBuilder miss = new StringBuilder();
        for (int i = 0; i < plain.length; i++) {
            String got = model.classify(plain[i][0], 1000L).intent;
            if (plain[i][1].equals(got)) hit++;
            else miss.append(" [").append(plain[i][0]).append(" -> ").append(got).append("]");
        }
        t(hit == plain.length, "model: everyday phrasings " + hit + "/" + plain.length + miss);

        // the registry: names to packages, deep links, and the honest confidence split
        Registry reg = null;
        try {
            reg = Registry.parse(new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("assets/registry.tsv")), "UTF-8"));
        } catch (Exception e) {
            t(false, "registry: could not read assets/registry.tsv — " + e);
        }
        if (reg != null) {
            t(reg.entries.size() >= 15, "registry: apps loaded -> " + reg.entries.size());
            t(reg.find("واتس") != null && "com.whatsapp".equals(reg.find("واتس").pkg), "registry: «واتس» finds WhatsApp");
            t(reg.find("فيس") != null && "com.facebook.katana".equals(reg.find("فيس").pkg), "registry: «فيس» finds Facebook");
            t(reg.find("برنامج مش موجود") == null, "registry: an unknown app name is null, never nearest");
            t(reg.find("com.whatsapp") == null, "registry: a package is not a name he said");
            t(reg.find("فيسبوك").link("profile").length() > 0, "registry: Facebook has a profile link");
            t(reg.count("verified-doc") > 0 && reg.count("plausible") > 0,
                    "registry: confidence is split honestly -> verified " + reg.count("verified-doc")
                            + ", plausible " + reg.count("plausible"));
        }

        // the screen signature: ours, stable for the same screen, different when the screen changes
        java.util.List<AppMap.Node> anchorsA = new java.util.ArrayList<AppMap.Node>();
        anchorsA.add(new AppMap.Node("الملف الشخصي", "id1", "CLICK", ""));
        anchorsA.add(new AppMap.Node("بحث", "id2", "EDIT", ""));
        String sigA = Signature.of("com.facebook.katana", Signature.anchors(anchorsA));
        java.util.List<AppMap.Node> anchorsB = new java.util.ArrayList<AppMap.Node>(anchorsA);
        java.util.Collections.reverse(anchorsB);   // same screen, nodes in a different order
        t(sigA.equals(Signature.of("com.facebook.katana", Signature.anchors(anchorsB))),
                "signature: node order does not change the screen's identity");
        java.util.List<AppMap.Node> anchorsC = new java.util.ArrayList<AppMap.Node>(anchorsA);
        anchorsC.add(new AppMap.Node("إشعارات", "id3", "CLICK", ""));
        t(!sigA.equals(Signature.of("com.facebook.katana", Signature.anchors(anchorsC))),
                "signature: a different screen has a different signature");
        t(!sigA.equals(Signature.of("com.instagram.android", Signature.anchors(anchorsA))),
                "signature: the same nodes in another app are another screen");
        t(sigA.startsWith("s1-"), "signature: the hash format is ours and versioned -> " + sigA);

        // the recorder's builder: a capture becomes a map entry, capped, and an empty capture is refused
        java.util.List<MapBuild.Captured> capture = new java.util.ArrayList<MapBuild.Captured>();
        capture.add(new MapBuild.Captured("الملف الشخصي", "com.facebook.katana:id/profile", "CLICK"));
        capture.add(new MapBuild.Captured("بحث", "com.facebook.katana:id/search", "CLICK"));
        capture.add(new MapBuild.Captured("الرئيسية", "com.facebook.katana:id/home", "CLICK"));
        AppMap.Screen built = MapBuild.screen("com.facebook.katana", "الرئيسية", capture);
        t(built != null && built.nodes.size() == 3, "recorder: a capture becomes a screen with its nodes");
        // B3: a thin capture is nothing, never a weak map that later looks authoritative
        java.util.List<MapBuild.Captured> thin = new java.util.ArrayList<MapBuild.Captured>();
        thin.add(new MapBuild.Captured("زر", "a", "CLICK"));
        thin.add(new MapBuild.Captured("زر تاني", "b", "CLICK"));
        t(MapBuild.screen("com.facebook.katana", "", thin) == null,
                "recorder: fewer than " + MapBuild.MIN_NODES + " nodes is nothing to learn, not a weak map");
        // B1: a password field is dropped whole, and a field keeps its hint, never what he typed
        java.util.List<MapBuild.Captured> secret = new java.util.ArrayList<MapBuild.Captured>(capture);
        secret.add(new MapBuild.Captured("كلمة السر", "pass", "EDIT", true, ""));
        AppMap.Screen noSecret = MapBuild.screen("com.facebook.katana", "", secret);
        t(noSecret != null && noSecret.nodes.size() == 3, "recorder: a password field never reaches the map");
        java.util.List<MapBuild.Captured> typed = new java.util.ArrayList<MapBuild.Captured>(capture);
        typed.add(new MapBuild.Captured("هيا نروح بكرة", "input", "EDIT", false, "اكتب رسالة"));
        AppMap.Screen draft = MapBuild.screen("com.facebook.katana", "", typed);
        boolean keepsHint = false, keepsText = false;
        for (int i = 0; draft != null && i < draft.nodes.size(); i++) {
            if (draft.nodes.get(i).label.contains("اكتب رسالة")) keepsHint = true;
            if (draft.nodes.get(i).label.contains("هيا نروح بكرة")) keepsText = true;
        }
        t(keepsHint && !keepsText, "recorder: a field keeps the app's hint and never the text he typed");
        t(built != null && built.signature.equals(Signature.of("com.facebook.katana", Signature.anchors(built.nodes))),
                "recorder: the screen carries our signature, computed from the capture");
        java.util.List<MapBuild.Captured> many = new java.util.ArrayList<MapBuild.Captured>();
        for (int i = 0; i < MapBuild.MAX_LABELS_PER_SCREEN + 15; i++) many.add(new MapBuild.Captured("زر " + i, "id" + i, "CLICK"));
        t(MapBuild.screen("com.x", "كثيرة", many).nodes.size() == MapBuild.MAX_LABELS_PER_SCREEN,
                "recorder: learned labels are capped per screen");
        t(MapBuild.screen("com.x", "فاضية", new java.util.ArrayList<MapBuild.Captured>()) == null,
                "recorder: an empty capture is refused, not stored");
        t(!MapBuild.fresh(1000, 1000 + MapBuild.LABEL_TTL_MS + 1), "recorder: an old learned label is dropped");

        // the navigator: the next node toward a destination, or a refusal with the exact words
        AppMap nm = new AppMap();
        AppMap.Screen home = new AppMap.Screen("com.facebook.katana", "sig-home", "الرئيسية");
        home.add(new AppMap.Node("الملف الشخصي", "id1", "CLICK", "sig-profile"));
        home.add(new AppMap.Node("بحث", "id2", "EDIT", ""));
        nm.add(home);
        Navigate.Move go = Navigate.next(nm, "com.facebook.katana", "sig-home", "profile", "بروفايلي");
        t(go.go() && "الملف الشخصي".equals(go.press.label), "navigate: «بروفايلي» finds the profile button");
        t("UNKNOWN_SCREEN".equals(Navigate.next(nm, "com.facebook.katana", "sig-other", "profile", "بروفايلي").code),
                "navigate: an unknown screen stops the walk instead of guessing");
        t("NODE_NOT_FOUND".equals(Navigate.next(nm, "com.facebook.katana", "sig-home", "status", "ستوري").code),
                "navigate: a node that is not on the screen is refused, not invented");
        t("NOT_A_BUTTON".equals(Navigate.next(nm, "com.facebook.katana", "sig-home", "search", "بحث").code),
                "navigate: an edit field is not pressed as a button");

        // the three starting paths: a placeholder is never run as if it were learned
        Paths paths = null;
        try {
            paths = Paths.parse(new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("assets/paths.tsv")), "UTF-8"));
        } catch (Exception e) {
            t(false, "paths: could not read assets/paths.tsv — " + e);
        }
        if (paths != null) {
            Paths.Path fb = paths.find("com.facebook.katana", "profile");
            t(fb != null && fb.steps.size() == 2, "paths: the Facebook profile path has its steps");
            t(fb != null && !fb.ready(), "paths: a path with placeholders is not ready");
            t(fb != null && fb.firstUnlearned() != null && fb.firstUnlearned().index == 1,
                    "paths: the first unlearned step is named");
            t(Paths.whyNot(fb).contains("الخطوة"), "paths: the refusal says which step needs a capture -> " + Paths.whyNot(fb));
            t(paths.find("com.android.chrome", "search") != null, "paths: Chrome search exists as a placeholder");
            t(Paths.whyNot(null).length() > 0, "paths: an unknown path is refused, not attempted");
        }

        // walking a path: settle, press, retry on a timeout, and never a silent stop
        AppMap wm = new AppMap();
        AppMap.Screen wh = new AppMap.Screen("com.facebook.katana", "sig-home", "الرئيسية");
        wh.add(new AppMap.Node("الملف الشخصي", "id1", "CLICK", "sig-profile"));
        wm.add(wh);
        t(Walk.decide(wm, "profile", "بروفايلي", "com.facebook.katana", "sig-home", 200, 200, 0).code == Walk.WAIT,
                "walk: a slow transition is a wait, not a wrong screen");
        Walk.Decision press = Walk.decide(wm, "profile", "بروفايلي", "com.facebook.katana", "sig-home", 1000, 1000, 0);
        t(press.code == Walk.PRESS && "الملف الشخصي".equals(press.node.label), "walk: the right button is pressed");
        t(Walk.decide(wm, "profile", "بروفايلي", "com.facebook.katana", "sig-home", 1000, Walk.STEP_TIMEOUT_MS + 1, 0).code == Walk.RETRY,
                "walk: a stuck step is retried, not abandoned");
        Walk.Decision stuck = Walk.decide(wm, "profile", "بروفايلي", "com.facebook.katana", "sig-home",
                1000, Walk.STEP_TIMEOUT_MS + 1, Walk.MAX_RETRIES);
        t(stuck.code == Walk.ASK && stuck.say.contains(Walk.CHOICE_OPEN), "walk: after two retries he is offered the real choices");
        Walk.Decision unknown = Walk.decide(wm, "profile", "بروفايلي", "com.facebook.katana", "sig-other", 1000, 1000, 0);
        t(unknown.code == Walk.ASK && unknown.say.length() > 0, "walk: an unknown screen stops and speaks, never silently");

        // an EDIT node is never a navigation decision: the walker stops instead of pressing it
        AppMap editMap = new AppMap();
        AppMap.Screen editScreen = new AppMap.Screen("com.facebook.katana", "sig-edit", "الرئيسية");
        editScreen.add(new AppMap.Node("بحث", "search_field", "EDIT", ""));
        editMap.add(editScreen);
        Walk.Decision editDecision = Walk.decide(editMap, "بحث", "بحث", "com.facebook.katana", "sig-edit", 1000, 1000, 0);
        t(editDecision.code == Walk.ASK, "walk: an EDIT node stops the walk instead of pressing");
        t(editDecision.node == null, "walk: an EDIT node is never returned to the executor");
        t("EDIT_NODE_REFUSED".equals(editDecision.code_en), "walk: the EDIT refusal has a stable code");
        t(editDecision.say.contains("مش هلمسه"), "walk: the EDIT refusal says why it stopped");
        AppMap unknownMap = new AppMap();
        AppMap.Screen unknownScreen = new AppMap.Screen("com.facebook.katana", "sig-unknown", "الرئيسية");
        unknownScreen.add(new AppMap.Node("بحث", "search_unknown", "OTHER", ""));
        unknownMap.add(unknownScreen);
        Walk.Decision unknownKind = Walk.decide(unknownMap, "بحث", "بحث", "com.facebook.katana", "sig-unknown", 1000, 1000, 0);
        t(unknownKind.code == Walk.ASK && unknownKind.node == null, "walk: an unknown node kind fails closed too");
        t(Walk.arrived(wm, "com.facebook.katana", "sig-profile", "sig-profile") == false,
                "walk: arrival needs the destination screen to be a known one");
        t(Walk.decide(wm, "status", "ستوري", "com.facebook.katana", "sig-home", 1000, 1000, 0).code == Walk.ASK,
                "walk: a goal that is not on this screen asks instead of pressing something else");

        // the launcher dictionary, built from his own home screens
        Launcher lch = null;
        try {
            lch = Launcher.parse(new String(java.nio.file.Files.readAllBytes(
                    java.nio.file.Paths.get("assets/launcher.tsv")), "UTF-8"));
        } catch (Exception e) {
            t(false, "launcher: could not read assets/launcher.tsv — " + e);
        }
        if (lch != null) {
            t(lch.items.size() >= 80, "launcher: labels loaded -> " + lch.items.size());
            t(lch.count(true) + lch.count(false) == lch.items.size(), "launcher: every label carries a confidence");
            t(lch.count(false) > 0, "launcher: unresolved labels are marked, not guessed -> " + lch.count(false));
            t(lch.find("فيسبوك لايت") != null && "com.facebook.lite".equals(lch.find("فيسبوك لايت").pkg),
                    "launcher: «فيسبوك لايت» resolves to the lite package");
            t(lch.find("واتساب") != null && "com.whatsapp".equals(lch.find("واتساب").pkg),
                    "launcher: «واتساب» resolves");
            t(lch.find("واتساب بزنس") != null && "com.whatsapp.w4b".equals(lch.find("واتساب بزنس").pkg),
                    "launcher: WhatsApp Business is its own entry");
            t(lch.find("ترينديول") != null, "launcher: a shop app he actually has is known");
            t(lch.find("برنامج مش موجود خالص") == null, "launcher: an unknown label is null, never nearest");
            t("CAP:TORCH_ON".equals(Launcher.resolve("شغل الكشاف", "com.example")),
                    "launcher: a capability beats an app, in one place");
            t("APP:com.whatsapp".equals(Launcher.resolve("افتح واتساب", "com.whatsapp")),
                    "launcher: an app resolves when no capability matches");
            t(Launcher.resolve("حاجة مش معروفة", "").length() == 0, "launcher: nothing at all stays unknown");
        }

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
