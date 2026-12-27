import ai.ingobia.voice.CorpusRun;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The corpus on the phone, held to the rules it has to obey before a number from it can be said to anyone.
 *
 * <p>Main's order, 22 December: the corpus number he has was measured on the mirror, and every number from the
 * mirror is a prediction. The phone run is only worth something if three things hold, and each of them is a way the
 * run could look right and mean nothing:
 *
 * <ul>
 *   <li><b>the same rows, the same way.</b> The row is read by index, so a resumed run and a first run agree on which
 *       row is which, and a line that is a comment is not a row;</li>
 *   <li><b>the same words.</b> The app's own name for an answer (OPEN_APP) and the corpus's (OPEN) are mapped once,
 *       here, so the two tables compare answers and not spelling;</li>
 *   <li><b>no sentence in the file.</b> The result file leaves the phone through a workflow. A file that carries his
 *       words is a file that copies his words out of the phone, so the line is codes only and this test holds it.</li>
 * </ul>
 */
public class CorpusRunTest {

    static int pass = 0, fail = 0;

    static void t(boolean ok, String what) {
        if (ok) { pass++; System.out.println("ok   " + what); }
        else { fail++; System.out.println("FAIL " + what); }
    }

    static List<String> codes(String... xs) { return new ArrayList<String>(Arrays.asList(xs)); }

