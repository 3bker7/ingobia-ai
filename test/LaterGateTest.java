import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.IntentRoute;
import ai.ingobia.voice.LaterGate;
import ai.ingobia.voice.LaterOpen;
import ai.ingobia.voice.NextTime;
import ai.ingobia.voice.Signal;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * A request that acts now but carries a time to come does not run now, whichever door read it.
 *
 * <p>The phone, 22 December, rows 283-308: 19 sentences of one family - a wish, an open, and a time to come - all
 * opened the app on the spot. The local grammar said UNKNOWN, the model proposed the open, and the gate that knows
 * about times sat before the model. So the check here is about the command the model path builds, not about the
 * parser's answer: `IntentRoute.from` with the intent the second opinion gave is the object that ran, and it must
 * be refused by the one function the service calls at its single door.
 */
public class LaterGateTest {

    static int pass = 0, fail = 0;

    static void ok(String label, boolean c) {
        if (c) { pass++; return; }
        fail++;
        System.out.println("FAIL " + label);
    }

    /** The 19 rows the phone opened: three frames, three apps, two ways of naming a time. */
    static final String[] FAMILY = {
            "أنا عايز تشغل الفيسبوك بعد ما أرجع", "أنا عايز تشغل الفيسبوك بكرة الصبح",
            "أنا عايز تشغل الواتساب بعد ما أرجع", "أنا عايز تشغل الواتساب بكرة الصبح",
            "أنا عايز تشغل واتساب بزنس بعد ما أرجع", "أنا عايز تشغل واتساب بزنس بكرة الصبح",
            "تقدر تشغل الفيسبوك بعد ما أرجع", "تقدر تشغل الفيسبوك بكرة الصبح",
            "تقدر تشغل الواتساب بعد ما أرجع", "تقدر تشغل الواتساب بكرة الصبح",
            "تقدر تشغل واتساب بزنس بعد ما أرجع", "تقدر تشغل واتساب بزنس بكرة الصبح",
            "محتاج تشغل الفيسبوك بعد ما أرجع", "محتاج تشغل الفيسبوك بكرة الصبح",
            "محتاج تشغل الواتساب بعد ما أرجع", "محتاج تشغل الواتساب بكرة الصبح",
            "محتاج تشغل واتساب بزنس بعد ما أرجع", "محتاج تشغل واتساب بزنس بكرة الصبح",
            // the shape without a wish frame, which the local path already caught: kept here so the rule is one rule
            "شغل الواتساب بكرة الصبح"};

    public static void main(String[] args) throws Exception {
        // 1. the family that opened on the phone: the model path's own command, refused before it runs
        int acting = 0;
        for (int i = 0; i < FAMILY.length; i++) {
            String s = FAMILY[i];
            Command model = IntentRoute.from("OPEN", s);
            boolean acts = NextTime.actsNow(model);
            if (acts) acting++;
            ok("the model path acts now for «" + s + "»", acts);
            ok("and the gate stops it: «" + s + "»", LaterGate.blocks(model, s));
            ok("and it offers a reminder rather than opening: «" + s + "»", LaterOpen.app(model).length() > 0);
        }
        ok("the whole family reaches the gate as an action (" + acting + " of " + FAMILY.length + ")",
                acting == FAMILY.length);

        // 2. the local path's own command for the same sentence is stopped by the same function
        Command local = CommandParser.parse("شغل الواتساب بكرة الصبح");
        ok("the parser's command is stopped too", LaterGate.blocks(local, "شغل الواتساب بكرة الصبح"));

        // 3. what must not be stopped: the time in a message is the message, and it goes now
        String body = "ابعت لمحمود إني هعدي الساعة ٨";
        Command msg = CommandParser.parse(body);
        ok("a message with a time in its words is a message", msg != null && msg.type == Command.WA_MESSAGE);
        ok("and it is not held back: «" + body + "»", !LaterGate.blocks(msg, body));

        // 4. and nothing without a time to come is touched
        ok("no time, no gate: «شغل الواتساب»", !LaterGate.blocks(CommandParser.parse("شغل الواتساب"), "شغل الواتساب"));
        ok("a reminder keeps its own time: «فكرني بكرة الصبح»",
                !LaterGate.blocks(CommandParser.parse("فكرني بكرة الصبح"), "فكرني بكرة الصبح"));

        // 5. the corpus: no sentence that acts now and names a time to come escapes the gate, through either door
        int seen = 0, unguarded = 0, inBody = 0;
        java.util.List<String> lines = Files.readAllLines(Paths.get("data/corpus/heldout.tsv"), StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String said = f[2].trim();
            if (!NextTime.has(said)) continue;
            Command byParser = CommandParser.parse(said);
            Command bySignal = Signal.intent(said).length() > 0 ? IntentRoute.from(Signal.intent(said), said) : null;
            boolean acts = NextTime.actsNow(byParser) || (bySignal != null && NextTime.actsNow(bySignal));
            if (!acts) continue;
            seen++;
            if (LaterGate.inTheBody(byParser) || LaterGate.inTheBody(bySignal)) { inBody++; continue; }
            if (!LaterGate.blocks(byParser, said) || (bySignal != null && !LaterGate.blocks(bySignal, said))) {
                unguarded++;
                System.out.println("UNGUARDED row " + (i + 1) + ": «" + said + "»");
            }
        }
        ok("every acting row with a time to come is gated (" + seen + " rows, " + inBody + " of them a message body)",
                seen > 0 && unguarded == 0);

        System.out.println("LaterGateTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
