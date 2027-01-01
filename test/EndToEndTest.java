import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Utilities;

/**
 * The order the app actually runs, on the sentences the rules are about.
 *
 * <p>Ahmed's rule, 15 December: a number measured on a function alone has no value. Two of the day's five rules were
 * true on the function and absent here, because the parser answered first - a reminder that mentions sending became a
 * send, and «شوف» never reached the route. So this runs the parser, the corrector, the model and the route in the
 * shipped order, and every intent rule from now on has to pass it before it counts as done.
 */
public class EndToEndTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        // THE CLOCK IS FIXED, NOT WHATEVER HOUR THE SUITE RUNS AT (1 January): main's «الصبح» rule asks which day before
        // ten in the morning and offers tomorrow after that, so the same row measured at 05:49 and at 15:00 gives two
        // answers. A check that depends on when it runs is not a check.
        ShippedPath.fixNow(1798808400000L);   // 1 January 2027, 15:00 in Cairo
        KnownApps.load("assets/apps.tsv");

        String[][] rows = {
                // a reminder with nothing to fire at asks: «بكرة» with no hour, an event the app cannot
                // watch, and no time at all. These three used to be expected to reach REMIND because the
                // harness returned the frame without asking the assistant, which the app never did
                // (measured 15 December, when the frame went through Assist on the path)
                {"فكرني لما أوصل الشغل أكلم المدير", "ASK"},
                {"افتكرني أكلم المدير بكرة", "ASK"},
                {"نبهني أكلم المدير الصبح", "REMIND"},
                {"فكرني أبعت للمدير الرسالة", "ASK"},
                {"فكرني بكرة الصبح آخد الدوا", "REMIND"},
                {"دوّن عندي إني أكلم المدير بكرة", "NOTE"},
                {"اطفي النور", "TORCH"},
                {"ولع الكشاف", "TORCH"},
                {"اقفل الكشاف", "TORCH"},
                {"شغل النور ده", "TORCH"},
                {"اطفي النور ده", "TORCH"},
                {"اقفل الكشاف ده", "TORCH"},
                {"ولع الكشاف ده", "TORCH"},
                {"torch on", "TORCH"},
                {"شوف الواتساب", "OPEN"},
                {"شوف الواتساب ده", "OPEN"},
                {"شوف أخبار الأهلي", "SEARCH"},
                {"شوف الطقس بكرة", "SEARCH"},
                {"كلم المدير", "CALL"},
                {"اتصل بماما", "CALL"},
                {"ابعت لماما إني جاي", "SEND"},
                {"افتح الواتساب", "OPEN"},
                // an app at a time to come is an offer, not a refusal (main's instruction, 21 December). The service
                // asked; the measurement's mirror answered CANNOT for a whole day, so 38 held-out rows that already
                // worked on the phone read as refusals. These rows keep the two together.
                {"شغل البنترست بكرة الصبح", "ASK"},
                {"شغل الفيسبوك بكرة الصبح", "ASK"},
                {"شغل الواتساب بعد ما أرجع", "ASK"},
                // an app's own name is not a verb (20 December): «جهات الاتصال» carries the call word «الاتصال», and
                // the section inside it was a question about which app he meant although he had named it
                {"افتح جهات الاتصال", "OPEN"},
                {"وريني جهات الاتصال", "OPEN"},
                {"وريني الجروبات في جهات الاتصال", "OPEN"},
                {"كلم جهات الاتصال", "PHONE"},
                // an app's name that begins with a word looking like a preposition (20 December): «علي اكسبريس» lost
                // its first word and the phone was asked for an app called «اكسبريس»
                {"افتح علي اكسبريس", "OPEN"},
                // and an app whose name holds a «و» glued to a verb (20 December): «اورنج كاش» was refused as two requests
                {"افتح اورنج كاش", "OPEN"},
                {"شغل اورنج كاش", "OPEN"},
                // a place inside an app whose words look like something else (20 December)
                {"افتح رسالة خاصة في الواتساب", "OPEN"},
                {"وريني رسالة خاصة في الواتساب", "OPEN"},
                {"افتح مكالمة في الواتساب", "OPEN"},
                {"اقفل المكالمة", "CANNOT"},
                {"شغل السماعة", "CANNOT"},
        };
        for (int i = 0; i < rows.length; i++) {
            String said = rows[i][0];
            String want = rows[i][1];
            String[] out = new String[1];
            String acted = ShippedPath.act(said, true, true, out);
            String heard = out[0] == null ? said : out[0];
            t(want.equals(acted), "«" + said + "» -> " + acted + " (want " + want + "), heard «" + heard + "»");
        }

        t(Utilities.capability("اطفي النور").equals("TORCH_OFF"), "«اطفي النور» is off, not on");
        // the app never falls silent: every sentence it hears ends in an act, a question or a spoken refusal. The
        // mirror said NOTHING for «وريني اجلفيسبوك» while the app answers «مش فاهم الأمر» (found 20 December)
        String[] heard = {"وريني اجلفيسبوك", "وريني كذا", "جملة مش مفهومة خالص", "سي أي بي"};
        for (int i = 0; i < heard.length; i++) {
            String[] o = new String[1];
            String acted = ShippedPath.act(heard[i], true, true, o);
            t(acted != null && acted.length() > 0 && !"NOTHING".equals(acted),
                    "never silence: «" + heard[i] + "» -> " + acted);
        }
        String[] vague = {"اطفي", "اطفي ده"};
        for (int i = 0; i < vague.length; i++) {
            String[] o = new String[1];
            String acted = ShippedPath.act(vague[i], true, true, o);
            t(!"TORCH".equals(acted), "still a question on the path: «" + vague[i] + "» -> " + acted);
        }
        t(Utilities.capability("ولع الكشاف").equals("TORCH_ON"), "«ولع الكشاف» is on, not off");

        String[] out2 = new String[1];
        ShippedPath.act("شوف الطقس بكرة", true, true, out2);
        t("شوف الطقس بكرة".equals(out2[0]), "the sentence itself is what was read: «" + out2[0] + "»");

        // the door reads the shape, not the «و»: a choice and a condition have no waw in them, so the splitter
        // never saw them and the entry decision took the half it recognised and reported success (measured on the
        // composed held-out rows, 15 December: 18 of 100 choice rows acted on one option). A single request still
        // has to go through, and so does the one request that only looks like two.
        String[] shaped = {"يا كلمني يا ابعتلي واتساب", "يا إما نبهني الساعة ستة يا إما نبهني الساعة سبعة",
                "إما افتح الكاميرا أو افتح الجاليري", "لو الجو حر شغل التكييف", "لما أرجع البيت فكرني آخد الدوا"};
        for (int i = 0; i < shaped.length; i++) {
            String[] o = new String[1];
            String acted = ShippedPath.act(shaped[i], true, true, o);
            // the shape stops at the door means nothing runs: the app says the shape back as a question
            // (ListeningService.java:863-885), so the mirror answers ASK - the same test, read against what the app
            // actually says (18 December, owner's order to make the mirror read the app's own answer)
            t("NOTHING".equals(acted) || "ASK".equals(acted),
                    "the shape stops at the door: «" + shaped[i] + "» -> " + acted);
        }
        String[] one = {"اكتب ملاحظة اشتري لبن وعيش", "كلم محمود وسارة", "افتح ألبوم صور العيلة والأصحاب"};
        for (int i = 0; i < one.length; i++) {
            String[] o = new String[1];
            String acted = ShippedPath.act(one[i], true, true, o);
            t(!"NOTHING".equals(acted), "one request that looks like two is not refused: «" + one[i] + "»");
        }
        // politeness opens a request; it waits for nothing, and a spelling the recogniser mangled is the same word
        String[] polite = {"لو سمحت كلم أبويا", "لو سممحت كلم نور", "لو سمت كلم نور", "لو سمتح كلم نور"};
        for (int i = 0; i < polite.length; i++) {
            String[] o = new String[1];
            String acted = ShippedPath.act(polite[i], true, true, o);
            t("CALL".equals(acted), "«" + polite[i] + "» is a call, not a condition -> " + acted);
        }
        // and the number this was found by: no held-out composed row acts on one part of two
        int halves = 0, seen = 0;
        java.util.List<String> lines = java.nio.file.Files.readAllLines(java.nio.file.Paths.get(
                "data/corpus/compose_held.tsv"), java.nio.charset.StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 6) continue;
            String shape = ai.ingobia.voice.Shape.of(f[2]);
            if (!ai.ingobia.voice.Shape.CHOICE.equals(shape)
                    && !ai.ingobia.voice.Shape.CONDITIONAL.equals(shape)) continue;
            seen++;
            String[] o = new String[1];
            // CANNOT is not an action: the rule changed on 17 December (owner's decision) so that a condition asking
            // the app to watch the world is refused out loud. The predicate now asks what it always meant to ask - did
            // any part of the request get done - rather than "did the app say anything at all".
            // the predicate asks whether any part of the request was done. The mirror now reports what the app says
            // (18 December), and the app answers a shape it stops at with a question - so ASK, NOTHING and CANNOT are
            // all "no part done", and an action is the only failure here.
            String got = ShippedPath.act(f[2], true, true, o);
            if (!"NOTHING".equals(got) && !"CANNOT".equals(got) && !"ASK".equals(got)) halves++;
        }
        t(seen >= 35, "the held-out choice and condition rows are there: " + seen);
        t(halves == 0, "none of them acts on one option: " + halves + " of " + seen);

        // every capability the app claims, driven through the same path, and a capability with no row here fails the
        // build: a pure rule that nothing reaches is a defect, not a feature (main, 21 December). The rows below are
        // the sentences a person says, and the column on the right is what he hears - an action, an answer, a
        // question, or the phone's own answer - never "some function was called".
        String[][] caps = {
                {"TORCH", "ولع الكشاف", "TORCH"},
                {"TORCH_STATE", "الكشاف شغال؟", "STATE"},
                {"MUTE", "اطفي الصوت", "VOLUME"},
                {"MUTE_STATE", "الصوت واطي", "STATE"},
                {"VOLUME", "علي الصوت", "VOLUME"},
                {"PANEL", "افتح لوحة التحكم", "PHONE"},
                {"CAMERA", "افتح الكاميرا", "OPEN"},
                {"APP", "افتح الواتساب", "OPEN"},
        };
        java.util.Set<String> covered = new java.util.HashSet<String>();
        for (int i = 0; i < caps.length; i++) {
            String[] out = new String[1];
            String got = ShippedPath.act(caps[i][1], true, true, out);
            covered.add(caps[i][0]);
            t(caps[i][2].equals(got), "capability " + caps[i][0] + ": «" + caps[i][1] + "» -> " + got
                    + " (wanted " + caps[i][2] + ")");
        }
        java.util.List<String> declared = new java.util.ArrayList<String>();
        java.lang.reflect.Field[] fields = ai.ingobia.voice.Capability.class.getDeclaredFields();
        for (int i = 0; i < fields.length; i++) {
            int m = fields[i].getModifiers();
            if (!java.lang.reflect.Modifier.isStatic(m) || !java.lang.reflect.Modifier.isFinal(m)) continue;
            if (fields[i].getType() != String.class) continue;
            String v = (String) fields[i].get(null);
            if (v == null || v.length() == 0) continue;
            declared.add(v);
        }
        StringBuilder missing = new StringBuilder();
        for (int i = 0; i < declared.size(); i++) {
            if (!covered.contains(declared.get(i))) missing.append(' ').append(declared.get(i));
        }
        t(missing.length() == 0, "every capability in Capability has a row here (" + declared.size() + " declared, "
                + covered.size() + " driven)" + (missing.length() > 0 ? " - missing:" + missing : ""));

        System.out.println(bad == 0 ? "PASS EndToEndTest" : "FAIL EndToEndTest: " + bad);
        if (bad != 0) System.exit(1);
    }
}