    public static void main(String[] a) throws Exception {
        // ---- a row is a row, and a comment is not ----
        t(CorpusRun.parse(0, "# a note, not a row") == null, "a comment line is not a row");
        t(CorpusRun.parse(1, "") == null, "a blank line is not a row");
        t(CorpusRun.parse(2, "short\tALARM") == null, "a line with two fields is not a row");
        CorpusRun.Row r = CorpusRun.parse(7, "short\tALARM\tصحيلي السبت الصبح");
        t(r != null && r.index == 7, "the row keeps the line it came from (" + (r == null ? "null" : r.index) + ")");
        t(r != null && "short".equals(r.kind) && "ALARM".equals(r.gold), "kind and intent are read as written");
        t(r != null && "صحيلي السبت الصبح".equals(r.sentence), "the sentence is read whole");

        // ---- the real file: every row parses, and none of them is empty ----
        List<String> held = Files.readAllLines(Paths.get("data/corpus/heldout.tsv"), StandardCharsets.UTF_8);
        int rows = 0, empty = 0;
        for (int i = 0; i < held.size(); i++) {
            CorpusRun.Row x = CorpusRun.parse(i, held.get(i));
            if (x == null) continue;
            rows++;
            if (x.sentence.length() == 0 || x.gold.length() == 0) empty++;
        }
        t(rows >= 1100, "the held-out file gives " + rows + " rows");
        t(empty == 0, "every row carries an intent and a sentence (" + empty + " empty)");
        t(rows == held.size() - countComments(held), "every non-comment line is a row");

        // ---- the app's name for an answer, in the corpus's words ----
        t("OPEN".equals(CorpusRun.intent("OPEN_APP")), "OPEN_APP is the corpus's OPEN");
        t("SEND".equals(CorpusRun.intent("WA_MESSAGE")), "WA_MESSAGE is the corpus's SEND");
        t("STATUS".equals(CorpusRun.intent("WA_STATUS")), "WA_STATUS is the corpus's STATUS");
        t("SEARCH".equals(CorpusRun.intent("SEARCH_IN")), "SEARCH_IN is the corpus's SEARCH");
        t("CALL".equals(CorpusRun.intent("DIAL")), "DIAL is a call");
        t("CALL".equals(CorpusRun.intent("MISSED_CALLS")), "the missed-call list is a call question");
        t("ALARM".equals(CorpusRun.intent("ALARM")), "an intent the corpus already names is left alone");
        t("".equals(CorpusRun.intent("")), "no answer is no intent");

        // ---- what the app decided, from the codes it wrote ----
        t("ALARM".equals(CorpusRun.decided("ALARM", codes())), "a command the app ran is the answer");
        t("OPEN".equals(CorpusRun.decided("OPEN_APP", codes("CMD \u00b7 UNKNOWN"))),
                "the ran command wins over a parser that said UNKNOWN");
        t("REFUSED".equals(CorpusRun.decided("", codes("ETHICS \u00b7 NO_WEAPONS"))),
                "a refusal out loud is never an action");
        // 22 December: the order changed, and the reason is the phone. A guard code next to a real action is still an
        // action - reading the guard first would write a send that happened as a refusal - so what ran comes first.
        // The old case here passed the parser's command as "ran", which is exactly the confusion that made row 52 read
        // as a send when nothing had run.
        t("CALL".equals(CorpusRun.decided("CALL", codes("ETHICS \u00b7 NO_WEAPONS"))),
                "what ran is the answer even next to a refusal");
        t("REFUSED".equals(CorpusRun.decided("", codes("ETHICS \u00b7 NO_WEAPONS", "CMD \u00b7 CALL"))),
                "and a refusal with nothing run is a refusal, whatever the parser read");
        // «بعت طرد» on 8.92: the money guard refused out loud, nothing ran, and the row was written as a send
        t("REFUSED".equals(CorpusRun.decided("", codes("CMD \u00b7 WA_MESSAGE", "MONEY \u00b7 GUARD \u00b7 0ACTIONS"))),
                "a money sentence is a refusal, not the send the parser read");
        t("REFUSED".equals(CorpusRun.decided("", codes("CODE \u00b7 GUARD \u00b7 0ACTIONS"))),
                "and so is a request to write code");
        t("SEND".equals(CorpusRun.decided("WA_MESSAGE", codes("MONEY \u00b7 GUARD \u00b7 0ACTIONS"))),
                "but a send that really ran is a send, guard code or not");
        // the nineteen future-time rows on 8.92: the app answered out loud, ran nothing, and the row read as silence
        t("ASK".equals(CorpusRun.decided("", codes("CMD \u00b7 UNKNOWN", "LATER \u00b7 ?", "SILENT \u00b7 KEPT_R0S1"))),
                "a request at a time to come is an answer, not silence");
        // 22 December, the phone's own facts: row 24 «حط مؤقت» ran nothing and SAID something (R0S1) while the app
        // asked «قوللي المدة», and the row was written NOTHING. 77 of the 80 rows called silence were that shape.
        t("SAY".equals(CorpusRun.decided("", codes("CMD \u00b7 UNKNOWN", "MODEL \u00b7 TIMER \u00b7 70PCT",
                "SILENT \u00b7 KEPT \u00b7 R0S1"))),
                "a turn that spoke and ran nothing is an answer, not silence");
        t("SAY".equals(CorpusRun.decided("", codes("MODEL \u00b7 ALARM \u00b7 60PCT", "SILENT \u00b7 KEPT \u00b7 R0S1"))),
                "and so is a spoken answer from the alarm path");
        // 8.93 glued the two facts onto the status word and the reader kept looking for a third field: five rows of
        // the 900+ quarter read NOTHING while their own line said R0S1 (rows 1033, 1039, 1063, 1117, 1123, 22 December)
        t("SAY".equals(CorpusRun.decided("", codes("CMD \u00b7 UNKNOWN", "MODEL \u00b7 ALARM \u00b7 50PCT",
                "SILENT \u00b7 KEPT_R0S1"))),
                "the glued facts line reads the same as the three-field one");
        t("R0S1".equals(CorpusRun.factsOf(codes("SILENT \u00b7 KEPT_R0S1"))), "and the facts come out of it");
        t("R1S0".equals(CorpusRun.factsOf(codes("SILENT \u00b7 DROPPED_R1S0"))), "for a dropped turn too");
        t("R0S1".equals(CorpusRun.factsOf(codes("SILENT \u00b7 KEPT \u00b7 R0S1"))), "the old shape still reads");
        t("".equals(CorpusRun.factsOf(codes("SILENT \u00b7 KEPT"))), "a status word with no facts carries none");
        t("NOTHING".equals(CorpusRun.decided("", codes("CMD \u00b7 UNKNOWN", "SILENT \u00b7 KEPT"))),
                "and that row is silence, not a broken reader");
        t("NOTHING".equals(CorpusRun.decided("", codes("SILENT \u00b7 KEPT_R0S0"))), "R0S0 glued is still silence");
        t("NOTHING".equals(CorpusRun.decided("", codes("CMD \u00b7 UNKNOWN", "SILENT \u00b7 KEPT \u00b7 R0S0"))),
                "a turn that ran nothing and said nothing is still silence");
        t("ALARM".equals(CorpusRun.decided("ALARM", codes("SILENT \u00b7 KEPT \u00b7 R1S0"))),
                "and what ran still outranks what was said");
        t("ASK".equals(CorpusRun.decided("", codes("ASK \u00b7 NOTUNDERSTOOD", "SILENT \u00b7 KEPT \u00b7 R0S1"))),
                "an explicit «I did not understand» stays a question, not a say");

        // ---- every combination of the turn's own facts has a rule (main, 22 December) ----
        for (int i = 0; i < CorpusRun.FACTS.length; i++) {
            String facts = CorpusRun.FACTS[i];
            String answer = CorpusRun.answerOf(facts);
            t(!CorpusRun.READER_BROKEN.equals(answer), "the facts " + facts + " have a rule: " + answer);
        }
        t("SAY".equals(CorpusRun.answerOf("R0S1")), "nothing ran and he heard something: an answer");
        t("NOTHING".equals(CorpusRun.answerOf("R0S0")), "nothing ran and nothing was said: silence");
        t("".equals(CorpusRun.answerOf("R1S1")) && "".equals(CorpusRun.answerOf("R1S0")),
                "something ran: what ran decides, spoken or not");
        t(CorpusRun.READER_BROKEN.equals(CorpusRun.answerOf("R2S1")), "an unknown combination is the reader's failure");
        t(CorpusRun.READER_BROKEN.equals(CorpusRun.decided("", codes("SILENT \u00b7 KEPT \u00b7 R2S1"))),
                "and it is said out loud in the row's own answer");
        t("".equals(CorpusRun.factsOf(codes("CMD \u00b7 UNKNOWN"))), "a turn with no facts line has no facts");
        t("".equals(CorpusRun.answerOf("")), "and no facts line is not a combination to answer");

        // ---- a code the reader has never seen must fail this check, not pass unseen ----
        String[] notADecision = {"BROWSE", "BUBBLE", "CALL", "CALLS", "CALL_ROLE", "CALL_TIME", "CAPTURE", "CLOCK", "CLOSE_APP", "CONTACTS", "CORRECT", "DEVICE", "DISPLAY", "ELDER", "EMERGENCY", "ENGINE", "ENTRY", "EXIT", "FIND", "FIX", "FONT", "GATE", "HABITS", "HOUR_ONLY", "HYBRID", "INSIDE", "LAST", "LEAD", "MAP", "MATCH", "MEASURE", "MEMORY", "MODEL", "WARM", "NAMES", "NEARDAY", "OPEN_DESCRIBES", "PACE", "PERM", "PERSONAL_QUESTION", "PHOTO", "PROTECT", "READ", "READ_OUT", "RECORDS", "RECORD", "REF", "REPLY", "REPORT", "ROUTE", "RUN", "SAID", "SCHEDULE", "SCREEN", "SEARCH", "SELFCHECK", "SELF_FIX", "SEND", "SERVICE", "SHAPE", "SIGNAL", "SOURCE", "STATE", "STATUS", "STORE", "STRIP", "TEACH", "TIME_ANSWER", "TRY", "TURN", "UPDATE", "WA", "WAKE", "WALK", "WATCH"};
        java.util.Set<String> known = new java.util.HashSet<String>();
        for (int i = 0; i < notADecision.length; i++) known.add(notADecision[i]);
        String[] read = {"ETHICS", "TALK", "CANNOT", "REPEAT", "ASK", "PATH", "DYM", "TARGET", "TAKEAWAY", "SPLIT",
                "SEND_BODY", "CALL_DAY", "RECIPIENT", "WA_STATUS", "CMD", "STAGE", "MONEY", "CODE", "LATER", "SILENT",
                "NEGATION", "CONSENT"};
        for (int i = 0; i < read.length; i++) known.add(read[i]);
        java.io.File dir = new java.io.File("src/ai/ingobia/voice");
        java.io.File[] files = dir.listFiles();
        java.util.TreeSet<String> unknown = new java.util.TreeSet<String>();
        if (files != null) {
            for (int i = 0; i < files.length; i++) {
                if (!files[i].getName().endsWith(".java")) continue;
                String body = new String(java.nio.file.Files.readAllBytes(files[i].toPath()),
                        java.nio.charset.StandardCharsets.UTF_8);
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("SafeLog\\.add\\(\"([A-Z_0-9]+)\"").matcher(body);
                while (m.find()) if (!known.contains(m.group(1))) unknown.add(m.group(1));
            }
        }
        t(unknown.isEmpty(), "every code the app writes has a rule in the reader, or says it is not a decision: "
                + unknown);
        t("SAY".equals(CorpusRun.decided("", codes("NEGATION \u00b7 REFUSED"))),
                "a refusal said out loud is an answer, not silence (24 December)");
        t("SAY".equals(CorpusRun.decided("", codes("CONSENT \u00b7 STALE_PLAN"))),
                "a yes after its moment is an answer out loud, not silence (rule 31)");
        t("SAY".equals(CorpusRun.decided("", codes("TALK \u00b7 NOT_A_REQUEST"))),
                "talk is not a request");
        t("CANNOT".equals(CorpusRun.decided("", codes("CANNOT \u00b7 TIMER_THING"))),
                "«I cannot» is its own answer, not a miss");
        t("ASK".equals(CorpusRun.decided("", codes("DYM \u00b7 ASK_NEAR"))), "did-you-mean is a question");
        t("ASK".equals(CorpusRun.decided("", codes("RECIPIENT \u00b7 NOTFOUND"))),
                "a name that is nobody is a question");
        t("SEND".equals(CorpusRun.decided("", codes("CMD \u00b7 WA_MESSAGE"))),
                "a message the parser chose but did not run is still the message");
        t("NOWAKE".equals(CorpusRun.decided("", codes("STAGE \u00b7 NO_WAKE"))),
                "a sentence with no wake word is counted as that, not as nothing");
        t("GATED".equals(CorpusRun.decided("", codes("STAGE \u00b7 GATE_3"))),
                "a sentence the microphone gate dropped is counted as that");
        t("NOTHING".equals(CorpusRun.decided("", codes("STAGE \u00b7 GATE_0", "CMD \u00b7 UNKNOWN"))),
                "understood nothing and did nothing is NOTHING");
        t("ASK".equals(CorpusRun.decided("", codes("CMD \u00b7 UNKNOWN", "ASK \u00b7 GENERIC"))),
                "the app's own «I asked him» code is an answer, not silence (176 rows read as silence without it)");
        t("ASK".equals(CorpusRun.decided("", codes("CMD \u00b7 UNKNOWN", "PATH \u00b7 ASK", "PATH \u00b7 44PCT"))),
                "the route's own ask is an answer too (166 turns read as silence without it)");

        // ---- three words, and the line the mirror draws ----
        t(CorpusRun.DONE.equals(CorpusRun.verdict("ALARM", false)), "a command that ran is done");
        t(CorpusRun.DONE.equals(CorpusRun.verdict("ALARM", true)),
                "a command that ran and also asked him to confirm is still done");
        t(CorpusRun.ASKED.equals(CorpusRun.verdict("", true)), "a question with no action is asked");
        t(CorpusRun.NONE.equals(CorpusRun.verdict("", false)), "no action and no question is none");
        t(CorpusRun.assistActs(ai.ingobia.voice.Assist.NOTE, "كتبت ملاحظة: احجز دكتور"), "a note that was written is an action");
        t(!CorpusRun.assistActs(ai.ingobia.voice.Assist.NOTE, "قوللي الملاحظة نفسها"), "a note it asked for is a question");
        t(CorpusRun.assistActs(ai.ingobia.voice.Assist.CALC, "٨"), "a sum with a result is an action");
        t(!CorpusRun.assistActs(ai.ingobia.voice.Assist.CALC, "احسب إيه؟"), "a sum with nothing to work out is a question");
        t(!CorpusRun.assistActs(ai.ingobia.voice.Assist.ALARM, "أظبطه؟"),
                "an alarm that is waiting for his press is not counted here (it is marked where the screen opens)");

        // ---- the file that leaves the phone carries no words ----
        CorpusRun.Row one = CorpusRun.parse(3, "long\tCALENDAR\tحطلي موعد السبت الصبح");
        String line = CorpusRun.line(one, "CALENDAR", CorpusRun.DONE, false, 812);
        t(CorpusRun.ascii(line), "the result line is ASCII, so it cannot carry a word he said");
        t(line.split("\t", -1).length == 8, "the result line has eight fields, the last one the codes it was read from");
        t(!line.contains("موعد"), "the sentence is not in the result line");
        t(line.startsWith("3\tlong\tCALENDAR\tCALENDAR\tdone\t0\t812"), "the result line is index, kind, wanted, decided, verdict, asked, ms");
        t(!CorpusRun.ascii("صحيلي"), "the ASCII check would catch a sentence");

        // ---- the run itself: the workflow does the three things that make it evidence ----
        String wf = new String(Files.readAllBytes(Paths.get(".github/workflows/android-corpus.yml")),
                StandardCharsets.UTF_8);
        t(wf.contains("data/corpus/heldout.tsv"), "the workflow pushes the same corpus the mirror measured");
        t(wf.contains("--es measure corpus"), "the workflow drives the corpus through the app's own door");
        t(wf.contains("corpus-out.tsv"), "the workflow reads the result file back");
        t(wf.contains("adb pull"), "the result file is pulled off the phone, not read out of a log");
        int silent = 0;
        for (String raw : wf.split("\n", -1)) {
            String l = raw.trim();
            if (l.startsWith("#")) continue;
            if (l.contains("adb pull") && l.contains("|| true")) silent++;
            if (l.contains("--es measure corpus") && l.contains("|| true")) silent++;
        }
        t(silent == 0, "no measurement line is allowed to fail quietly (" + silent + ")");
        t(!wf.contains("assets/heldout"), "the corpus is not put in the build");

        // ---- the door is not open to every app on the phone (main's blocking review, 22 December) ----
        t(wf.contains("--es token"), "the workflow carries the build's token on every ask");
        // every line of the emulator script runs in its own shell, so a token held in a variable on the line before is
        // empty by the time the ask is made: run 50984407874 dispatched "pkg=from" and never reached the door. The
        // token is read from the build's own file on the same line.
        int bareVar = 0, inline = 0;
        for (String raw : wf.split("\n", -1)) {
            if (!raw.contains("--es token")) continue;
            if (raw.contains("--es token $TOKEN")) bareVar++;
            if (raw.contains("build/token.txt")) inline++;
        }
        t(bareVar == 0, "no ask takes its token from a shell variable that does not survive the line (" + bareVar + ")");
        t(inline > 0, "the asks read the token from the build's own file (" + inline + ")");
        String build = new String(Files.readAllBytes(Paths.get("build.sh")), StandardCharsets.UTF_8);
        t(build.contains("BuildToken.java") && build.contains("MEASURE_TOKEN"),
                "the build generates the token and compiles it in");
        String device = new String(Files.readAllBytes(Paths.get(".github/workflows/android-device.yml")),
                StandardCharsets.UTF_8);
        int doors = 0, withoutToken = 0;
        for (String raw : device.split("\n", -1)) {
            if (!raw.contains("--es measure ")) continue;
            doors++;
            if (!raw.contains("--es token")) withoutToken++;
        }
        t(doors > 0 && withoutToken == 0,
                "every ask in the device run carries the token (" + doors + " asks, " + withoutToken + " without)");

        String home = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/Home.java")),
                StandardCharsets.UTF_8);
        // ---- the door is not in the published build at all (main, 22 December) ----
        String stub = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/MeasureDoor.java")),
                StandardCharsets.UTF_8);
        t(!stub.contains("getStringExtra"), "the release build's door reads no extra");
        t(stub.contains("return false"), "the release build's door answers false");
        t(build.contains("! -path 'src/debug/*'"), "the release build compiles no file from src/debug");
        t(build.contains("DEBUG"), "the build decides which door to compile in");
        t(home.contains("MeasureDoor.ask(this)"), "the home screen asks the door, not an extra");
        t(!home.contains("getStringExtra(\"measure\")"), "the home screen no longer reads measure itself");
        t(home.contains("boolean measured = measuredAsk;"),
                "a refused ask changes nothing: the elder screen follows the door's answer");
        String door = new String(Files.readAllBytes(Paths.get("src/debug/ai/ingobia/voice/MeasureDoor.java")),
                StandardCharsets.UTF_8);
        t(door.contains("BuildToken.VALUE.equals(token)"), "the measurement door refuses an ask with no token");
        t(door.indexOf("BuildToken.VALUE.equals(token)") < door.indexOf("Measure.corpus("),
                "the token is checked before anything is measured");
        t(!door.contains("getStringExtra(\"corpus\")") && !door.contains("getStringExtra(\"out\")"),
                "no file path is taken from the intent");
        t(door.contains("Measure.CORPUS_IN") && door.contains("getExternalFilesDir"),
                "the corpus paths are the app's own directory");
        String debugDoor = new String(Files.readAllBytes(Paths.get("src/debug/ai/ingobia/voice/MeasureDoor.java")),
                StandardCharsets.UTF_8);
        t(debugDoor.contains("\"corpus\".equalsIgnoreCase"), "the measurement build has the corpus door");
        t(debugDoor.contains("Measure.corpus("), "the door hands the rows to the runner");

        // ---- a capability is the phone's answer, not a program launch ----
        // the app carries «طفي الفلاش» as an OPEN_APP whose target is the phone's own «TORCH_OFF», and the torch is
        // what runs. Reading the type name alone called two right rows a program launch (phone corpus 173/174,
        // 22 December), so the target is read the way the mirror reads it.
        t("TORCH".equals(CorpusRun.intent("OPEN_APP", "TORCH_OFF")), "a torch id reads as TORCH, not as OPEN");
        t("TORCH".equals(CorpusRun.intent("OPEN_APP", "TORCH_ON")), "and so does the other half of the switch");
        t("VOLUME".equals(CorpusRun.intent("OPEN_APP", "VOL_DOWN")), "a volume id reads as VOLUME");
        t("VOLUME".equals(CorpusRun.intent("OPEN_APP", "MUTE")), "and so does mute");
        t("OPEN".equals(CorpusRun.intent("OPEN_APP", "واتساب")), "a real program name is still an OPEN");
        t("OPEN".equals(CorpusRun.intent("OPEN_APP", "")), "and a command that names nothing is still an OPEN");
        t("OPEN".equals(CorpusRun.intent("OPEN_APP")), "the old one-argument reading is unchanged");
        t("TORCH".equals(CorpusRun.decided("OPEN_APP", "TORCH_OFF", codes())),
                "the decided column reads it too: «معلش طفي الفلاش» -> TORCH");
        t("OPEN".equals(CorpusRun.decided("OPEN_APP", "حاجة من التطبيقات", codes())),
                "and a placeholder is not a capability: «شغل حاجة من التطبيقات» -> OPEN");

        // ---- the verdict is the decision, read once ----
        // the two columns disagreed: a turn where the app asked with PATH · ASK was written as silence (slice
        // 51023655523: 22 of 26 silent rows were questions the app had asked, 22 December)
        t(CorpusRun.ASKED.equals(CorpusRun.verdictOf(CorpusRun.ASK)), "a question is asked, not silence");
        t(CorpusRun.ASKED.equals(CorpusRun.verdictOf(CorpusRun.CANNOT)), "and so is «I cannot»");
        t(CorpusRun.ASKED.equals(CorpusRun.verdictOf(CorpusRun.REFUSED)), "and a refusal out loud");
        t(CorpusRun.ASKED.equals(CorpusRun.verdictOf(CorpusRun.SAY)), "and an answer spoken");
        t(CorpusRun.NONE.equals(CorpusRun.verdictOf(CorpusRun.NOTHING)), "nothing is silence");
        t(CorpusRun.NONE.equals(CorpusRun.verdictOf(CorpusRun.NOWAKE)), "a dropped wake is silence");
        t(CorpusRun.NONE.equals(CorpusRun.verdictOf("")), "and so is an empty decision");
        t(CorpusRun.DONE.equals(CorpusRun.verdictOf("CALENDAR")), "an action is done");
        t(CorpusRun.DONE.equals(CorpusRun.verdictOf("SEARCH")), "and so is a search");
        t(!CorpusRun.DONE.equals(CorpusRun.verdictOf(CorpusRun.ASK)), "and a question is never done");

        // ---- no silent drop: the rule, on real cases ----
        // main, 22 December: «حطلي موعد الأحد الجاي» decided CALENDAR twice and ended with nothing. And the gate's
        // correction the same hour: the first rule asked "did it speak" and fired on turns that had already succeeded,
        // so an app that opened and stayed quiet was answered with «مفهمتش» after it had done the thing. The rule now
        // asks whether anything RAN.
        t(!ai.ingobia.voice.Silent.drop(true, true, false),
                "a turn that ran something and said nothing is an answer, not a question");
        t(!ai.ingobia.voice.Silent.drop(true, false, true), "a turn that said something is never this case");
        t(!ai.ingobia.voice.Silent.drop(true, true, true), "and neither is one that ran and spoke");
        t(ai.ingobia.voice.Silent.drop(true, false, false), "a decision that neither ran nor spoke is a question");
        t(!ai.ingobia.voice.Silent.drop(false, false, false), "a sentence the app never read is not this case");
        String service2 = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/ListeningService.java")),
                StandardCharsets.UTF_8);
        t(service2.contains("Silent.drop("), "the service uses that rule");
        t(service2.contains("TurnMark.ranType().length() > 0"), "and reads what ran from the turn's own mark");
        int turnAt = service2.indexOf("private void turn(java.util.List<String> candidates)");
        int guardAt = service2.indexOf("Silent.drop(decision, ran, said)");
        t(turnAt > 0 && guardAt > turnAt, "the rule sits in turn(), after the turn has run");
        // and the retry of a sentence without its last word may not run it a second time
        int retryAt = service2.indexOf("LEAD\", \"TAIL_RETRY");
        t(retryAt < 0 || service2.indexOf("&& TurnMark.ranType().length() == 0", service2.indexOf("String bare = Lead.tail(said);")) > 0,
                "the tail retry never runs a sentence that already ran");

        t(service2.contains("if (!running && !confirmed) return;"),
                "a confirmed sentence is never dropped by the service's running flag");
        t(service2.contains("\"DROPPED\" : \"KEPT\")"), "and every decision turn says why the guard did or did not fire");
        t(service2.contains("+ \"_R\" + (ran ? 1 : 0) + \"S\" + (said ? 1 : 0)"),
                "with the facts in the first value, so the result row keeps them");

        System.out.println(pass + " ok, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }

    static int countComments(List<String> lines) {
        int n = 0;
        for (String l : lines) {
            String t = l.trim();
            if (t.length() == 0 || t.startsWith("#")) n++;
        }
        return n;
    }
}
