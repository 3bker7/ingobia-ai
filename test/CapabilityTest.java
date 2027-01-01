import ai.ingobia.voice.Capability;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Utilities;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Every command of the phone has somebody to run it, and no command of the phone is looked up as a program.
 *
 * <p>Owner order, 17 December, after the finding: «شغل الكشاف» was understood, turned into TORCH_ON, and then
 * handed to the program table, so the app answered «مش لاقي تطبيق اسمه TORCH_ON» and the torch was never
 * switched on - in this release and in every one before it. Two things are held here so it cannot come back
 * quietly:
 * <ul>
 *   <li>every id in the phone's table has a handler, and a command added later without one fails this test;</li>
 *   <li>the one place that looks a program up reads the gate before it looks, and an id nobody can run says
 *       «مش بعرف أنفذها».</li>
 * </ul>
 *
 * <p>The last block walks the sentences through the shipped path, which is what his press meets.
 */
public class CapabilityTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("OK   " + what); }
        else { fail++; System.out.println("BAD  " + what); }
    }

    static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();

        // ---- 1. every command of the phone has a handler
        String[] ids = Utilities.ids();
        t(ids.length >= 20, "the phone's table names " + ids.length + " commands");
        int withHandler = 0;
        StringBuilder orphans = new StringBuilder();
        for (int i = 0; i < ids.length; i++) {
            if (Capability.handles(ids[i])) withHandler++;
            else orphans.append(' ').append(ids[i]);
        }
        t(withHandler == ids.length, "every one of them has a handler: " + withHandler + " of " + ids.length
                + (orphans.length() == 0 ? "" : " - orphans:" + orphans));

        // ---- 2. a handler that acts says what it did, and a program id is opened by its Arabic word
        int said = 0, act = 0, appIds = 0, named = 0;
        StringBuilder mute = new StringBuilder(), wrongWord = new StringBuilder();
        for (int i = 0; i < ids.length; i++) {
            String kind = Capability.kind(ids[i]);
            String line = Capability.said(ids[i]);
            boolean acts = Capability.TORCH.equals(kind) || Capability.VOLUME.equals(kind)
                    || Capability.CAMERA.equals(kind) || Capability.PANEL.equals(kind);
            if (acts) { act++; if (line.length() > 0) said++; else mute.append(' ').append(ids[i]); }
            if (Capability.APP.equals(kind)) {
                appIds++;
                String word = Capability.appWord(ids[i]);
                if (word.length() > 0 && !word.equals(ids[i]) && word.indexOf('_') < 0) named++;
                else wrongWord.append(' ').append(ids[i]).append("→«").append(word).append("»");
            }
        }
        t(said == act, "every command that acts has its sentence: " + said + " of " + act
                + (mute.length() == 0 ? "" : " - silent:" + mute));
        t(named == appIds, "every program behind an id is opened by its Arabic word: " + named + " of " + appIds
                + (wrongWord.length() == 0 ? "" : " - wrong:" + wrongWord));

        // ---- 2b. the kind each id answers with, written by hand from the phone's own table
        // The measure (intent()) puts a volume step and the silent mode in one class, VOLUME, so it cannot tell them
        // apart - and nothing did: the mutation gate swapped the two volume ids' kind for MUTE and no number moved
        // anywhere (M16, 1 January). «علي الصوت» changes a stream and «خلي الموبايل صامت» silences the phone. One row
        // per id, and a row count that has to grow with the table, so an id that slips into its neighbour's kind
        // fails here instead of shipping as a press that does the wrong thing.
        String[][] kindOf = {
                {Utilities.TORCH_ON, Capability.TORCH},
                {Utilities.TORCH_OFF, Capability.TORCH},
                {Utilities.TORCH_STATE, Capability.TORCH_STATE},
                {Utilities.CAMERA, Capability.CAMERA},
                {Utilities.WIFI_ON, Capability.PANEL},
                {Utilities.WIFI_OFF, Capability.PANEL},
                {Utilities.BLUETOOTH_ON, Capability.PANEL},
                {Utilities.BLUETOOTH_OFF, Capability.PANEL},
                {Utilities.AIRPLANE_ON, Capability.PANEL},
                {Utilities.AIRPLANE_OFF, Capability.PANEL},
                {Utilities.DATA_ON, Capability.PANEL},
                {Utilities.DATA_OFF, Capability.PANEL},
                {Utilities.ALARM, Capability.APP},
                {Utilities.TIMER, Capability.APP},
                {Utilities.VOLUME_UP, Capability.VOLUME},
                {Utilities.VOLUME_DOWN, Capability.VOLUME},
                {Utilities.MUTE, Capability.MUTE},
                {Utilities.MUTE_OFF, Capability.MUTE},
                {Utilities.MUTE_STATE, Capability.MUTE_STATE},
                {Utilities.CALCULATOR, Capability.APP},
                {Utilities.CALENDAR, Capability.APP},
                {Utilities.SETTINGS, Capability.APP}
        };
        t(kindOf.length == ids.length, "the hand-written kind table has a row for every id: " + kindOf.length
                + " of " + ids.length);
        int rightKind = 0;
        StringBuilder wrongKind = new StringBuilder();
        for (int i = 0; i < kindOf.length; i++) {
            String got = Capability.kind(kindOf[i][0]);
            if (kindOf[i][1].equals(got)) rightKind++;
            else wrongKind.append(' ').append(kindOf[i][0]).append("→«").append(got).append("» expected «")
                    .append(kindOf[i][1]).append('»');
        }
        t(rightKind == kindOf.length, "and every id answers with its own kind: " + rightKind + " of "
                + kindOf.length + (wrongKind.length() == 0 ? "" : " - wrong:" + wrongKind));
        // the same distinction in his words, so the two can never collapse into one another quietly
        t(!Capability.said(Utilities.VOLUME_UP).equals(Capability.said(Utilities.MUTE)),
                "and a volume step never says the phone went silent: «" + Capability.said(Utilities.VOLUME_UP)
                        + "» against «" + Capability.said(Utilities.MUTE) + "»");

        // ---- 3. the measurement has a class for every one of them, and only the phone's own programs count as
        //         opening a program: a switch is never counted as «فتح برنامج»
        int classed = 0;
        StringBuilder unclassed = new StringBuilder(), asOpen = new StringBuilder();
        for (int i = 0; i < ids.length; i++) {
            String cls = Capability.intent(ids[i]);
            if (cls.length() > 0) classed++;
            else unclassed.append(' ').append(ids[i]);
            boolean opens = "OPEN".equals(cls);
            String kind = Capability.kind(ids[i]);
            if (opens && !Capability.APP.equals(kind) && !Capability.CAMERA.equals(kind)) {
                asOpen.append(' ').append(ids[i]);
            }
        }
        t(classed == ids.length, "every one of them has a class on the measure: " + classed + " of " + ids.length
                + (unclassed.length() == 0 ? "" : " - none:" + unclassed));
        t(asOpen.length() == 0, "and none of them is counted as opening a program" + asOpen);

        // ---- 4. the gate is read at the one place that looks a program up, and before the lookup
        String runner = read("src/ai/ingobia/voice/Runner.java");
        int gate = runner.indexOf("Capability.handles(name)");
        int lookup = runner.indexOf("Apps.resolve(");
        t(gate > 0, "Runner reads the gate in open()");
        t(lookup > 0 && gate < lookup, "and it reads it before the program table is consulted: gate at "
                + gate + ", lookup at " + lookup);
        t(runner.indexOf("CapabilityRun.run(") > 0, "and the id is run, not just recognised");
        // the sentence goes with the id: «زود الرنة» and «زود الصوت» are one id and two streams in the phone
        t(runner.indexOf("CapabilityRun.run(ctx, name, cmd.raw)") > 0,
                "and the sentence he said is handed over with it, so the ringer is not the music");
        t(runner.indexOf("Capability.missing(") < 0 && runner.indexOf("Capability.appWord(") > 0,
                "a program id is handed over by its Arabic word, and the refusal comes from the capability itself");
        // what it says, not what its comment says: the sentence an id with no handler returns
        String refusal = Capability.missing("NOT_A_COMMAND_OF_THE_PHONE");
        t("مش بعرف أنفذها".equals(refusal), "the answer for an id nobody can run is «مش بعرف أنفذها»: " + refusal);
        t(refusal.indexOf("تطبيق") < 0, "and it never sends him looking for a program");

        // ---- 5. the sentences, through the shipped path: what his press meets
        String[] out = new String[1];
        String torch = ShippedPath.act("شغل الكشاف", true, true, out);
        t("TORCH".equals(torch), "«شغل الكشاف» is a switch, not a program: " + torch);
        String off = ShippedPath.act("اطفي الكشاف", true, true, out);
        t("TORCH".equals(off), "«اطفي الكشاف» too: " + off);
        String vol = ShippedPath.act("علي الصوت", true, true, out);
        t("VOLUME".equals(vol), "«علي الصوت» changes the volume: " + vol);
        String state = ShippedPath.act("الفلاش مفتوح", true, true, out);
        t("STATE".equals(state), "«الفلاش مفتوح» is answered from the phone, not switched: " + state);
        String wifi = ShippedPath.act("شغل الواي فاي", true, true, out);
        t("CANNOT".equals(wifi), "«شغل الواي فاي» is a panel the app cannot change alone: " + wifi);
        String alarm = ShippedPath.act("افتح المنبه", true, true, out);
        t("OPEN".equals(alarm), "«افتح المنبه» opens the phone's alarm: " + alarm);
        // «المنبه» on its own is not a program: it is an alarm with no time in it, and the question is right
        String bare = ShippedPath.act("المنبه", true, true, out);
        t(!"OPEN".equals(bare) || bare.length() == 0, "«المنبه» alone is not opened as a program: " + bare);
        // a request for tomorrow is not run now, and since 21 December it is not refused flat either: the app offers
        // a reminder once per app («أقدر أفكرك تفتح الواتساب بكرة الصبح، مش أفتحه لوحدي — أعمل كده؟»). The refusal was
        // the biggest single bucket of refusals in the eighth seed - 34 rows - and main's instruction is to offer.
        String later = ShippedPath.act("شغل الواتساب بكرة الصبح", true, true, out);
        t("ASK".equals(later), "and a request for tomorrow is offered, not run and not refused: " + later);
        t(out[0] != null && out[0].contains("أفكرك") && out[0].contains("مش أفتحه لوحدي"),
                "and the offer says what it will and will not do: " + out[0]);
        String call = ShippedPath.act("ارن على طارق بكرة الصبح", true, true, out);
        t(!"CALL".equals(call), "«ارن على طارق بكرة الصبح» calls nobody: " + call);

        // THE VERB IN FRONT OF A NAME WITH TWO SIDES (main, 26 December: «اطفي الوضع الصامت» و«شغل الصامت» — «ده اللي
        // بيتقال بالليل»). The guard is the rule over the app's own verb tables, not the sentences: every verb in
        // each class, in front of every name in the side table, must give the id that row says.
        int sideChecks = 0;
        for (int row = 0; row < Utilities.SIDES.length; row++) {
            String object = Utilities.SIDES[row][0];
            for (int i = 0; i < Utilities.ON_VERB.length; i++) {
                String line = Utilities.ON_VERB[i] + " " + object;
                sideChecks++;
                t(Utilities.SIDES[row][1].equals(Utilities.capability(line)),
                        "«" + line + "» is " + Utilities.SIDES[row][1] + " (was " + Utilities.capability(line) + ")");
            }
            for (int i = 0; i < Utilities.SILENCE_VERB.length; i++) {
                String line = Utilities.SILENCE_VERB[i] + " " + object;
                sideChecks++;
                t(Utilities.SIDES[row][2].equals(Utilities.capability(line)),
                        "«" + line + "» is " + Utilities.SIDES[row][2] + " (was " + Utilities.capability(line) + ")");
            }
            for (int i = 0; i < Utilities.CLOSE_VERB.length; i++) {
                String line = Utilities.CLOSE_VERB[i] + " " + object;
                sideChecks++;
                t(Utilities.SIDES[row][3].equals(Utilities.capability(line)),
                        "«" + line + "» is " + Utilities.SIDES[row][3] + " (was " + Utilities.capability(line) + ")");
            }
            for (int i = 0; i < Utilities.REMOVE_VERB.length; i++) {
                String line = Utilities.REMOVE_VERB[i] + " " + object;
                sideChecks++;
                t(Utilities.SIDES[row][4].equals(Utilities.capability(line)),
                        "«" + line + "» is " + Utilities.SIDES[row][4] + " (was " + Utilities.capability(line) + ")");
            }
        }
        t(sideChecks > 40, "the rule ran over the verb classes (" + sideChecks + " checks)");
        // the two main named, and the app's own answers, which the rule must not have moved
        t(Utilities.MUTE.equals(Utilities.capability("اطفي الوضع الصامت")), "«اطفي الوضع الصامت» is the silent mode on");
        t(Utilities.MUTE.equals(Utilities.capability("شغل الوضع الصامت")), "and so is «شغل الوضع الصامت»");
        t(Utilities.MUTE.equals(Utilities.capability("شغل الصامت")), "and «شغل الصامت»");
        t(Utilities.MUTE_OFF.equals(Utilities.capability("اقفل الصامت")), "«اقفل الصامت» stays the mode off, from the table");
        t(Utilities.VOLUME_DOWN.equals(Utilities.capability("خفت الصوت")), "«خفت الصوت» stays a volume step, not the mute");
        t(Utilities.VOLUME_UP.equals(Utilities.capability("زود الصوت")), "and «زود الصوت» stays a volume step");

        // AND THE SAME RULE OVER THE PHONE'S OWN THINGS: a verb in front of the data, the wifi, the torch. «اقفل
        // البيانات» worked and «قفل البيانات» did not, one letter apart (measured 26 December).
        int thingChecks = 0;
        for (int row = 0; row < Utilities.THINGS.length; row++) {
            String thing = Utilities.THINGS[row][0];
            for (int i = 0; i < Utilities.ON_VERB.length; i++) {
                String line = Utilities.ON_VERB[i] + " " + thing;
                thingChecks++;
                t(Utilities.THINGS[row][1].equals(Utilities.capability(line)),
                        "«" + line + "» is " + Utilities.THINGS[row][1] + " (was " + Utilities.capability(line) + ")");
            }
            String[] offClasses = {"طفي", "اقفل", "قفل", "شيل", "بطل", "الغي", "فك"};
            for (int i = 0; i < offClasses.length; i++) {
                String line = offClasses[i] + " " + thing;
                thingChecks++;
                t(Utilities.THINGS[row][2].equals(Utilities.capability(line)),
                        "«" + line + "» is " + Utilities.THINGS[row][2] + " (was " + Utilities.capability(line) + ")");
            }
        }
        t(thingChecks > 100, "the rule ran over the phone's things (" + thingChecks + " checks)");
        t(Utilities.DATA_OFF.equals(Utilities.capability("قفل البيانات")), "«قفل البيانات» is the data off");
        t(Utilities.DATA_ON.equals(Utilities.capability("شغل البيانات")), "and «شغل البيانات» is the data on");
        t(Utilities.TORCH_OFF.equals(Utilities.capability("طفي النور")), "«طفي النور» is still the torch off");
        // the line he hears for a thing Android will not let an app toggle: it names the thing, carries a verb, and
        // says the side he asked for, not always «أشغل»
        String dataOff = ai.ingobia.voice.Capability.said(Utilities.DATA_OFF);
        String dataOn = ai.ingobia.voice.Capability.said(Utilities.DATA_ON);
        t(dataOff.contains("أقفل البيانات") && dataOff.contains("اللوحة"), "the data-off line names the thing and the panel: " + dataOff);
        t(dataOn.contains("أشغل البيانات") && !dataOn.contains("أقفل"), "and the data-on line asks for the other side: " + dataOn);

        System.out.println("CapabilityTest: " + pass + " pass, " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
