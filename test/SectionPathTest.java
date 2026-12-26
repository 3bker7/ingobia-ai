import ai.ingobia.voice.AppSections;
import ai.ingobia.voice.SectionPath;

import java.util.ArrayList;
import java.util.List;

/**
 * The sentence before the app moves, and the sentence when it does not arrive (main's three constraints, 23 December).
 *
 * <p>The check has to prove three things, and each one is a way this goes wrong: a line too long to say in one breath
 * does not pass; a failure that offers him nothing to do does not pass; and a row that failed is recorded rather than
 * removed, because a wrong row that is deleted is a wrong row we forget we had.
 */
public final class SectionPathTest {

    private static int passed = 0, failed = 0;

    private static void ok(boolean cond, String what) {
        if (cond) { passed++; System.out.println("OK   " + what); }
        else { failed++; System.out.println("FAIL " + what); }
    }

    private static List<String> labels(String... l) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < l.length; i++) out.add(l[i]);
        return out;
    }

    public static void main(String[] a) throws Exception {
        // 1. ONE BREATH, AND THE QUESTION IS ANSWERABLE WITH ONE WORD
        String line = SectionPath.ask("الانستجرام", "ستوري", "عمر");
        ok(line.equals("هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟"), "the line is the one main wrote: «" + line + "»");
        ok(SectionPath.oneBreath(line), "and it is one breath");
        ok(SectionPath.oneBreath(SectionPath.ask("الانستجرام", "الملف الشخصي", "عمر")), "a longer place is still one breath");
        ok(!SectionPath.oneBreath("هفتح الانستجرام وأدور على ستوري عمر وبعدين أشوف القصص اللي فوق وأفتح أول واحدة منها "
                + "وبعدين أختار الستوري وأفتحها. أفتح؟"), "a line that runs on does not pass");
        ok(!SectionPath.oneBreath("هفتح الانستجرام، وأدور على ستوري عمر. أفتح؟ تحب أفتح حاجة تانية؟"),
                "two questions do not pass");
        ok(!SectionPath.oneBreath("هفتح الانستجرام، وأدور على ستوري عمر."), "a line with no question does not pass");

        // 2. A FAILURE IS NOT A DEAD END
        AppSections m = AppSections.shipped();
        AppSections.Row wa = m.row("com.whatsapp", "status");
        String missed = SectionPath.missed("واتساب", wa, labels("Chats", "Calls", "Settings"));
        ok(missed.indexOf("مش لاقي") >= 0 && missed.indexOf("الحالات") >= 0, "a failure says what it could not find");
        ok(missed.indexOf("اللي لاقيته") >= 0 && missed.indexOf("Chats") >= 0, "and what it found instead");
        ok(SectionPath.offersSomething(missed), "and it offers him something to do: «" + missed + "»");
        ok(SectionPath.oneBreath(missed), "and it is still one breath with one question");
        ok(!SectionPath.offersSomething("مش لاقي «الحالات» في واتساب، اللي لاقيته «Chats»."),
                "a failure with no offer does not pass");

        // 3. A FAILED ROW IS RECORDED, NOT REMOVED
        SectionPath.clearFails();
        SectionPath.failed("com.whatsapp", "الحالات");
        SectionPath.failed("com.whatsapp", "الحالات");
        ok(SectionPath.failures("com.whatsapp", "الحالات") == 2, "the failure is counted");
        ok(SectionPath.failedRows().size() == 1, "one row is recorded, not two");
        ok(m.row("com.whatsapp", "status") != null, "and the row is still in the table after failing");
        ok(SectionPath.failures("com.instagram", "ستوري") == 0, "another app's row is not affected");

        // 4. THE FIRST VERSION OPENS, REACHES AND STOPS (main, 23 December). No press does anything, even when the
        // screen matched, and the words are what he hears while standing on the person's screen.
        AppSections.Row ig = m.row("com.instagram", "status");
        ai.ingobia.voice.SectionPath.Stop here = ai.ingobia.voice.SectionPath.stop("الانستجرام", ig, "عمر",
                labels("القصص", "عمر", "قصتك"));
        ok(here.arrived && here.personSeen, "the app reached the place and saw the person");
        ok(!here.mayAct, "and it still does not act: no press in this version, even on a match");
        ok(here.said.equals("وصلت لستوري عمر على الانستجرام. هي قدامك، افتحها بإيدك."),
                "the words while standing on his screen: «" + here.said + "»");
        // main's correction, 23 December: a sentence that explains what the app does not do is a bad sentence. This
        // one says where he is and what to do with his own hand.
        ok(here.said.indexOf("مش هفتح") < 0 && here.said.indexOf("لوحدي") < 0,
                "and it does not talk about the app's own caution");
        ok(here.said.split("\\s+").length <= ai.ingobia.voice.SectionPath.MAX_WORDS, "and it is one breath");
        ok(here.said.indexOf("فتحت") < 0 && here.said.indexOf("بعتت") < 0 && here.said.indexOf("عملت") < 0,
                "and it claims no action");
        // the same place, a screen without him: it says what it sees and offers, and still does not act
        ai.ingobia.voice.SectionPath.Stop noHim = ai.ingobia.voice.SectionPath.stop("الانستجرام", ig, "عمر",
                labels("القصص", "سارة"));
        ok(noHim.arrived && !noHim.personSeen, "the place was found without the person");
        ok(!noHim.mayAct, "no press for that either");
        ok(noHim.said.indexOf("دوّر عليه بإيدك") >= 0,
                "and it tells him what his own hand can do, because walking inside the section is not built: «" + noHim.said + "»");
        ok(noHim.said.indexOf("أفتح ستوري") < 0, "it does not offer a walk it cannot make");
        // a shape that does not match stops him where he is: no press on a screen we did not recognise
        ai.ingobia.voice.SectionPath.Stop changed = ai.ingobia.voice.SectionPath.stop("واتساب", wa, "عمر",
                labels("Chats", "Calls"));
        ok(!changed.arrived && !changed.mayAct, "a screen we do not recognise means no press at all");
        // and the gate is the same function the test can call: not a second copy inside the path
        ok(ai.ingobia.voice.SectionPath.ACTION_PRESSES_ALLOWED == false, "this version allows no action press");
        ok(!AppSections.mayExecuteAlone(ig), "and the row gate itself still says an unverified row may not act");

        // 5. THE RUNNER CALLS THIS FUNCTION, AND THE TEST SAYS SO BY READING THE RUNNER (main, 23 December). A test
        // that calls a function while the path builds its own sentence proves nothing about the path.
        String runner = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Paths.get("src/ai/ingobia/voice/ListeningService.java")), java.nio.charset.StandardCharsets.UTF_8);
        ok(runner.indexOf("SectionPath.stop(") >= 0, "the runner calls SectionPath.stop");
        ok(runner.indexOf("SectionPath.failed(") >= 0, "and records a failure through the same class");
        ok(runner.indexOf("· الطريق اللي أعرفه") < 0, "and it no longer composes its own sentence beside it");
        ok(runner.indexOf("AppIndex.hitFor(this, inside.app") >= 0 && runner.indexOf("Launcher.opened(") >= 0,
                "the runner opens the app itself before it reads the screen");
        // AND THE MAP BRANCH PRESSES NOTHING (main, 23 December): the claim is about this path, not about the whole
        // app - the browser agent presses elsewhere and is not part of this.
        int at = runner.indexOf("SectionPath.stop(");
        String around = at < 0 ? "" : runner.substring(Math.max(0, at - 4000), Math.min(runner.length(), at + 400));
        ok(around.indexOf("tapIn(") < 0 && around.indexOf(".press(") < 0,
                "and the map branch presses nothing: it opens, reads and stops");

        // 6. WITH THE APP JUST OPENED (main, 23 December): the app opens the program itself, then reads the screen.
        // When the place is not on that screen, «أفتح واتساب نفسه؟» would offer what was just done.
        ai.ingobia.voice.SectionPath.Stop fresh = ai.ingobia.voice.SectionPath.stop("الانستجرام", ig, "عمر",
                labels("الرئيسية", "البحث"), true);
        ok(!fresh.arrived && !fresh.mayAct, "a fresh screen without the place means no press");
        ok(fresh.said.indexOf("فتحت الانستجرام") >= 0 && fresh.said.indexOf("دوّر عليها بإيدك") >= 0,
                "and it says the app is open and leaves the searching to him: «" + fresh.said + "»");
        ok(fresh.said.indexOf("أفتح الانستجرام نفسه") < 0, "it does not offer to open what it just opened");

        // A CONDITION, NOT A SLEEP (main, 25 December): the open path asked a number of milliseconds and then decided
        // the program had opened. It asks the state now, and this pins the shape so the sleep cannot come back.
        int openAt = runner.indexOf("startActivity(hit.intent)");
        String openBlock = openAt < 0 ? "" : runner.substring(openAt, Math.min(runner.length(), openAt + 1200));
        ok(openBlock.indexOf("Thread.sleep") < 0, "opening the app waits on a condition, not a fixed sleep");
        ok(openBlock.indexOf("Wait.until(") >= 0, "and the condition is Wait.until");

        // A BLANK SCREEN IS NOT A MISSING SECTION: the program opened and nothing was drawn yet
        ai.ingobia.voice.SectionPath.Stop blank = ai.ingobia.voice.SectionPath.stop("الانستجرام", ig, "عمر",
                labels(), true);
        ok(!blank.arrived && !blank.mayAct, "a screen that has not drawn means no press");
        ok(blank.said.indexOf("الشاشة لسه مابانتش") >= 0, "and it says the screen is not there yet: «" + blank.said + "»");
        ok(blank.said.indexOf("مش لاقي") < 0, "it does not claim the section is missing");

        // 7. THE WAY THE MAP LEARNED IS SAID, NOT ONLY LOGGED (main, 26 December: the app says the tap he recorded
        // instead of «دوّر بإيدك» when the screen matches the record). The recorder sleeps by decision, so the record
        // that can exist today is the learned map; the plan is InsideMap's words, and the stop says them.
        ai.ingobia.voice.SectionPath.Stop withWay = ai.ingobia.voice.SectionPath.stop("انستجرام", ig, "عمر",
                labels("الرئيسية", "البحث"), true, "أدخل «القصص»");
        ok(withWay.said.indexOf("أدخل «القصص»") >= 0, "the way in is in the line: «" + withWay.said + "»");
        ok(withWay.said.indexOf("دوّر عليها بإيدك") < 0, "and it does not send him searching by hand");
        ok(!withWay.arrived && !withWay.mayAct, "and it still presses nothing");
        ai.ingobia.voice.SectionPath.Stop noWay = ai.ingobia.voice.SectionPath.stop("انستجرام", ig, "عمر",
                labels("الرئيسية", "البحث"), true, "");
        ok(noWay.said.indexOf("دوّر عليها بإيدك") >= 0, "with no map the old line stands: «" + noWay.said + "»");
        ok(noWay.said.indexOf("الطريق اللي أعرفه") < 0, "and it does not claim a way it does not have");
        ai.ingobia.voice.SectionPath.Stop wayWho = ai.ingobia.voice.SectionPath.stop("انستجرام", ig, "عمر",
                labels("القصص", "سارة"), false, "أدخل «القصص»، وبعدين أدور على «عمر» بنفسي");
        ok(wayWho.said.indexOf("أدور على «عمر»") >= 0, "the way in names the person too when the map knows it: «"
                + wayWho.said + "»");
        ok(wayWho.said.split("\\s+").length <= 22, "and it stays a short line");
        // the runner passes the plan it composed into the stop, and the test reads the runner to prove it
        ok(runner.indexOf("SectionPath.stop(inside.app, mapRow, inside.person, seenLabels, true, planned)") >= 0,
                "the runner hands the map's plan to the stop, so the plan is said and not only logged");

        System.out.println("SectionPathTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
