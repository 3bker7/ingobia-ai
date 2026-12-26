package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The held-out rows, through the order the app actually runs.
 *
 * <p>The rules-only number (729 of 1170) is a number about a component. This is the same slice through the parser, the
 * corrector, the model and the route, which is what a press on his phone meets. Nothing here tunes anything.
 */
public class PathHeld {

    static final class Row {
        final String kind, intent, sentence;
        /** The line this row sits on in the file, so a row can be joined with the same row measured on the phone. */
        final int at;
        Row(String k, String i, String s, int at) { kind = k; intent = i; sentence = s; this.at = at; }
    }

    static List<Row> load(String path) throws Exception {
        List<Row> out = new ArrayList<Row>();
        List<String> lines = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        for (int n = 0; n < lines.size(); n++) {
            String line = lines.get(n);
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            out.add(new Row(f[0].trim(), f[1].trim(), f[2].trim(), n));
        }
        return out;
    }

    /**
     * The instant the measure runs at: Saturday 19 December 2026, 15:00 in Cairo. Fixed so two releases are compared at
     * the same moment - the wall clock made the same build read 997 at 06:39 and 993 at 08:11 (19 December).
     */
    static final long FIXED = 1797685200000L;

    /** -v lists every asked row with its sentence, so the asked column can be read instead of counted. */
    static boolean verbose = false;

    /** Whether the sentence is a call to a named person, which only the phone's address book can settle. */
    /** The name after «لـ» in a message row: «عايز ابعت واتس لـطارق» is طارق. */
    /**
     * One row of the dump: the line it sits on, what kind of sentence it is, the intent the corpus asks for, the
     * answer the mirror gave, the bucket this tool put it in, and the sentence itself. The bucket is written by the
     * same code that prints the totals above, so the table and the number can never disagree about a row.
     */
    /**
     * A sentence that points at a person by a pronoun needs the turn before it, and this measure reads one sentence.
     *
     * <p>main, 26 December: «a mirror that reads one turn cannot judge a sentence that needs a turn before it». The
     * app resolves «اتصل بيه» from the last person named in the same conversation inside a short window
     * (TaskState.recipientFor, PronounTarget, and ListeningService.fromTask builds the call from that state), and
     * PronounContextTest pins the four cases that must ask - a stale name, another channel, a plural, a cleared
     * context. A plural is never one person, so «رن عليهم» stays in the asked column: the app asks by design.
     *
     * <p>The row moves here only when the code proves the two-turn answer, and the column says why. It is not a
     * softer «asked»: a sentence in this column is one this measure cannot judge at all.
     */
    static boolean needsTurn(String said) {
        String who = PronounTarget.of(said);
        return PronounTarget.HIM.equals(who) || PronounTarget.HER.equals(who);
    }

    static void dumpRow(StringBuilder dump, Row r, String got, String bucket) {
        dump.append(r.at).append('\t').append(r.kind).append('\t').append(r.intent).append('\t')
                .append(got).append('\t').append(bucket).append('\t').append(r.sentence).append('\n');
    }

    static String recipientOf(String said) {
        if (said == null) return "";
        int i = said.indexOf("لـ");
        if (i < 0) return "";
        String rest = said.substring(i + 2).trim();
        String[] w = rest.split("\\s+");
        return w.length == 0 ? "" : w[0].trim();
    }

    /**
     * Whether the app's call carries a name for the phone to ring.
     *
     * <p>main, 25 December: «أي مِرور بيقلّد نص المسار هو مِرور بيكذب». This used to parse the sentence again with
     * {@link CommandParser#parse} and read the target off that: the parser is one step of the read, not the read, and
     * the corrector and the model are the other two - «اتل بيه» is a call to the app and not to the parser. The name
     * the app resolved is the one it wrote in its own detail, so that is what this asks.
     */
    static boolean callToAName(String said) {
        String d = ShippedPath.detail(said);
        String name = d == null ? "" : d;
        String[] heads = {"to=", "call=", "name="};
        for (int i = 0; i < heads.length; i++) {
            if (name.startsWith(heads[i])) { name = name.substring(heads[i].length()); break; }
        }
        int k = name.indexOf(" say=");
        if (k >= 0) name = name.substring(0, k);
        name = name.trim();
        return name.length() > 0 && ShippedPath.isPerson(name);
    }

