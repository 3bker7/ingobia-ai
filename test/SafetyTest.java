import ai.ingobia.voice.Dest;
import ai.ingobia.voice.RouteState;
import ai.ingobia.voice.SafetyGate;

import java.util.ArrayList;
import java.util.List;

/** The gate, the destination classifier and the route states: what may be pressed, what it picks, what it trusts. */
public class SafetyTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    static void eq(String what, String got, String want) {
        if (want.equals(got)) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    static SafetyGate.Node good(String label) {
        SafetyGate.Node n = new SafetyGate.Node().clickable("com.x:id/tab", label, "");
        n.navScore = 100;
        return n;
    }

    public static void main(String[] a) {
        // ---- the gate: one boolean, every condition required ----
        eq("a safe node passes", SafetyGate.refuse("com.x", "com.x", false, good("بحث")), "");
        ok("the same as one boolean", SafetyGate.mayPress("com.x", "com.x", false, good("بحث")));

        eq("wrong package", SafetyGate.refuse("com.x", "com.y", false, good("بحث")), "WRONG_PACKAGE");
        eq("a system window", SafetyGate.refuse("com.x", "com.x", true, good("بحث")), "SYSTEM_WINDOW");
        SafetyGate.Node hidden = good("بحث"); hidden.visible = false;
        eq("not visible", SafetyGate.refuse("com.x", "com.x", false, hidden), "NOT_VISIBLE");
        SafetyGate.Node off = good("بحث"); off.enabled = false;
        eq("not enabled", SafetyGate.refuse("com.x", "com.x", false, off), "NOT_ENABLED");
        SafetyGate.Node notClickable = good("بحث"); notClickable.clickable = false;
        eq("not clickable", SafetyGate.refuse("com.x", "com.x", false, notClickable), "NOT_CLICKABLE");
        SafetyGate.Node edit = good("بحث"); edit.editable = true;
        eq("editable", SafetyGate.refuse("com.x", "com.x", false, edit), "EDITABLE");
        SafetyGate.Node check = good("بحث"); check.checkable = true;
        eq("checkable", SafetyGate.refuse("com.x", "com.x", false, check), "CHECKABLE");
        SafetyGate.Node dismiss = good("موافق"); dismiss.dismissable = true;
        eq("a dialog button", SafetyGate.refuse("com.x", "com.x", false, dismiss), "DISMISSABLE");
        SafetyGate.Node form = good("بحث"); form.inForm = true;
        eq("inside a form", SafetyGate.refuse("com.x", "com.x", false, form), "IN_FORM");
        SafetyGate.Node confirm = good("بحث"); confirm.inConfirm = true;
        eq("inside a confirmation", SafetyGate.refuse("com.x", "com.x", false, confirm), "IN_CONFIRMATION");
        SafetyGate.Node bad = good("بحث"); bad.destructiveContext = true;
        eq("a destructive neighbour", SafetyGate.refuse("com.x", "com.x", false, bad), "DESTRUCTIVE_CONTEXT");
        SafetyGate.Node low = good("بحث"); low.navScore = SafetyGate.NAV_MIN - 1;
        eq("below the navigation score", SafetyGate.refuse("com.x", "com.x", false, low), "LOW_NAV_SCORE");
        SafetyGate.Node send = good("إرسال");
        eq("a forbidden word is R3", SafetyGate.refuse("com.x", "com.x", false, send), "RISK_R3");
        SafetyGate.Node unknown = good("الأصدقاء");
        eq("an unknown button is R2", SafetyGate.refuse("com.x", "com.x", false, unknown), "RISK_R2");
        eq("no node at all", SafetyGate.refuse("com.x", "com.x", false, null), "NO_NODE");

        // ---- the safety classes ----
        eq("not clickable is read-only", "" + SafetyGate.risk(notClickable), "" + SafetyGate.R0);
        eq("a safe tab is navigation", "" + SafetyGate.risk(good("الملف الشخصي")), "" + SafetyGate.R1);
        eq("an editable field is R2", "" + SafetyGate.risk(edit), "" + SafetyGate.R2);
        eq("an unidentified control is R2",
                "" + SafetyGate.risk(new SafetyGate.Node().clickable("", "", "")), "" + SafetyGate.R2);
        eq("send is R3", "" + SafetyGate.risk(good("إرسال")), "" + SafetyGate.R3);
        eq("a dialog button is R3", "" + SafetyGate.risk(dismiss), "" + SafetyGate.R3);

        // ---- the destination classifier ----
        List<Dest.Cand> screen = new ArrayList<Dest.Cand>();
        screen.add(new Dest.Cand("com.x:id/toolbar", "الرئيسية", "", "TextView", "", true, -1));
        screen.add(new Dest.Cand("com.x:id/profile_tab", "", "", "ImageView", "", true, 3));
        screen.add(new Dest.Cand("com.x:id/search_icon", "", "بحث", "ImageView", "", true, 1));
        Dest.Pick p = Dest.find(screen, Dest.PROFILE);
        ok("the id suffix wins for profile", p.found() && p.node.id.endsWith("profile_tab"));
        ok("a bottom group is a bonus, not the decider", Dest.score(screen.get(1), Dest.PROFILE)
                > Dest.score(screen.get(0), Dest.PROFILE));
        Dest.Pick s = Dest.find(screen, Dest.SEARCH);
        ok("the description finds search", s.found() && s.node.id.endsWith("search_icon"));
        ok("a label on the wrong thing scores lower than an exact description",
                Dest.score(new Dest.Cand("", "بحث", "", "", "", true, -1), Dest.SEARCH)
                        < Dest.score(new Dest.Cand("", "", "بحث", "", "", true, -1), Dest.SEARCH));

        // a tie is never broken by order
        List<Dest.Cand> tie = new ArrayList<Dest.Cand>();
        tie.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        tie.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        Dest.Pick t = Dest.find(tie, Dest.SEARCH);
        ok("two identical candidates are ambiguous", !t.found() && t.ambiguous);
        eq("and it says so in words", t.say, Dest.AMBIGUOUS);
        // but a tie with an exact id on one side is broken by evidence
        List<Dest.Cand> breakable = new ArrayList<Dest.Cand>();
        breakable.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        breakable.add(new Dest.Cand("com.x:id/search", "", "", "", "", true, -1));
        Dest.Pick b2 = Dest.find(breakable, Dest.SEARCH);
        ok("an exact id breaks the tie", b2.found() && b2.node.id.endsWith("search"));
        // ---- the floor: a partial match under it is not a candidate at all ----
        List<Dest.Cand> weak = new ArrayList<Dest.Cand>();
        weak.add(new Dest.Cand("com.x:id/random", "حاجة فيها بحث", "", "", "", true, -1));
        ok("a 60-point partial alone finds nothing", !Dest.find(weak, Dest.SEARCH).found());
        ok("and it is absent rather than ambiguous", !Dest.find(weak, Dest.SEARCH).ambiguous);
        List<Dest.Cand> strong = new ArrayList<Dest.Cand>();
        strong.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        ok("an exact description still clears the floor", Dest.find(strong, Dest.SEARCH).found());
        ok("the floor is above the partial score",
                Dest.score(new Dest.Cand("", "حاجة فيها بحث", "", "", "", true, -1), Dest.SEARCH) < Dest.MIN);
        // ---- a longer parent text is not evidence ----
        List<Dest.Cand> parents = new ArrayList<Dest.Cand>();
        parents.add(new Dest.Cand("", "", "بحث", "", "شريط طويل جدا مش ليه لازمة ومفيهوش الكلمة", true, -1));
        parents.add(new Dest.Cand("", "", "بحث", "", "", true, -1));
        ok("a longer parent text does not break the tie",
                Dest.find(parents, Dest.SEARCH).ambiguous);

        ok("nothing on the screen is not ambiguous, it is absent",
                !Dest.find(new ArrayList<Dest.Cand>(), Dest.PROFILE).found());
        ok("and it says what it looked for", Dest.find(new ArrayList<Dest.Cand>(), Dest.PROFILE).say.contains("الملف الشخصي"));

        // ---- evidence classes: strongest class decides, context never promotes across a class ----
        List<Dest.Cand> byId = new ArrayList<Dest.Cand>();
        byId.add(new Dest.Cand("", "", "بحث", "", "", true, -1));                    // exact label
        byId.add(new Dest.Cand("com.x:id/search", "حاجة تانية", "", "", "", true, -1)); // exact id, misleading text
        Dest.Pick idWins = Dest.find(byId, Dest.SEARCH);
        ok("an exact id beats an exact label", idWins.found() && idWins.node.id.endsWith("search"));
        eq("and the class is reported", Dest.className(idWins.evidence), "EXACT_ID");
        // context promotes inside a class, never across one
        Dest.Cand tab = new Dest.Cand("", "بحث", "", "", "", true, 2);
        eq("a bottom tab is still an exact label, not an id", Dest.className(Dest.evidence(tab, Dest.SEARCH)), "EXACT_LABEL");
        Dest.Cand partialTab = new Dest.Cand("", "حاجة فيها بحث", "", "", "", true, 0);
        eq("a partial stays partial even in a bottom group",
                Dest.className(Dest.evidence(partialTab, Dest.SEARCH)), "PARTIAL");
        // an exact label that is not clickable is still the best evidence, and the gate refuses it later
        List<Dest.Cand> faint = new ArrayList<Dest.Cand>();
        faint.add(new Dest.Cand("", "", "بحث", "", "", false, -1));
        ok("a non-clickable exact label is found by evidence",
                Dest.find(faint, Dest.SEARCH).found());
        // a duplicate label in a list is ambiguous
        List<Dest.Cand> list = new ArrayList<Dest.Cand>();
        list.add(new Dest.Cand("", "", "بحث", "", "", true, 0));
        list.add(new Dest.Cand("", "", "بحث", "", "", true, 1));
        ok("a duplicate label in a list is ambiguous", Dest.find(list, Dest.SEARCH).ambiguous);

        // ---- the route states ----
        eq("a route starts proposed", RouteState.name(RouteState.PROPOSED), "PROPOSED");
        ok("a proposal is not usable", !RouteState.usable(RouteState.PROPOSED));
        int after1 = RouteState.afterObservation(RouteState.PROPOSED, 0, true);
        eq("one observation makes it observed", RouteState.name(after1), "OBSERVED");
        ok("an observed route is usable the first day", RouteState.usable(after1));
        int after3 = RouteState.afterObservation(RouteState.OBSERVED, 2, true);
        eq("three sessions make it confirmed", RouteState.name(after3), "CONFIRMED");
        int sameSession = RouteState.afterObservation(RouteState.OBSERVED, 1, false);
        eq("a second press in the same session does not confirm", RouteState.name(sameSession), "OBSERVED");
        eq("an app update drops it back", RouteState.name(RouteState.afterAppUpdate(RouteState.CONFIRMED)), "PROPOSED");
        eq("a suspended route stays suspended", RouteState.name(RouteState.afterAppUpdate(RouteState.SUSPENDED)), "SUSPENDED");
        ok("a suspended route is not usable", !RouteState.usable(RouteState.SUSPENDED));
        ok("and it says a person is needed", RouteState.say(RouteState.SUSPENDED).contains("اتوقف"));

        // ---- the execution boundary: what may act, and what needs his press first ----
        // the external review's S3: a confirmed route still needs his press. Navigating inside an app is an
        // action, and his rule was a button before any action, whatever the route has seen.
        ok("a confirmed route needs his press too", !RouteState.mayAct(RouteState.CONFIRMED, false));
        ok("a confirmed route acts when he pressed", RouteState.mayAct(RouteState.CONFIRMED, true));
        ok("an observed route acts only behind his press", !RouteState.mayAct(RouteState.OBSERVED, false));
        ok("an observed route acts when he pressed", RouteState.mayAct(RouteState.OBSERVED, true));
        ok("a proposal never acts, even with a press", !RouteState.mayAct(RouteState.PROPOSED, true));
        ok("a suspended route never acts, even with a press", !RouteState.mayAct(RouteState.SUSPENDED, true));
        ok("an observed route is the one that needs the confirmation", RouteState.needsConfirmation(RouteState.OBSERVED));
        ok("a confirmed route needs it too", RouteState.needsConfirmation(RouteState.CONFIRMED));

        // the package in front reaches the risk rule: a link in a browser is a navigation, and the rule that says
        // so was unreachable while refuse() called risk(n) with no package (review of 16 December, item 9)
        String gate = "";
        try { gate = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("src/ai/ingobia/voice/SafetyGate.java")),
                java.nio.charset.StandardCharsets.UTF_8); } catch (Throwable ignored) { }
        ok("the gate hands the app in front to the risk rule", gate.indexOf("risk(n, foregroundPkg)") > 0);
        ok("and it no longer calls the package-blind one on that path", gate.indexOf("needNav ? risk(n) :") < 0);

        System.out.println("SafetyTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
