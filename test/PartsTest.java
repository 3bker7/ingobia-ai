import ai.ingobia.voice.Action;
import ai.ingobia.voice.Brain;
import ai.ingobia.voice.LogMask;
import ai.ingobia.voice.Split;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.NameSlot;
import ai.ingobia.voice.AppMap;
import ai.ingobia.voice.Habits;
import ai.ingobia.voice.Lexicon;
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

        // the screen decision: right package, right screen, field belongs to that screen
        t(ScreenCheck.check("com.whatsapp", "com.whatsapp", ScreenCheck.CHAT, true, true).allow(),
                "screen: a chat box in WhatsApp is allowed for a message");
        t(ScreenCheck.check("com.whatsapp", "com.whatsapp", ScreenCheck.CHAT, true, false).refuse(),
                "screen: a non-chat field in WhatsApp is refused for a message");
        t(ScreenCheck.check("com.whatsapp", "com.whatsapp", ScreenCheck.STATUS, true, true).refuse(),
                "screen: a chat box is refused for a status");
        t(ScreenCheck.check("com.whatsapp", "com.whatsapp", ScreenCheck.STATUS, true, false).allow(),
                "screen: a status composer is allowed for a status");
        t(ScreenCheck.check("com.whatsapp", "com.android.chrome", ScreenCheck.CHAT, true, true).code == ScreenCheck.WAIT,
                "screen: another app in front is a wait, never a type");
        t(ScreenCheck.check("com.whatsapp", "com.whatsapp", ScreenCheck.CHAT, false, false).code == ScreenCheck.WAIT,
                "screen: no field yet is a wait");
        t(ScreenCheck.check("com.whatsapp", "com.whatsapp.w4b", ScreenCheck.CHAT, true, true).allow(),
                "screen: WhatsApp Business is accepted as WhatsApp");

        // the app map: learned screens, exact node lookup, per-app terminology, and no guessing
        AppMap m = new AppMap();
        AppMap.Screen home = new AppMap.Screen("com.facebook.katana", "fb:home", "الرئيسية");
        home.add(new AppMap.Node("الملف الشخصي", "com.facebook.katana:id/profile", "CLICK", "fb:profile"));
        m.add(home);
        t(m.find("com.facebook.katana", "fb:home") == home, "map: a known screen is found by package and signature");
        t(m.find("com.facebook.katana", "fb:unknown") == null, "map: an unknown screen is null, never a nearest match");
        t(m.nodeFor(home, "الملف الشخصي") != null, "map: a node is found by what the app calls it");
        t(m.nodeFor(home, "الحالة") == null, "map: a node that is not on this screen is not invented");
        t("fb:profile".equals(m.nodeFor(home, "الملف الشخصي").leadsTo), "map: the node knows where it leads");
        t("الملف الشخصي".equals(AppMap.term("com.facebook.katana", "بروفايلي")),
                "map: «بروفايلي» becomes Facebook's own word");
        t("قصتك".equals(AppMap.term("com.instagram.android", "ستوري")),
                "map: «ستوري» becomes Instagram's own word");
        AppMap again = AppMap.decode(m.encode());
        t(again.find("com.facebook.katana", "fb:home") != null
                && again.nodeFor(again.find("com.facebook.katana", "fb:home"), "الملف الشخصي") != null,
                "map: a stored map comes back the same");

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

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