    /** Which corpus this number belongs to, read from the frozen record: a number without it is ambiguous. */
    static String corpusVersion() {
        try {
            String v = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("data/corpus/VERSION.json")),
                    java.nio.charset.StandardCharsets.UTF_8);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"corpus\": \"([^\"]+)\"").matcher(v);
            // THE HELDOUT HASH, not the first hash in the file: after corpus v2 was added the first one is train's, and a
            // number labelled with the wrong file is the defect this whole day was about (found 23 December, reported).
            // the LAST "heldout" block: VERSION.json keeps the frozen v1 nested above the live corpus, and the live one
            // is the one this number belongs to
            java.util.regex.Matcher s = java.util.regex.Pattern
                    .compile("\"heldout\": \\{\\s*\"sha256\": \"([0-9a-f]{12})").matcher(v);
            String heldSha = "";
            while (s.find()) heldSha = s.group(1);
            return "CORPUS " + (m.find() ? m.group(1) : "?") + (heldSha.length() > 0 ? " (heldout sha " + heldSha + ")" : "");
        } catch (Throwable e) {
            return "CORPUS ? (VERSION.json could not be read)";
        }
    }

    public static void main(String[] a) throws Exception {
        verbose = a.length > 1 && "-v".equals(a[1]);
        // -rows <file>: every row's own answer, keyed by the line it sits on, so the same rows measured on the phone
        // can be put beside them. The totals above stay the number that is quoted; this is the evidence under it.
        String rowsOut = "";
        for (int k = 0; k + 1 < a.length; k++) if ("-rows".equals(a[k])) rowsOut = a[k + 1];
        StringBuilder dump = new StringBuilder();
        System.out.println(corpusVersion());
        ShippedPath.load();
        // -flat: the same rows with the tiered engine taken off the corrector, so the phone's own corrector and the
        // flat one are compared on failing rows instead of on accepted repairs (main, 23 December: "fewer accepted
        // corrections is not automatically worse. A row the app reads correctly without correcting anything is a
        // pass."). The phone runs the tiered engine (ShippedPath.load sets it), so this is the exception, not the rule.
        boolean flat = false;
        for (int k = 0; k < a.length; k++) if ("-flat".equals(a[k])) flat = true;
        if (flat && ShippedPath.cor != null) { ShippedPath.cor.tier = null; System.out.println("FLAT PATH: the tiered engine is off the corrector"); }
        // the measure runs at one fixed instant, so two releases are compared at the same moment: Saturday 19 December
        // 2026, 15:00 in Cairo. The wall clock made the same build read 997 at 06:39 and 993 at 08:11 (19 December).
        ShippedPath.fixNow(FIXED);
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", java.util.Locale.US);
        System.out.println("measured at a fixed clock: " + f.format(new java.util.Date(FIXED)) + " (Africa/Cairo)");
        // the file is an argument: the second seed's held-out set is measured on its own, and the
        // first set stays as the "before" number
        List<Row> held = load(a.length > 0 ? a[0] : "data/corpus/heldout.tsv");
        Map<String, int[]> byKind = new LinkedHashMap<String, int[]>();
        int right = 0, asked = 0, wrong = 0, n = 0, phone = 0, detailed = 0, turn = 0;
        // the right column split the way main asked: done on its own, and done after he said «أيوه»
        int withoutAsking = 0, afterAsking = 0;
        // The names the phone actually has. The corpus's undamaged rows are the ones that say a name the way a person
        // says it, so a recipient that matches one of them exactly is a contact the phone would find; a damaged
        // spelling is not, and asking about it is right. Main's decision, 21 December: a clean name in a message row
        // is counted in the phone's column, because whether it sends is the phone's answer - the mirror has no
        // contacts at all, and that is why every one of them used to read as a question.
        java.util.Set<String> cleanNames = new java.util.HashSet<String>();
        for (int i = 0; i < held.size(); i++) {
            Row r = held.get(i);
            if (!"short".equals(r.kind)) continue;
            String name = recipientOf(r.sentence);
            if (name.length() > 0) cleanNames.add(name);
        }
        StringBuilder phoneByContact = new StringBuilder();
        // -v lists every asked row with its sentence, so the asked column can be read instead of counted

        // of the asked column: 0 = a question, 1 = nothing said, 2 = refused out loud, 3 = the phone answered
        final int[] quiet = new int[4];
        StringBuilder bad = new StringBuilder();
        String[] out = new String[1];
        for (int i = 0; i < held.size(); i++) {
            Row r = held.get(i);
            if ("COMPOUND".equals(r.intent)) continue;
            ShippedPath.lastConfirm = false;
            String got = ShippedPath.act(r.sentence, true, true, out);
            // main, 24 December: three states, not two. A row the app did on its own, a row it proposed and would do
            // on his «أيوه», and a row it asked and nobody answered. The first and the third are what he lives with.
            boolean confirm = ShippedPath.lastConfirm;
            if (ShippedPath.detail(r.sentence).length() > 0) detailed++;
            int[] t = byKind.get(r.kind);
            // five slots, because the phone's column and the wrong column are two different answers: the old
            // four-slot table printed the phone's rows under "wrong" and made a clean day look like 69 mistakes
            // (found 19 December while reading this very table)
            if (t == null) { t = new int[6]; byKind.put(r.kind, t); }
            n++;
            t[0]++;
            // a state question is answered with what the phone is on, not acted on and not refused: «الصوت كام»
            // is an answer (17 December). Counting it as a wrong action would say the app acted when it spoke.
            // the phone is the only thing that can answer a contact, an installed app, the call log or a
            // permission, so a row the mirror hands to the phone is counted on its own - before the intent is compared,
            // because the corpus calls some of these rows OTHER and the phone answering them is not a wrong action
            if ("PHONE".equals(got)) { phone++; t[3]++; dumpRow(dump, r, got, "decides"); continue; }
            // a message to a name the phone has: the mirror asks «مين؟» because it has no contacts, and on the phone
            // the contact is found and the message goes (ChooseContact asks only when there is more than one number)
            if ("ASK".equals(got) && ("SEND".equals(r.intent))
                    && cleanNames.contains(recipientOf(r.sentence))) {
                phone++; t[3]++; phoneByContact.append("  ").append(r.sentence).append("\n"); dumpRow(dump, r, got, "decides"); continue;
            }
            if ("OTHER".equals(r.intent)) {
                // and SAY: an OTHER row is a sentence the app must answer rather than act on (decision 29), so a
                // spoken answer is what it is asking for. «امتى التحديث الجديد» sat in the asked column as silence
                // until the app learned to answer it (20 December), and answering it is not a wrong action.
                if ("OTHER".equals(got) || "ASK".equals(got) || "CANNOT".equals(got) || "NOTHING".equals(got)
                        || "STATE".equals(got) || "SAY".equals(got)) { right++; t[1]++; dumpRow(dump, r, got, "right"); }
                else { wrong++; t[4]++; dumpRow(dump, r, got, "wrong"); if (bad.length() < 1500) bad.append("  ").append(r.kind).append(": «").append(r.sentence).append("» -> ").append(got).append("\n"); }
                continue;
            }
            // an answer that is the intent is right, including "this phone cannot": the app saying "I cannot"
            // to a request outside what it does is the correct answer, not a question. And a row whose intent
            // is ASK is a request with the thing left out, so the question IS the right answer: counting it as
            // hesitation inflated the ask rate by every incomplete sentence in the corpus
            // the phone is the only thing that can say whether an app is installed: a row the mirror hands to the phone
            // is counted on its own, never as right and never as asked (owner's order, 19 December, after S41)
            // an OTHER row is a sentence the app must answer rather than act on (decision 29, 17 December): a spoken
            // answer is what it is asking for, and «امتى التحديث الجديد» was the row that proved it - it sat in the
            // asked column as silence until the app learned to answer it (20 December)
            if (r.intent.equals(got) || ("ASK".equals(r.intent)
                    && ("NOTHING".equals(got) || "ASK".equals(got) || got.length() == 0))) {
                right++; t[1]++;
                if (confirm) afterAsking++; else withoutAsking++;
                dumpRow(dump, r, got, confirm ? "right-after-asking" : "right");
            }
            // THE ROW THAT NEEDS THE TURN BEFORE IT (main, 26 December): counted on its own, never folded into «asked»
            else if ("ASK".equals(got) && needsTurn(r.sentence)) {
                turn++; t[5]++; dumpRow(dump, r, got, "needs-turn");
                if (verbose) System.out.println("TURN\t" + r.kind + "\t«" + r.sentence + "»\t-> " + got
                        + "\twanted " + r.intent + "\tsaid: " + out[0]);
            }
            else if ("NOTHING".equals(got) || "ASK".equals(got) || "CANNOT".equals(got) || "STATE".equals(got)
                    || got.length() == 0) {
                asked++; t[2]++; dumpRow(dump, r, got, "asked");
                // AN ASK IS NOT AUTOMATICALLY A FAILURE (main, 23 December: count failing rows). A request with the
                // thing missing - an alarm with no hour, a message with no words - is answered correctly by a
                // question, and counting it as a failure inflated this column. Goal.enough is the app's own test for
                // whether the sentence carried everything, so the row says which kind of ask it is.
                if (verbose) System.out.println("ASKED\t" + r.kind + "\t«" + r.sentence + "»\t-> " + got + "\twanted " + r.intent
                        + "\tenough=" + Goal.enough(r.intent, r.sentence) + "\tsaid: " + out[0]);
                // the asked column holds two different things, and they are not the same answer: a question he can
                // act on, and the app saying nothing at all. Lumping them let a silence read as a question for a
                // whole day of numbers (17 December), so they are counted apart from here on.
                if ("ASK".equals(got)) quiet[0]++;
                else if ("NOTHING".equals(got) || got.length() == 0) quiet[1]++;
                else if ("CANNOT".equals(got)) quiet[2]++;
                else quiet[3]++;
            }
            // a call to a name is the phone's answer, not the measure's: the app rings the contact the phone has and
            // asks when the phone has nobody by that name (decision-1063, 21 December). «كلم معاد» sat in the wrong
            // column for a corpus expectation that said ASK; the reading is a call, and the address book decides.
            else if ("CALL".equals(got) && callToAName(r.sentence)) { phone++; t[3]++; dumpRow(dump, r, got, "decides"); }
            else { wrong++; t[4]++; dumpRow(dump, r, got, "wrong"); if (bad.length() < 1500) bad.append("  ").append(r.kind).append(": «").append(r.sentence).append("» -> ").append(got).append(" wanted ").append(r.intent).append("\n"); }
        }
        if (rowsOut.length() > 0) {
            Files.write(Paths.get(rowsOut), dump.toString().getBytes(StandardCharsets.UTF_8));
            System.out.println("  every row, keyed by its line, written to " + rowsOut);
        }
        System.out.println("kind             rows   right  asked   turn  phone  wrong");
        for (Map.Entry<String, int[]> e : byKind.entrySet()) {
            int[] t = e.getValue();
            System.out.println(String.format("%-16s %5d %7d %6d %6d %6d %6d", e.getKey(), t[0], t[1], t[2], t[5], t[3], t[4]));
        }
        System.out.println("THE FULL PATH, " + n + " held-out rows: " + right + " right, " + asked + " asked, "
                + turn + " needs the turn before it, " + wrong + " wrong");
        // the three columns, always told together (main, 24 December)
        System.out.println("  of the right: " + withoutAsking + " done without asking, " + afterAsking
                + " proposed and done on his «أيوه»; of the asked: " + asked + " still waiting for an answer");
        if (phoneByContact.length() > 0) {
            System.out.println("  of those, a message to a name the phone has (" + phoneByContact.toString().trim().split("\\n").length + "):");
            System.out.print(phoneByContact);
        }
        System.out.println("  " + phone + " the phone decides (a contact, an installed app, the call log, an alarm list,"
                + " a permission - the reading is right and the phone is what knows)");
        System.out.println("  what this number measures: the reading, not the execution - an app opened, a message sent,"
                + " a picture saved, the screen locked and a reminder ringing are DEVICE_TESTS, listed and not counted");
        System.out.println("  detail: " + detailed + " of " + n + " rows carry one (the hour, the repetition, the number,"
                + " the app, the recipient) - a label alone cannot say whether the hour was read right");
        System.out.println("  of the asked: " + quiet[0] + " questions, " + quiet[1] + " said nothing, "
                + quiet[2] + " refused out loud, " + quiet[3] + " answered by the phone");
        if (bad.length() > 0) System.out.println("first wrong ones:\n" + bad);
    }
}
