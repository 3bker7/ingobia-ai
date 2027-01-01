package ai.ingobia.voice;

import ai.ingobia.voice.Assist;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Talk;
import ai.ingobia.voice.Corrector;
import ai.ingobia.voice.Hybrid;
import ai.ingobia.voice.IngobiaModel;
import ai.ingobia.voice.IntentModel;
import ai.ingobia.voice.MoneyGuard;
import ai.ingobia.voice.Normalize;
import ai.ingobia.voice.Split;
import ai.ingobia.voice.TextEngine;
import ai.ingobia.voice.TrainedPath;
import ai.ingobia.voice.Understanding;
import ai.ingobia.voice.Utilities;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

// not a suite test: it prints a measurement table and asserts nothing; its numbers are quoted in row 123 and
// in docs/HIS-OWN-NUMBERS.md, and the defaults it decided are pinned by test/ShippedDefaultsTest.java.
/**
 * The switches, measured through the path the app actually runs.
 *
 * <p>Every earlier number was measured on one component called directly: the rules engine called on every
 * sentence, the corrector called on every sentence. Neither is what a fresh install does. In the shipped order
 * the parser decides first, the corrector runs only when the parser did not understand, the trained model acts
 * only above its floor, and the rules engine is shadow only unless model_live is on. So the same sentence can
 * score well on a component and do nothing on the phone.
 *
 * <p>This class runs that order with the two switches as arguments, on his 65 correct sentences (damage: did the
 * app change a sentence he said right) and on the external 40 (as meant, no damage). A switch is turned on by
 * default only if it holds here, on this path.
 */
public final class ShippedPath {

    /**
     * The clock the mirror measures with. It was the wall clock, and the same build measured 997 right at 06:39 and 993 at
     * 08:11 while every sentence produced the same action line for line (found 19 December). A number that moves with the
     * hour is not a number two releases can be compared on, so the measure runs at a fixed instant and says which one.
     */
    public static long NOW = System.currentTimeMillis();

    /** Fix the clock the measure runs at. Only the measurement calls this; the app always reads the real clock. */
    public static void fixNow(long at) { NOW = at; }

    /**
     * The external corrector file, in the tree. It used to be read from /downloads, a path that exists on one machine
     * and not in the repo, so the report that reads it could not run anywhere else and failed without saying so
     * (main, 21 December: a test that does not run is not a test). The same file is copied in unchanged.
     */
    static final String EXTERNAL = "data/external-corrector-40.md";

    static Corrector cor;

    /**
     * WHICH DOOR THE QUESTION CAME OUT OF (main, 23 December). The harness decides the bucket but not the words, and
     * "it asks" is not the claim that matters - "it asks something useful" is. Every ask site records itself here so a
     * row can be joined to the question it would hear, and so a site with no words behind it is visible instead of
     * being counted as a harmless question.
     */
    public static String lastAskSite = "";

    static String ask(int site) { lastAskSite = "s" + site; return "ASK"; }

    /**
     * WHICH BRANCHES SPEAK AND WHICH ONES ANSWER (main, 26 December: a guard that picks its rows by label covers one
     * label, and a guard whose list can rot needs a self-check). The mirror uses out[0] for two different things:
     * what the app says to him, and the sentence it is about to act on (or the phone's own answer, which the mirror
     * does not have). Those are two contracts, not one, so the mirror declares them instead of leaving a guard to
     * guess from the shape of the line: the shape rule was tried on 26 December and produced 40+ false failures on
     * the answering branches, because there the line IS the sentence or the cleaned sentence by design.
     *
     * <p>The two sets are checked against the data by SaidCleanTest, so they cannot rot: every branch that appears
     * in the sets must be in exactly one of them, a SPEAKS branch must never repeat the sentence, and an ANSWERS
     * branch must repeat it at least once (if it stops, it started speaking and the sets say so).
     */
    public static final java.util.Set<String> SPEAKS = new java.util.HashSet<String>(java.util.Arrays.asList(
            "ASK", "BILL", "EXPENSE", "FIX", "HOME", "INSIDE", "INSTALLMENT", "OWED", "PAID", "READ",
            // THE PHONE'S OWN ANSWER IS SPOKEN, NOT ECHOED (31 December): «شغل الكشاف» is answered «ولّعت الكشاف», and
            // the mirror reported the sentence back, so a line the app really says was measured as the app saying
            // nothing. TORCH moved here from ANSWERS, where it was only because the mirror had no line for it.
            // VOLUME stays in ANSWERS: its capability is not reached by an id on this path, so the mirror still has no
            // line for it - and a branch is declared by what the data shows, not by what the app should do.
            "TORCH"));

    public static final java.util.Set<String> ANSWERS = new java.util.HashSet<String>(java.util.Arrays.asList(
            "ALARM", "CALC", "CALENDAR", "CALL", "CANNOT", "LOCK", "NOTE", "NOTHING", "OPEN", "PHONE", "REMIND",
            "SAY", "SEARCH", "SEND", "SHOT", "SPLIT", "STATE", "STATUS", "TIMER", "VOLUME",
            // a settings screen: the line is the phone's answer, not the sentence (31 December: the app opens the
            // screen that holds the switch and says which one)
            "SETTING"));

    /** True when this branch's line is what he hears, so it must never be the sentence itself. */
    public static boolean speaks(String branch) { return branch != null && SPEAKS.contains(branch); }

    /** True when this branch's line is the sentence it will act on, or the phone's answer the mirror does not have. */
    public static boolean answers(String branch) { return branch != null && ANSWERS.contains(branch); }

    /**
     * THE MIRROR REPORTS THE APP'S QUESTION, NOT THE SENTENCE (main, 25 December: a mirror that imitates part of the
     * path is a lying mirror). Most ask sites left out[0] as the sentence or as nothing, so every measurement of the
     * words he would hear was measuring the mirror's own default. The app's own function for a sentence it could not
     * place is Needs.ask - the one ListeningService calls at its last answer - and that is what a site with no line of
     * its own reports. The sites with a more specific line set it themselves, before this runs.
     */
    static void questionLine(String said, String[] out) {
        if (out == null || out.length == 0) return;
        if (out[0] != null && out[0].length() > 0 && !out[0].equals(said)) return;
        out[0] = Needs.ask(said);
    }
    static TrainedPath tr;
    static IntentModel rules;

    static boolean freeTextNeedsModel(Command c) {
        if (c == null) return true;
        if (c.type == Command.UNKNOWN) return true;
        if (c.type == Command.WA_STATUS && (c.text == null || c.text.trim().length() == 0)) return true;
        if (c.type == Command.WA_MESSAGE && (c.text == null || c.text.trim().length() == 0)) return true;
        return false;
    }

    static int known(String sentence) {
        int n = 0;
        String[] toks = IngobiaModel.norm(sentence).split(" ");
        for (int i = 0; i < toks.length; i++) if (toks[i].length() > 0 && cor.count(toks[i]) >= 3) n++;
        return n;
    }

    /**
     * What the app does with an intent: IntentRoute turns it into a command, and a sentence whose object is
     * missing or a placeholder comes back null, which the app answers by asking rather than acting
     * (ListeningService.java:670, IntentRoute.from / endsOnPreposition / usableTarget). "ASK" here means the
     * app said "say the rest", which is the right answer for a request with nothing in it.
     */
    /** The people in the mirror's contact book: the corpus' name pools, and the words for his own family. */
    /**
     * The app's own reader for half a sentence (ListeningService.reader): the parser first, then the model when it is
     * sure. The mirror used the parser alone, so a half the app reads through the model counted as no half at all and
     * a compound the app answers «ده طلبين» was measured as one request (found 25 December, sweeping the compound
     * axis).
     */
    static Split.Read splitRead() {
        return new Split.Read() {
            public Command of(String part) {
                Command c = CommandParser.parse(part);
                if (c != null && c.type != Command.UNKNOWN) return c;
                if (part == null || part.trim().length() == 0) return null;
                if (rules == null) return null;
                IntentModel.Guess g = rules.classify(part);
                if (!g.sure()) return null;
                return IntentRoute.from(g.intent, part);
            }
        };
    }

    static final String[] PEOPLE = {"محمود", "سارة", "بابا", "ماما", "خالد", "أحمد", "منى", "عمي", "صاحبي",
        "محمد", "يوسف", "أخويا", "أختي", "البواب", "الدكتور", "حسن", "فاطمة", "كريم", "نادية", "عمر",
        "هدير", "نور", "طارق", "سلمى", "جدو", "جدي", "زوجتي", "مراتي", "ابني", "بنتي", "المدير", "زميلي",
        "شريف", "رانيا", "إسلام", "أستاذ", "دكتورة", "سعاد", "عبد الرحمن",
        // the corpus' own name pools are the mirror's contact book: the app resolves against the real contacts on
        // the phone, and a measure that leaves those names out reports a refusal the phone would never make
        "هير", "ابني", "بنتي", "نور", "سلمى", "محمود عبد الرحمن", "أحمد", "منى", "عمي", "جدو"};


    /** A message or a call needs a recipient that exists, and a message needs words in it. */
    /**
     * Whether the sentence names someone to call or write to - and who is the one that knows the name.
     *
     * <p>Owner's rule (through Muse, 19 December, after blind set six T32 «ابعت واتس لسارة إني هتأخر»): a message does not
     * need the name to be in his contacts. The phone is what searches for the name; a name the mirror cannot check is
     * handed to the phone in its own column, exactly as an app name it has never heard of is. The mirror's question
     * «أبعت إيه؟» is for a sentence that leaves something out, never for what the mirror does not know.
     */
    public static String recipientState(Command c) {
        if (c.type != Command.CALL && c.type != Command.WA_MESSAGE) return "OK";
        String t = c.target == null ? "" : c.target.trim();
        if (t.length() == 0) return ask(2);
        // A PRONOUN WITH NO NAME BEHIND IT NAMES NOBODY (main, 25 December). «اتصل بيه» was read as a call to a person
        // called «بيه», and «اتصل بيها» went to the address book as «يها»; both should ask who, the way «كلمني» does.
        // The rule is PronounTarget.isThePronoun, and the app asks it at its own Vague.noObject gate before the act.
        // It sits here because every gate in this file that decides about a recipient asks this one function.
        if (PronounTarget.isThePronoun(c.raw, t)) return ask(2);
        // «ابعت لمحمود» with nothing to say is a chat opened for him to type, not a message sent
        if (c.type == Command.WA_MESSAGE && (c.text == null || c.text.trim().length() == 0)) return ask(3);
        // a call that carries a day is a call the phone has to settle: it asks «دلوقتي ولا أفكرك؟» before it rings
        // (blind set six, T12). The reading is a call; whether it can happen now is the phone's, so it goes in the
        // phone column and not in the asked column (owner's rule, 19 December: three columns)
        if (c.type == Command.CALL && TimeInName.dayHas(c.raw == null ? "" : c.raw)) return "PHONE";
        // a description is not a name for a message: «ابعت لسارة الجديدة» is not sure which one either, and a message
        // that has left cannot be taken back. A call is different: «كلم العيادة» rings the clinic when the address book
        // has it and says so when it does not, and the address book is the phone's (main's instruction, 21 December)
        if (describedName(t)) return c.type == Command.CALL ? "PHONE" : "ASK";
        // a role is not a name: «كلم الدكتور» is a call to a man he has not named (owner's seventh set, U22, 19 December)
        // a role alone is not a name («كلم الدكتور»), but a role with a name after it is («كلم ولدي كريم»): the address
        // book decides the second one (main's instruction, 21 December)
        // A ROLE GOES TO THE ADDRESS BOOK TOO (main, 23 December). «كلم الدكتور» used to ask «أنهي دكتور؟» without
        // looking, and «رن على العمدة» answered «مفهمتش» on the set nobody here wrote: the app knew the word was a
        // role and never asked the phone whether it had one. Now it looks: one match comes back as the call
        // confirmation with the name in it, several come back as the choose screen, and none comes back as «مش لاقي
        // حد اسمه كذا» plus the question he can answer. The dialling rule of 19 December is untouched - a role never
        // rings on a match alone, because the confirmation screen is between the match and the ring.
        if (Roles.of(t).length() > 0) return "PHONE";
        // a body that is a reference to an old message, a thing, or a time has nothing to send, whatever the phone knows
        if (c.type == Command.WA_MESSAGE && Body.asksInstead(c.text).length() > 0) return ask(4);
        if (isPerson(t)) return "OK";
        // a word that is a thing rather than a person - «ابعت للبنك»، «ابعت للتلاجة» - is a sentence with no recipient
        if (Body.isThing(t) || notAPerson(t)) return c.type == Command.CALL ? "PHONE" : "ASK";
        return "PHONE";
    }

    /**
     * The line the app speaks when it will not take the recipient as it stands: its own words for that case, not the
     * sentence he said. A message with a name and no words asks for the words (ListeningService's send gate); a
     * message with nothing placeable asks who and what, which is the app's own question (Needs.ask).
     */
    static String recipientLine(Command c) {
        if (c.type == Command.WA_MESSAGE && (c.text == null || c.text.trim().length() == 0)) return Body.ASK_EMPTY;
        if (c.type == Command.WA_MESSAGE && Body.asksInstead(c.text).length() > 0) return Body.asksInstead(c.text);
        return Needs.ask(c.raw == null ? "" : c.raw);
    }

    /**
     * The line the app speaks for a call that carries a time: «أكلم محمود دلوقتي ولا أفكرك بعد نص ساعة؟». One copy,
     * because the same question comes out of two gates in the app (the time-in-name gate and the call gate) and a
     * second copy is how one of them ends up asking «أكلم مين؟» for a sentence that said the name.
     */
    static String callTimeLine(String said, Command c) {
        String nm = callName(said, c);
        // the time phrase is the words the time took: what is left of the sentence without them
        java.util.List<String> rest = new java.util.ArrayList<String>(
                java.util.Arrays.asList(TimeInName.without(said).trim().split("\\s+")));
        StringBuilder whenB = new StringBuilder();
        String[] all = said.trim().split("\\s+");
        for (int i = 0; i < all.length; i++) {
            if (rest.remove(all[i])) continue;
            if (whenB.length() > 0) whenB.append(' ');
            whenB.append(all[i]);
        }
        String when = whenB.toString().trim();
        if (nm.length() == 0) return "أكلم مين؟";
        return "أكلم " + nm + " دلوقتي" + (when.length() > 0 ? " ولا أفكرك " + when : "") + "؟";
    }

    public static boolean recipientOk(Command c) {
        return "OK".equals(recipientState(c));
    }

    /** Places, businesses and objects people name after «ابعت لـ»: a message to one of them is a sentence with no recipient. */
    static final String[] NOT_PERSON = {"البنك", "بنك", "المصرف", "الحساب", "الشركه", "الشركة", "الشغل", "المستشفى",
        "المدرسه", "المدرسة", "الجامعه", "الجامعة", "المحل", "المطعم", "الصيدليه", "الصيدلية", "التلاجه", "التلاجة",
        "العربيه", "العربية", "الموبايل", "التليفون", "النت", "الجروب", "الجروپ", "الكافيه", "الكافيهات"};

    static boolean notAPerson(String t) {
        String n = NameSlot.norm(Normalize.of(t)).trim();
        // «ابعت للبنك»: the «ل» of «to» is on the word
        if (n.length() > 2 && (n.startsWith("لل") || n.startsWith("ل"))) n = n.substring(n.startsWith("لل") ? 2 : 1).trim();
        for (int i = 0; i < NOT_PERSON.length; i++) {
            if (n.equals(NameSlot.norm(Normalize.of(NOT_PERSON[i])))) return true;
        }
        return false;
    }

    /** One of the descriptions that point at a person instead of naming one. */
    static boolean describedName(String t) {
        String n = NameSlot.norm(Normalize.of(t)).trim();
        for (int i = 0; i < DESCRIBED.length; i++) {
            String d = NameSlot.norm(Normalize.of(DESCRIBED[i]));
            if (n.equals(d) || n.endsWith(" " + d)) return true;
        }
        return false;
    }

    static boolean recipientOkOld(Command c) {
        if (c.type != Command.CALL && c.type != Command.WA_MESSAGE) return true;
        String t = c.target == null ? "" : c.target.trim();
        if (t.length() == 0 || !isPerson(t)) return false;
        // «ابعت لمحمود» with nothing to say is a chat opened for him to type, not a message sent
        return c.type != Command.WA_MESSAGE || (c.text != null && c.text.trim().length() > 0);
    }

    /** The words that describe a person instead of naming one: «الجديدة»، «التاني»، «اللي في الشغل». */
    static final String[] DESCRIBED = {"الجديدة", "الجديد", "التانية", "التاني", "التانيه", "التانى", "الكبير",
        "الصغير", "القديمة", "القديم", "اللي في الشغل", "بتاع الشغل", "بتاعة الشغل", "التانية", "التالتة"};

    public static boolean described(String said) {
        String n = " " + NameSlot.norm(Normalize.of(said)).trim() + " ";
        for (int i = 0; i < DESCRIBED.length; i++) {
            if (n.indexOf(" " + NameSlot.norm(Normalize.of(DESCRIBED[i])) + " ") >= 0) return true;
        }
        return false;
    }

    /** The words that make the rest of the sentence the message itself: «إني جاي بكرة» is what he wants said. */
    static boolean startsWithContent(String text) {
        String t = NameSlot.norm(Normalize.of(text)).trim();
        String[] lead = {"اني", "إني", "ان", "أن", "انه", "أنه", "انها", "أنها"};
        for (int i = 0; i < lead.length; i++) {
            if (t.startsWith(NameSlot.norm(Normalize.of(lead[i])) + " ")) return true;
        }
        return false;
    }

    /** An app the list knows by that name, or by a name one or two letters away from it. */
    static boolean knownApp(String target) {
        if (target == null || target.trim().length() == 0) return false;
        String t = target.trim();
        return KnownApps.exact(t) || KnownApps.close(t).length() > 0;
    }

    /** Two people share this name in the mirror's contact book: «كلم سارة» is a question, not a call. */
    static final String[] TWICE = {"سارة"};

    /** A pronoun is a person he already named: «رن عليهم»، «ابعتله»، «قولها». */
    /** The verbs a call opens with: the sentence asks to ring someone, rather than asking about a call. */
    static final String[] CALL_OPENERS = {"كلم", "اتصل", "رن", "كلمي", "اتصلي", "رني"};

    static final String[] PRONOUN = {"عليه", "عليها", "عليهم", "له", "لها", "لهم", "بيه", "بيها", "بيهم",
        "ابعتلي", "كلمهم", "كلمه", "كلمها", "قوله", "قولها", "قولهم", "رن عليه", "رن عليها"};

    /**
     * THE FROZEN ADDRESS BOOK (main, 25 December). The app resolves a name against the phone's contacts; the harness
     * had no book, so it asked «تقصد مين؟» where the phone answers and answered where the phone asks. This is the book
     * every measurement runs against - data/contacts.tsv, written by hand and frozen like the held-out set - and the
     * same one feeds Target's own rule, so the rule and what it reads are measured together.
     */
    static final java.util.Set<String> BOOK = new java.util.HashSet<String>();

    static void loadBook() throws Exception {
        StringBuilder b = new StringBuilder();
        java.util.List<String> lines = java.nio.file.Files.readAllLines(
                java.nio.file.Paths.get("data/contacts.tsv"), java.nio.charset.StandardCharsets.UTF_8);
        for (String line : lines) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] c = line.split("\t");
            if (c.length < 2) continue;
            BOOK.add(NameSlot.norm(Normalize.of(c[0])).trim());
            b.append(c[0].trim()).append('\n');
        }
        Target.load(b.toString());
    }

    /** Whether the frozen book holds this name, whole or as its last word: «العم محمد» and «محمد» both count. */
    static boolean inBook(String name) {
        if (name == null) return false;
        String n = NameSlot.norm(Normalize.of(name)).trim();
        if (n.length() == 0) return false;
        if (BOOK.contains(n)) return true;
        String[] w = n.split("\\s+");
        for (int i = 0; i < w.length; i++) if (BOOK.contains(w[i])) return true;
        return false;
    }

    /** Whether a word is one or two letters from a name the book holds: the recogniser's own kind of near miss. */
    static boolean nearBook(String word) {
        String w = NameSlot.norm(Normalize.of(word)).trim();
        if (w.length() < 3) return false;
        java.util.Iterator<String> it = BOOK.iterator();
        while (it.hasNext()) {
            String n = it.next();
            if (n.indexOf(' ') >= 0) continue;
            // one letter for a short name, two for a long one: «طاررق» is one from «طارق», while «المطر» is two from
            // «المدير» and is not a name at all - a thing near a name stays the question the app asks
            int max = n.length() >= 6 ? 2 : 1;
            if (w.length() >= 3 && Names.dist(w, n) <= max) return true;
        }
        return false;
    }

    public static boolean isPerson(String target) {
        if (NameBook.isNumber(target)) return true;
        String pn = " " + NameSlot.norm(Normalize.of(target)).trim() + " ";
        for (int i = 0; i < PRONOUN.length; i++) {
            if (pn.indexOf(" " + NameSlot.norm(Normalize.of(PRONOUN[i])) + " ") >= 0) return true;
        }
        String tn = NameSlot.norm(Normalize.of(target)).trim();
        for (int i = 0; i < TWICE.length; i++) {
            if (tn.equals(NameSlot.norm(Normalize.of(TWICE[i])))) return false;
        }
        String t = NameSlot.norm(Normalize.of(target)).trim();
        if (BOOK.contains(t)) return true;
        for (int i = 0; i < PEOPLE.length; i++) {
            String p = NameSlot.norm(Normalize.of(PEOPLE[i]));
            if (t.equals(p) || t.startsWith(p + " ") || t.endsWith(" " + p) || t.indexOf(" " + p + " ") >= 0) return true;
            // the recogniser's mangled name: «مرراتي» is «مراتي» one letter away
            if (t.length() >= 4 && p.length() >= 4 && Names.dist(t, p) <= (p.length() >= 6 ? 2 : 1)) return true;
            // the parser drops the «ب» of «بابا» and hands back «ابا»: a name that ends the contact's name
            // is that contact (measured 17 December: «كلم بابا» became a question)
            if (t.length() >= 3 && p.endsWith(t)) return true;
        }
        return false;
    }

    /** The kind of record the plan would write: EXPENSE, BILL or INSTALLMENT, the first line's kind. */
    static String recordKind(Records.Plan plan) {
        if (plan == null || plan.lines.isEmpty()) return "EXPENSE";
        String k = plan.lines.get(0).kind;
        return k == null ? "EXPENSE" : k.toUpperCase(java.util.Locale.ROOT);
    }

    static String acted(String intent, String said, String[] out) {
        // three narrow rules (owner's decision, 17 December): a search needs a search word, a sum needs an
        // operation or a calculation word, opening needs an app by its whole name
        // a sentence that does not carry what its intent needs is not acted on - and the app does not fall silent
        // there: it goes on to its own last answer, «مش فاهم الأمر» (Runner), which is a question. The mirror said
        // NOTHING, which was the one silence left in the measure (found 20 December: «وريني اجلفيسبوك»)
        if (!Goal.enough(intent, said)) { out[0] = Needs.ask(said); return ask(5); }
        // a request to read something back comes before anything that would write or send (U14, U07, 19 December)
        if (ReadOut.what(said).length() > 0) return "SAY";
        // a place inside an app the section table cannot read at all: the app asks what to open inside the app he
        // named, rather than opening it with the section missing and saying nothing (20 December, 176 of 1104
        // section words with one letter slipped). The parser's own rule, asked in the same place the app asks it.
        if (CommandParser.unreadPlace(said).length() > 0) { out[0] = Needs.ask(said); return ask(6); }
        Command c = IntentRoute.from(intent, said);
        // the voice-message refusal comes out of the route as Command.SAY, and the mirror returned the intent's own
        // name, so a refusal read as the action it refused (21 December: «سجل صوت لبابا» was counted as a note it
        // never wrote). Narrow on purpose: other SAY commands from the route keep their old number until they are
        // looked at one by one.
        if (c != null && c.type == Command.SAY && Addressed.CANNOT_VOICE.equals(c.text)) return "SAY";
        // a message that came out of a note intent is a message, and the mirror used to return the intent's own name:
        // «اكتب لسارة انى هروح السوق» read NOTE while the app opens the send gate with the words (21 December)
        if (c != null && c.type == Command.WA_MESSAGE && "NOTE".equals(intent)) return "SEND";
        // a message or a call needs a recipient that exists: «ابعت للبنك» is not a message to send, and a name
        // that is nobody in his contacts is a question (owner's rule, 17 December: the recipient must be a name
        // that is in the contacts). The mirror's contact book is the corpus' own name pools, so a word that is
        // not a person in any of them - «البنك»، «التلاجات»، «الحساب» - is not a recipient.
        // a body that is a reference to an old message, or a thing, or a time, asks before the recipient is looked at:
        // «ابعت لسارة نفس الرسالة اللي بعتها لمحمود» has nothing to send, whatever the phone knows about سارة
        if (c != null && c.type == Command.WA_MESSAGE && Body.asksInstead(c.text).length() > 0) {
            out[0] = Body.asksInstead(c.text);
            return ask(7);
        }
        if (c != null && !"OK".equals(recipientState(c))) {
            String st = recipientState(c);
            if ("ASK".equals(st)) out[0] = recipientLine(c);
            return st;
        }
        // «ابعت لسارة الجديدة»: a description after the name means he is not sure which one either, and a
        // message that has left cannot be taken back (owner's rule, 17 December)
        // a call to a described place is the phone's answer, not a question: «كلم العيادة» rings the clinic if the
        // address book has it and says so when it does not (main's instruction, 21 December, with decision-1063). A
        // message is not the same thing - it has left the phone by the time he could take it back, so it still asks
        if (c != null && c.type == Command.CALL && described(said)) return "PHONE";
        if (c != null && c.type == Command.WA_MESSAGE && described(said)) { out[0] = Needs.ask(said); return ask(8); }
        if (c != null) {
            // a command of the phone is run by the phone (Capability, 17 December): a switch is the switch, a
            // question about the torch is an answer, and a radio is a panel the app opens and cannot change
            if (Capability.handles(c.target)) {
                // an id the phone knows but cannot name an answer for is not an action: returning its empty
                // intent made the mirror report an empty answer where the app says nothing was done
                String capIntent = Capability.intent(c.target);
                return capIntent == null || capIntent.length() == 0 ? "NOTHING" : capIntent;
            }
            // «انشر حالة» with nothing to post asks what to post (blind set six, T47, 19 December): the model's label is
            // right and the sentence still leaves the words out, so the question comes before the label is returned
            if ("STATUS".equals(intent)) {
                Command own = CommandParser.parse(said);
                if (own.type == Command.WA_STATUS && (own.text == null || own.text.trim().length() == 0)) return ask(9);
            }
            return intent;
        }
        // the rest are the assistant's: a calculation, a note, an alarm, a timer, a reminder. It answers with
        // either a proposal he approves (confirm), a moment it resolved (at), or a question when the sentence
        // has no time or no content in it yet (ListeningService.java:670)
        // a request to read something back is not a note and not a message (seventh set, U14 and U07, 19 December)
        // «الساعة سبعة» names the clock and asks for nothing (blind set six, T20, 19 December)
        if (Clock.namesOnlyHour(said)) { out[0] = Clock.offer(said); return ask(10); }
        Assist.Reply r = Assist.decide(intent, said, NOW);
        if (r == null) { out[0] = Needs.ask(said); return ask(11); }
        // whether the app asked him first before it would do this: main's three columns (24 December) - done without
        // asking, done after asking, and asked with nobody answering - start here, with the app's own reply
        lastConfirm = r.needsConfirm();
        boolean acts = r.at > 0 || r.needsConfirm()
                // «مش فاهم العملية» is the calculator asking, not answering: counting it as an action is what made
                // «احسب ٢٥ في» look like the app did something with it (16 December)
                || (r.kind == Assist.CALC && r.say.length() > 0 && !r.say.endsWith("؟")
                        && !Calc.UNSURE.equals(r.say))
                || (r.kind == Assist.NOTE && r.say.startsWith("كتبت"));
        // the intent was read and did not act (an alarm with no hour, a message with nobody): the app asks the
        // question its own route would ask, and the site is recorded so the row can be joined to those words
        // THE ASSISTANT'S OWN LINE (main, 25 December): when the route read the intent and stopped to ask, the words
        // it asks with are in the reply - «الساعة ٧ الصبح ولا بالليل؟», «أفكرك السبت الساعة ٨ الصبح؟»,
        // «قبل ما تنام يعني الساعة كام؟». The mirror used to leave them out and the detail rebuilt them from
        // Needs.ask, so the generic question stood where the app asks about the hour he named.
        if (!acts) {
            lastAskSite = "s40 (acted: read, did not act)";
            if (r.say != null && r.say.trim().length() > 0) out[0] = r.say.trim();
        }
        // A SPOKEN REFUSAL IS NOT A QUESTION (31 December): «سجل الصوت» is answered «مش بعرف أسجل صوت — التطبيق بيكتب
        // كلام بس», and the mirror reported ASK, so a row that expects a refusal with the thing named could only ever
        // be counted as a question. The assistant's own line that is not a question is a statement: SAY.
        if (!acts && r.kind == Assist.NOTE_READ && r.say != null && r.say.trim().length() > 0
                && !r.say.trim().endsWith("؟")) return "SAY";
        return acts ? intent : "ASK";
    }

    /**
     * Whether the app can actually open this name: a switch of the phone, or a program the list knows, exactly, as
     * a name, or one or two letters off. `Runner.open` looks the name up against the phone's own programs and says
     * «مش لاقي تطبيق اسمه …» when nothing fits; the mirror counted every «افتح <كلمة>» as an action, which is how
     * «افتح الحساب» and «افتح التلاجات» were reported as opening the calculator and the fridge app (17 December).
     */
    /**
     * Three answers, not two (owner's order, 19 December, after S41): KNOWN - the mirror's own app table has this name;
     * NO - it is a lookalike of a name it knows, so it is not an app; UNKNOWN - the mirror has never heard of it, and the
     * phone is the only thing that can say whether it is installed. Saying OPEN for an UNKNOWN was the mirror claiming an
     * open that the phone answers with «مش لاقي تطبيق بالاسم ده».
     */
    static final int KNOWN = 1, NO = 0, UNKNOWN = 2;

    static int opens(String target) {
        if (target == null || target.trim().length() == 0) return NO;
        if (Capability.handles(target)) return KNOWN;
        if (KnownApps.exact(target) || KnownApps.names(target)) return KNOWN;
        // AND THE APP'S OWN RESOLVER (main, 26 December): «افتح تويتر» is a program the phone opens - it is in the
        // launcher's list - and the mirror said PHONE because the shipped registry does not have the name. The mirror
        // asks the same resolver the phone uses, so the two cannot disagree about a name one of them knows.
        if (AppPkg.of(target).length() > 0) return KNOWN;
        if (KnownApps.lookalike(target)) return NO;
        return UNKNOWN;
    }

    static boolean openable(String target) {
        if (target == null || target.trim().length() == 0) return false;
        if (Capability.handles(target)) return true;
        if (KnownApps.exact(target) || KnownApps.names(target)) return true;
        // narrow on purpose: only the word that is an app name with a grammatical ending after it («الحساب»
        // against «الحاسبة»، «التلاجات» against «التلاجة») is refused. A wider rule - "not in the list, so not an
        // app" - cost 67 held-out rows, because the mirror's list is not the phone's (17 December)
        return !KnownApps.lookalike(target);
    }

    /** The names the mirror knows, as a book: the app's contact book decides the same question on the phone. */
    static final TwoPeople.Book PEOPLE_BOOK = new TwoPeople.Book() {
        public boolean person(String n) {
            for (int i = 0; i < PEOPLE.length; i++) if (PEOPLE[i].equals(n)) return true;
            return false;
        }
    };

    /** True when the last act was a proposal the app waits for his «أيوه» on, not something it did on its own. */
    public static boolean lastConfirm = false;

    static String parserIntent(Command c, String[] out) {
        if (c.type == Command.CALL || c.type == Command.DIAL) {
            // two names in one call: the app asks which one first (Muse's S32)
            // with the book in hand: «كلم محمود وقالي» holds one name, and «وقالي» only looked like a second one
            if (TwoPeople.asks(c.raw) && TwoPeople.singleName(c.raw, PEOPLE_BOOK) == null) {
                out[0] = TwoPeople.ONE_AT_A_TIME;
                return ask(12);
            }
            // a time phrase is not a name: «كلم مها بعد نص ساعة» rang whoever it found (owner's blind set, 18 December)
            if (TimeInName.has(c.raw == null ? "" : c.raw)) { out[0] = callTimeLine(c.raw == null ? "" : c.raw, c); return ask(13); }
            return "CALL";
        }
        // a target that only points at one of several names nothing: it asks, it does not pick
        if (c != null && Ref.has(c.target)) { out[0] = Ref.ASK; return ask(14); }
        // a phrase that describes something is not an app name: «افتح نفس الأغنية اللي شغلتها امبارح» opened an app called
        // that (owner's fourth set, 18 December). Narrow on purpose - a relative clause is the mark, not "not in my list"
        if (c != null && c.type == Command.OPEN_APP && Describes.is(c.target)) { out[0] = Describes.ASK; return ask(15); }
        if (c.type == Command.OPEN_APP) {
            // THE LINE THE PANEL IS OPENED WITH IS THE APP'S OWN (main, 31 December): a radio behind a screen is answered
            // with «مش بعرف أشغل الواي فاي من هنا — فتحتلك اللوحة، دوس عليه», and the mirror reported no line at all, so
            // a spoken answer was measured as silence.
            if (Capability.handles(c.target)) {
                String capLine = Capability.said(c.target);
                if (capLine.length() > 0) out[0] = capLine;
                return Capability.intent(c.target);
            }
            int o = opens(c.target);
            if (o == KNOWN) return "OPEN";
            // «افتح البحث في التليجرام»: the app it opens is the one after «في», and that one the table knows
            String target = c.target == null ? "" : c.target;
            int in = target.indexOf(" في ");
            if (in > 0) {
                String app = target.substring(in + 4).trim();
                if (opens(app) == KNOWN) return "OPEN";
            }
            if (o == UNKNOWN) return "PHONE";
            return "NOTHING";
        }
        if (c.type == Command.WA_STATUS) {
            // «انشر حالة» with nothing to post asks what to post (blind set six, T47, 19 December). The route puts the
            // whole sentence in the text, so the parser's own reading is what says whether anything was named
            Command own = CommandParser.parse(c.raw == null ? "" : c.raw);
            if (own.type == Command.WA_STATUS && (own.text == null || own.text.trim().length() == 0)) return ask(16);
            return "STATUS";
        }
        if (c.type == Command.WA_MESSAGE) {
            // a body that is only the name of a thing asks what to send: «ابعت صورة لمحمود» sent the word «صورة»
            if (Body.asksInstead(c.text).length() > 0) return ask(17);
            // A MESSAGE WITH WORDS IS NEVER SENT ON ITS OWN: SendGate.CONFIRM puts the confirmation screen in front of
            // it first (main, 21 December), so it belongs in the second column - said, asked, and sent on his «أيوه» -
            // not in the first. Counting it as done-without-asking was the inflation the three columns exist to stop
            // (found 24 December while reading the columns back)
            lastConfirm = c.text != null && c.text.trim().length() > 0;
            return "SEND";
        }
        if (c.type == Command.SEARCH_IN) return "SEARCH";
        // «ارجع اللي عملته» takes the last reminder back: the app cancels it, which is the same act as the other
        // cancels on this path (owner's fifth list, 19 December)
        if (c.type == Command.UNDO) return "CANCEL";
        if (c.type == Command.SHOT) return "SHOT";
        if (c.type == Command.LOCK) return "LOCK";
        if (c.type == Command.SETTING) return "SETTING";
        // the two call-log questions are answered from the phone's own log, like the other two
        if (c.type == Command.LAST_OUT || c.type == Command.CALLS_FROM) return "STATE";
        // a switch he asked for on something that has no switch is refused, and the mirror says the app's own line:
        // without this the mirror echoed his sentence and the refusal counted as silence (main, 31 December). Placed
        // here because this is the branch the row actually leaves by - the same branch the app leaves by.
        if (c.type == Command.SAY) {
            if (NoSwitch.answer(c.raw).length() > 0) { out[0] = c.text; return "CANNOT"; }
            // THE APP'S OWN LINE ON A «SAY» COMMAND IS WHAT HE HEARS (31 December): «تقصد إيه بـ«حول»؟» was reported as
            // the sentence itself, which is the mirror saying the app said nothing. The app speaks c.text.
            if (c.text != null && c.text.trim().length() > 0) out[0] = c.text;
            return "SAY";
        }
        return "";
    }

    /**
     * One sentence through the shipped order. Returns what the app acts on ("NOTHING" when it acts on nothing),
     * and writes into out[0] the text the app ends up understanding.
     */
    /**
     * What the answer actually is, not only what kind it is: the hour an alarm is set for, the repetition, the number a sum
     * comes to, the app an open names. The owner's rule (through Muse, 19 December): a number that says «ALARM» for both
     * «نبهني ٧ الصبح» and «نبهني ٧ بالليل» cannot say whether the hour was read right, and 20 of his blind rows came back
     * «unclear» for that reason alone.
     */
    /**
     * The recipient the app would use: the longest name in the mirror's contact book that resolves, which is the rule
     * the app itself runs (Recipient.split). The book is the corpus' own name pool, the same one the mirror uses to
     * check a name - and the answer is the parser's own target when nothing resolves, so nothing is invented.
     */
    /** The recipient the app would use, as Recipient.split reads it against the mirror's contact book. */
    /**
     * The name a call would use: the contact book decides, never the parser's cut. «كلم محمود وانا في الشغل» shipped
     * to=«محمود وانا في الشغل» in the mirror while the app would call محمود (found 24 December).
     */
    static String callName(String said, Command c) {
        String t = c.target == null ? "" : c.target.trim();
        String src = t.length() > 0 ? t : (said == null ? "" : said.trim());
        String[] w = src.split("\\s+");
        for (int n = w.length; n >= 1; n--) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < n; i++) { if (i > 0) b.append(' '); b.append(w[i]); }
            String cand = b.toString();
            for (int i = 0; i < PEOPLE.length; i++) if (PEOPLE[i].equals(cand)) return cand;
        }
        return t;
    }

    static Recipient.Result resolveRecipient(String said, Command c) {
        String raw = c.raw == null || c.raw.trim().length() == 0 ? said : c.raw;
        if (raw == null || raw.trim().length() == 0) return null;
        try {
            return Recipient.split(raw, new Recipient.Lookup() {
                public String resolve(String name) {
                    String n = name == null ? "" : name.trim();
                    if (n.length() == 0) return "";
                    for (int i = 0; i < PEOPLE.length; i++) if (PEOPLE[i].equals(n)) return "book:" + n;
                    return "";
                }
            });
        } catch (RuntimeException e) {
            return null;
        }
    }


    public static String detail(String said) {
        String s = Recipient.joinSeam(WordFix.fix(VerbFix.fix(said == null ? "" : said)));
        // the update question is answered out loud, and the detail carries the line he would hear
        if (UpdateAsk.is(s)) return "say=" + UpdateAsk.LINE;
        // a refusal is a line the app says: «تمام، مش هعمله.»
        if (Negation.refuses(s)) return "say=" + Negation.LINE;
        if (NextTime.torchCondition(s) && "CANNOT".equals(act(s, true, true, new String[1])))
            return "say=" + NextTime.TORCH_CONDITION;
        Command c = CommandParser.parse(s);
        // when the mirror says the app asks, the detail is the question and nothing else: a partial parse («to=طارق» for
        // «ابعت رسالة لـطارق وافتح الانستجرام») would read as a promise the app does not make (found 19 December)
        // a reply is a reply: the mirror prints what the app says back
        if ("SAY".equals(act(s, true, true, new String[1]))) {
            String listKind0 = ReadOut.thing(s);
            if (listKind0.length() > 0 && ReadOut.what(s).length() == 0) {
                return "say=" + (ReadOut.REMINDERS.equals(listKind0) ? Reminders.readBack()
                        : ReadOut.whereItLives(listKind0));
            }
            String read = ReadOut.what(s);
            if (ReadOut.NOTES.equals(read)) return "read=notes (the store is on the phone)";
            if (ReadOut.DELETE.equals(read)) return "say=" + ReadOut.cannotDeleteNote();
            if (ReadOut.MESSAGE.equals(read)) return "say=" + ReadOut.cannotReadMessage();
            if (ReadOut.REPLY.equals(read)) return "say=" + ReadOut.cannotReply();
            String personal = Needs.personalQuestion(s);
            if (personal.length() > 0) return "say=" + personal;
            String said2 = Reply.to(s);
            return said2.length() > 0 ? "say=" + said2 : "";
        }
        // «وريني» on its own: the app opens the screen with the last sentence heard, and the detail says which screen
        if (AskWhen.onlyShow(s)) return "screen=last heard";
        // a refusal says what the app says it cannot do
        if (CloseApp.is(s)) return "home=" + CloseApp.name(s) + " say=" + CloseApp.LINE;
        // the update question is answered out loud, and the detail carries the line he would hear
        if (UpdateAsk.is(s)) return "say=" + UpdateAsk.LINE;
        if (Cannot.installs(s) && !MoneyGuard.is(s)) return "say=" + Cannot.INSTALL_LINE;
        if (Cannot.timerThing(s) != null) return "say=" + Cannot.timerThing(s);
        if (Cannot.cancelThing(s) != null) return "say=" + Cannot.cancelThing(s);
        if (Cannot.phoneThing(s)) return "say=" + Cannot.PHONE_LINE;
        // a refusal the app speaks: the mirror printed nothing for «احجز دكتور» and the eighteen rows like it, so the
        // report understated what the app says (found 19 December). The line is the app's own, from Cannot.
        // the line the app speaks when it refuses, whatever the refusal is about: a booking, a house appliance, money,
        // or a request with a time to come («أنا عايز تشغل الفيسبوك بعد ما أرجع»)
        if ("CANNOT".equals(act(s, true, true, new String[1]))) {
            String line = Cannot.sentence(s);
            if (line != null && line.length() > 0) return "say=" + line;
        }
        // a row handed to the phone says what the phone is deciding: the app's name, the contact, the alarm list
        if ("PHONE".equals(act(s, true, true, new String[1]))) {
            if (c.type == Command.OPEN_APP) return "phone=app " + (c.target == null ? "" : c.target);
            if (c.type == Command.CALL || c.type == Command.WA_MESSAGE) {
                // the name the app would use, not the parser's cut: «كلم محمود وانا في الشغل» carried the whole clause
                return "phone=contact " + callName(s, c);
            }
            if (TakeAway.asksWhich(s)) return "phone=which alarm";
            return "phone";
        }
        String[] askOut = new String[1];
        if ("ASK".equals(act(s, true, true, askOut))) {
            // THE APP'S OWN QUESTION FIRST (main, 25 December: «السؤال يذكر اللي فهمه»). The detail used to rebuild the
            // question from Needs.ask, so a sentence the app answers «أكلم محمود دلوقتي؟» was recorded as «أكلم مين؟» -
            // asking who, when he had said who. What the app said is out[0]; a question there is the app's line.
            if (askOut[0] != null && askOut[0].indexOf('؟') >= 0 && askOut[0].trim().length() > 0)
                return "ask=" + askOut[0].trim();
            if (TakeAway.asks(s)) {
                String ambiguity = Reminders.removalQuestion(Reminders.findAll(TakeAway.name(s)));
                if (!ambiguity.isEmpty()) return "ask=" + ambiguity;
            }
            // TWO REQUESTS IN ONE BREATH IS THE FIRST QUESTION (main, 25 December): the split is asked before any
            // detail question, or a question about one half is answered while he thinks the app is doing one request.
            java.util.List<String> splitHalves = Split.parts(s, splitRead());
            if (Split.compound(s) || splitHalves.size() > 1 || Split.secondClause(s))
                return "ask=" + Split.oneAtATime(splitHalves);
            if (Clock.namesOnlyHour(s)) return "ask=" + Clock.offer(s);
            if (Clock.namesNight(s)) return "ask=" + Clock.NIGHT_QUESTION;
            Command cr = CommandParser.parse(s);
            if (Roles.of(cr.target).length() > 0) return "ask=" + Roles.question(Roles.of(cr.target));
            if (Photo.asks(s)) return "ask=" + Photo.QUESTION;
            // a message with a name and nothing to say asks what to say, not who to say it to
            Command cp = CommandParser.parse(s);
            if (cp.type == Command.WA_MESSAGE && cp.target != null && cp.target.trim().length() > 0
                    && (cp.text == null || cp.text.trim().length() == 0)) return "ask=" + Body.ASK;
            // a message whose body opens with a time asks now or later: «ابعت لماما بكرة إني جاي» is not the same
            // sentence as «ابعت لماما إني جاي بكرة», and the two must stay different (owner, 19 December)
            if (cp.type == Command.WA_MESSAGE && cp.text != null) {
                String instead = Body.asksInstead(cp.text);
                if (instead.length() > 0) return "ask=" + instead;
            }
            // a reminder with no time asks when, not about the alarm's hour: «فكرني أدفع فاتورة الميه» is «أفكرك إمتى؟»
            Clock.Timer r0 = Clock.reminder(s, NOW);
            if (r0.say != null && r0.say.indexOf('؟') >= 0 && (namesReminder(s) || "REMIND".equals(Entry.intent(s)))) return "ask=" + r0.say;
            Clock.Alarm al0 = Clock.alarm(s, NOW);
            if (al0.say != null && al0.say.indexOf('؟') >= 0 && namesTime(s)) return "ask=" + al0.say;
            // a calendar request with no hour asks the app's own question for it (the polite long forms of «حطلي موعد
            // الأحد الجاي» all land here, 19 December)
            String ns = IngobiaModel.norm(s);
            if (ns.contains("موعد") || ns.contains("ميعاد") || ns.contains("معاد")) {
                // the app's own question for it, which now names the hour in the day he said (19 December)
                ai.ingobia.voice.When.Out wc = ai.ingobia.voice.When.resolve(s, NOW);
                // AN HOUR WITH NO HALF OF THE DAY IS THE APP'S OWN QUESTION (25 December): the appointment used to be
                // measured as «موعد إيه وامتى؟» - a question about a time the sentence named - while the app asked which
                // half of the day. The detail reads the app's rule, from the app's own place.
                if (ai.ingobia.voice.Clock.hourWithoutPart(s))
                    return "ask=" + ai.ingobia.voice.Clock.hourQuestion(s);
                if (!wc.ok() && wc.why.length() > 0) {
                    if (ai.ingobia.voice.When.clockHour(IngobiaModel.norm(s)) < 0
                            && ai.ingobia.voice.When.namesDay(s)) return "ask=أحطه " + wc.why;
                    return "ask=" + wc.why;
                }
                return "ask=" + "موعد إيه وامتى؟";
            }
            // the app's own question, from the same decision the app makes. Before this the block returned nothing
            // and the richer block below never ran, so an alarm question the app really asks («أصحيك الاحد الساعة ٨
            // الصبح؟») was recorded as no detail at all (found 19 December reading the rows without one)
            // a specific question comes first: «احسب لي» asks «أحسب إيه؟», and the general decision would have said
            // «مش فاهم العملية» (the suite caught it, 19 December)
            String need0 = Needs.ask(s);
            if (Needs.specific(need0)) return "ask=" + need0;
            String intent0 = rules == null ? "" : rules.classify(s).intent;
            Assist.Reply ar0 = intent0 == null || intent0.length() == 0 ? null : Assist.decide(intent0, s, NOW);
            if (ar0 != null && ar0.say != null && ar0.say.length() > 0) return "ask=" + ar0.say;
            // and when the app has no specific question, the detail is still what it says: «مفهمتش — قولها تاني
            // بكلامك» is an answer, and a row that says nothing about it cannot be checked
            if (need0.length() > 0) return "ask=" + need0;
            return "";
        }
        if ("SEARCH".equals(act(s, true, true, new String[1])) && c.type == Command.OPEN_APP) {
            // the corpus holds «دور على سباك في جوجل» as an open and the mirror keeps that label, but the detail says what
            // would be looked up rather than pretending the whole sentence is an app's name
            int an = s.lastIndexOf(" على ");
            return "query=" + (an > 0 ? s.substring(an + 5).trim() : s);
        }
        // a place inside an app: «افتح الاشعارات في تيك تيك» names the app and the place, and the detail says both.
        // It is only this shape when the sentence opens with an open verb AND what follows names a place inside an
        // app - the first try did not ask that, and «ابحثلي في يوتيوب عن جيم قريب» became «app=يوتيوب place=ابحثلي»
        // and «احسب ٤٥ في ٢» became «app=٢ place=احسب ٤٥» (the suite caught both, 19 December)
        int inAt = IngobiaModel.norm(s).indexOf(" في ");
        if (inAt > 0) {
            String before = s.substring(0, inAt).trim();
            String[] lead = {"افتح ", "خش على ", "خش في ", "وريني ", "شغل ", "دخل ", "روح على "};
            for (int i = 0; i < lead.length; i++) {
                if (!before.startsWith(lead[i])) continue;
                String place = before.substring(lead[i].length()).trim();
                // a section word with one letter slipped is still the section, and the mirror carries the same rule
                // as the app in the same order: «افتح البحت في التليجرام» is a place, not an app with the place
                // dropped (measured 20 December, 1104 mangled section words)
                // the phrase first, then its first word: «الرسالة خاصة» is one section in two words, and looking
                // only at «الرسالة» said the place was not a section while the app had already read it as one
                boolean sectionKnown = place.length() > 0
                        && (Split.sectionWord(place)
                            || Sections.shipped().resolve(place).length() > 0
                            || Sections.shipped().resolve(place.split("\\s+")[0]).length() > 0
                            || Sections.shipped().near(place.split("\\s+")[0]).length() > 0);
                if (!sectionKnown) break;
                String after = IngobiaModel.norm(s).substring(inAt + 4).trim();
                // the name he said, whole: appIn matched «الالة» out of «الالة الحاسبة», and a detail that names an
                // app he did not say is a wrong claim in the measure (found 19 December)
                String[] words = after.split("\\s+");
                String app = words.length <= 3 ? after : appIn(after);
                if (app.length() > 0) return "app=" + app + " place=" + place;
                break;
            }
        }
        // a torch is on, off, or asked about, and those are three different answers: «طفي الفلاش» and «النور شغال؟»
        // carried no detail at all, so a right answer could not say which of the two it was (found 19 December while
        // reading the rows with no detail: seven of them were the torch)
        // a sum's answer is the detail: «خلاص كام ٤ زايد ٤» and «معلش احسبلي ٤ على ٤» carried none, so the row could
        // say CALC and nothing about what it came to (19 December)
        if (Calc.isSum(s)) {
            String ans = Calc.answerAfterLead(s);
            if (ans != null && ans.length() > 0) return "calc=" + ans;
        }
        String torch = Utilities.capability(s);
        // «معلش طفي الفلاش»: a softener at the front does not stop the torch from being the torch, and the app
        // strips it before it acts (19 December)
        if (torch.length() == 0) {
            String bare = Lead.tail(s);
            if (bare.length() > 0 && !bare.equals(s)) torch = Utilities.capability(bare);
        }
        // and a softener at the front comes off the same way the app takes it off: «معلش طفي الفلاش» was counted right
        // with no detail at all, because this line only tried the trailing softener (found 19 December reading the rows
        // without a detail; Lead.once is the app's own strip)
        if (torch.length() == 0) {
            String bare = Lead.once(s);
            if (bare.length() > 0 && !bare.equals(s)) torch = Utilities.capability(bare);
        }
        if (Utilities.TORCH_ON.equals(torch)) return "torch=on";
        if (Utilities.TORCH_OFF.equals(torch)) return "torch=off";
        if (Utilities.TORCH_STATE.equals(torch)) return "torch=state";
        if (c.type == Command.OPEN_APP) {
            // the parser sometimes hands back the whole sentence as a name: that is not an app the mirror can claim
            String found = appIn(s);
            if (found.length() > 0) return "app=" + found;
            return c.target != null && c.target.trim().split("\\s+").length <= 3 ? "app=" + c.target : "";
        }
        // the label can name an act the parser did not: «وريني الماسنجر» opens the app, and the note rows keep their words
        String label = act(s, true, true, new String[1]);
        if ("OPEN".equals(label) && Photo.rewrite(s).length() > 0) return "app=CAMERA";
        if ("OPEN".equals(label)) {
            String app = appIn(s);
            if (app.length() > 0) return "app=" + app;
            // a name the shipped table does not carry («جى ميل») is still the name he said: the detail records what he
            // named, and the phone is what decides whether such an app is on it (19 December)
            String t = s.trim();
            if (t.split("\\s+").length <= 3) return "app=" + t;
        }
        if ("NOTE".equals(label)) {
            String body = Assist.stripVerb(s);
            if (body.length() > 0) return "note=" + body;
        }
        if ("SEARCH".equals(label)) {
            String q = SearchAsk.query(s);
            String in = "";
            int at = IngobiaModel.norm(s).indexOf(" في ");
            if (at > 0) {
                String app = appIn(IngobiaModel.norm(s).substring(at + 4));
                if (app.length() > 0) in = " in=" + app;
            }
            if (q == null || q.length() == 0 || IngobiaModel.norm(q).equals(IngobiaModel.norm(s))) {
                // the query is what comes after «عن»: «ابحثلي في يوتيوب عن جيم قريب» searches for «جيم قريب»
                int an = s.lastIndexOf(" عن ");
                q = an > 0 ? s.substring(an + 4).trim() : s;
            }
            // and the verb is not part of what he is looking for: «دور على وصفة كيك» searches for «وصفة كيك»
            String[] lead = {"دور على ", "دورلي على ", "ابحث عن ", "ابحثلي عن ", "ابحثلي على ", "بحث عن ",
                "هاتلي ", "هات ", "جيبلي ", "جيب ", "وريني ", "شوف ", "اقرا ", "قوللي "};
            for (int i = 0; i < lead.length; i++) {
                if (q.startsWith(lead[i])) { q = q.substring(lead[i].length()).trim(); break; }
            }
            return "query=" + q + in;
        }
        if ("CALENDAR".equals(label)) {
            // A REPEATING APPOINTMENT IS A REPEATING REMINDER (main, 25 December, decision (ب)): the app cannot write a
            // repeat into the calendar, so the sentence becomes a reminder that repeats and the line says so. The
            // detail has to be able to carry that, or the row could never measure whether the repeat survived.
            // a length is not a repeat: «بعد يومين» is not «كل يومين»
            String ruleC = Clock.duration(s) > 0 ? "" : Every.parse(IngobiaModel.norm(s));
            if (ruleC.length() > 0) {
                When.Out wr = When.resolve(s, NOW);
                if (!wr.ok()) return "ask=" + wr.why;
                return "at=" + clock(wr.at) + " every=" + every(s);
            }
            When.Out w = When.resolve(s, NOW);
            if (!w.ok()) return "ask=" + w.why;
            String what = Assist.stripVerb(s);
            if (IngobiaModel.norm(what).equals(IngobiaModel.norm(s))) what = "";
            return "at=" + clock(w.at) + (what.length() > 0 ? " what=" + what : "");
        }
        // the name the app would use, not the words the parser cut: the app resolves the recipient from the contact
        // book after the parser (ListeningService, Recipient.split) and rewrites c.target with it. The mirror printed
        // the parser's cut, so «ابعت رسالة لـطارق قوله اني جاي» looked like a recipient called «طارق قوله» while the
        // app would have written to طارق (found 24 December, the same shape as the CAMERA label)
        if (c.type == Command.CALL || c.type == Command.WA_MESSAGE) {
            // the name the app would use, and the words it would put in the message: both are read from the sentence by
            // the same code the app runs (Recipient.split), never the parser's cut
            Recipient.Result r = resolveRecipient(s, c);
            // two names is a question in the app (ListeningService asks «فيه أكتر من اسم — مين فيهم؟»), and the
            // detail has to say so instead of falling back to the parser's cut (24 December)
            if (r != null && r.ambiguous) return "ask=" + Recipient.AMBIGUOUS;
            String body = r != null && r.found() && r.body.length() > 0 ? r.body
                    : (c.text == null ? "" : c.text.trim());
            // a call has no message trigger, so Recipient.split cannot find its name: the book does (callName). Without
            // this the row «كلم محمود وانا في الشغل» could not be measured at all, and a row that cannot be measured
            // stays in the set and is reported as unmeasured, never deleted (main, 24 December)
            String who = c.type == Command.CALL ? callName(s, c)
                    : (r != null && r.found() ? r.name : (c.target == null ? "" : c.target));
            return "to=" + who + (body.length() > 0 ? " body=" + body : "");
        }
        if (c.type == Command.WA_STATUS) return "post=" + (c.text == null || c.text.trim().length() == 0 ? "nothing" : c.text);
        // the label says STATUS and the parser has no text to post: the app posts an empty status. The detail says so
        // instead of saying nothing, because the row is counted right and the phone would post nothing (found 19
        // December on the four mangled «انززل حالة …» rows; the fix is the next change, not this one)
        if ("STATUS".equals(act(s, true, true, new String[1])) && c.type != Command.WA_STATUS)
            return "post=nothing (the parser has no text)";
        // a question about the clock is answered, and the answer is the detail: «الساعة كام» is not an alarm at sixteen
        if (ClockQ.which(s).length() > 0 || ClockQ.dayPart(s).length() > 0) return "answer=" + ClockQ.answerFor(s, NOW);
        if (Schedule.ask(s).length() > 0) return "answer=the reminders on the phone (" + Schedule.ask(s) + ")";
        // the call log is the phone's: «شوف مين كلمني» is answered from it (U06, 19 December)
        Command cc = CommandParser.parse(s);
        if (cc.type == Command.LAST_CALL || cc.type == Command.LAST_OUT || cc.type == Command.MISSED_CALLS
                || cc.type == Command.CALLS_FROM) return "answer=the call log (phone)";
        // where the mirror says the app asks, the detail is the question itself - nothing else is claimed
        boolean asking = "ASK".equals(act(s, true, true, new String[1]));
        Clock.Alarm al = Clock.alarm(s, NOW);
        if (asking) {
            if (Clock.namesOnlyHour(s)) return "ask=" + Clock.offer(s);
            // AN HOUR WITH NO HALF OF THE DAY IS THE QUESTION THE APP ASKS (25 December): «ضيف موعد بكرة الساعة ٥ اجتماع»
            // was measured as «ask=موعد إيه وامتى؟» - a question about a time the sentence named - while the app asked
            // which half of the day. The detail reads the app's own rule, from the app's own place.
            if (Clock.hourWithoutPart(s)) return "ask=" + Clock.hourQuestion(s);
            // the app's own question, from the same decision the app makes
            String intent = rules == null ? "" : rules.classify(s).intent;
            Assist.Reply ar = intent == null || intent.length() == 0 ? null : Assist.decide(intent, s, NOW);
            if (ar != null && ar.say != null && ar.say.indexOf('؟') >= 0) return "ask=" + ar.say;
            // the app's own question for a sentence that leaves something out (Needs, the same table the app reads)
            String need = Needs.ask(s);
            if (Needs.specific(need)) return "ask=" + need;
            if (!namesTime(s)) return "";
            if (al.say != null && al.say.indexOf('؟') >= 0) return "ask=" + al.say;
            Clock.Timer at = Clock.reminder(s, NOW);
            if (at.say != null && at.say.indexOf('؟') >= 0) return "ask=" + at.say;
            return "";
        }
        if (!asking && al.at > 0) return "at=" + clock(al.at) + " every=" + every(s);
        // a timer rings once and is not a reminder: the reminder branch read «مؤقت ١٠ دقايق» as a repeating reminder
        if (!asking && "TIMER".equals(act(s, true, true, new String[1]))) {
            Clock.Timer tm1 = Clock.timer(s, NOW);
            if (tm1.ms > 0) return "at=" + clock(tm1.firesAt) + " every=no";
        }
        Clock.Timer t = Clock.reminder(s, NOW);
        if (!asking && t.ms > 0) {
            String d = "at=" + clock(t.firesAt) + " every=" + every(s);
            if (t.what != null && t.what.length() > 0) d = d + " what=" + t.what;
            return d;
        }
        Clock.Timer tm = Clock.timer(s, NOW);
        // a timer rings once: the app has no repeating timer, and the detail said «every=N:5» for «مؤقت ٥ دقايق»
        if (tm.ms > 0) return "at=" + clock(tm.firesAt) + " every=no";
        String calc = Calc.answer(s);
        if (calc != null && calc.length() > 0 && !Calc.UNSURE.equals(calc)) return "=" + calc;
        if (Volume.id(s).length() > 0) return "volume=" + Volume.id(s);
        if (Volume.stateOnly(s)) return "level statement";
        // the question the app asks when a reminder or an alarm sentence leaves something out
        return "";
    }

    /** The words that make a sentence a reminder rather than an alarm. */
    static boolean namesReminder(String said) {
        String n = IngobiaModel.norm(said);
        return n.contains("فكرني") || n.contains("فكرنى") || n.contains("ذكرني") || n.contains("ذكرنى")
                || n.contains("افتكرني");
    }

    /** The words that make a sentence an alarm or a reminder: only those carry the app's time question. */
    static final String[] TIME_WORDS = {"نبهني", "نبهنى", "صحيني", "صحينى", "صحيلي", "فكرني", "فكرنى", "ذكرني",
        "ذكرنى", "منبه", "المنبه", "مؤقت", "المؤقت", "تذكير", "التذكير"};

    static boolean namesTime(String said) {
        String n = IngobiaModel.norm(said);
        for (int i = 0; i < TIME_WORDS.length; i++) {
            if (n.contains(IngobiaModel.norm(TIME_WORDS[i]))) return true;
        }
        // the same verbs with a letter stretched or dropped: «تصحيي»، «أصحى»، «النبه»، «تذرني». Without this the
        // alarm's own question was skipped and a sentence with the day in it asked the general «المنبه الساعة كام؟»
        // (measured 19 December)
        String[] stems = {"نبه", "منبه", "صح", "تصح", "اصح", "أصح", "فكر", "ذكر", "تذر"};
        for (String w : n.split("\\s+")) {
            String bare = w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w;
            for (int i = 0; i < stems.length; i++) {
                String st = IngobiaModel.norm(stems[i]);
                if (bare.startsWith(st) && (bare.length() > st.length() || st.length() >= 3)) return true;
            }
        }
        return false;
    }

    /** A "bring me" verb with a subject he wants to see: «هاتلي أخبار النهاردة»، «وريني أخبار الأهلي». */
    static boolean newsShape(String said) {
        String n = IngobiaModel.norm(said);
        String[] verbs = {"هاتلي", "هات", "جيبلي", "جيب", "وريني", "شوف", "اقرا", "قوللي"};
        boolean verb = false;
        for (int i = 0; i < verbs.length; i++) {
            if (n.startsWith(IngobiaModel.norm(verbs[i]) + " ")) verb = true;
        }
        if (!verb) return false;
        return n.contains("اخبار") || n.contains("أخبار");
    }

    /** A search verb with «على» or «عن»: the sentence asks to look something up, not to open an app. */
    static boolean searchShape(String said) {
        String n = IngobiaModel.norm(said);
        boolean verb = n.indexOf("دور") >= 0 || n.indexOf("ابحث") >= 0 || n.indexOf("بحثلي") >= 0;
        return verb && (n.indexOf(" علي ") >= 0 || n.indexOf(" عن ") >= 0 || n.startsWith("دور علي "));
    }

    /** The app a sentence names, when the mirror's own table knows it: «وريني الماسنجر» is الماسنجر. */
    static String appIn(String said) {
        String[] w = IngobiaModel.norm(said).split(" ");
        // the longest run of words that is an app name the phone ships comes first: «جهات الاتصال» is one name, and
        // reading it word by word gave «جهات» - a name he never said, in the one line that records what the app will
        // say back (found 20 December, once the call word inside the name stopped being read as a verb)
        for (int len = Math.min(3, w.length); len >= 2; len--) {
            for (int i = 0; i + len <= w.length; i++) {
                StringBuilder b = new StringBuilder();
                for (int k = 0; k < len; k++) { if (k > 0) b.append(' '); b.append(w[i + k]); }
                if (KnownApps.names(b.toString())) return b.toString();
            }
        }
        for (int i = w.length - 1; i >= 0; i--) {
            if (KnownApps.exact(w[i])) return w[i];
            String near = KnownApps.close(w[i]);
            if (near != null && near.length() > 0) return near;
        }
        return "";
    }

    /** The repetition in words, not in the rule's own code. */
    static String every(String said) {
        String rule = Every.parse(said);
        if (rule == null || rule.length() == 0) return "no";
        // THE TOOL MUST BE ABLE TO MEASURE THE ROW (RULES 30, main 24 December): every day-rule used to be printed as
        // «daily» and every week-rule as «weekly», so a row asking «every three days» could never be measured - the
        // tool could not tell it from «every day». The plain ones keep their word, because the rows that pin them say
        // so; anything with a count of its own says the count.
        if (rule.equals("D:1")) return "daily";
        if (rule.equals("W:1")) return "weekly";
        return rule;
    }

    /** The moment as a clock reading, in the phone's own words: «07:00» or «tomorrow 07:00». */
    static String clock(long at) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        java.text.SimpleDateFormat d = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
        d.setTimeZone(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        String day = d.format(new java.util.Date(at));
        String nowDay = d.format(new java.util.Date(NOW));
        return (day.equals(nowDay) ? "" : day + " ") + f.format(new java.util.Date(at));
    }

    public static String act(String said, boolean correctorOn, boolean modelLive, String[] out) {
        String answer = actRaw(said, correctorOn, modelLive, out);
        if ("ASK".equals(answer)) questionLine(said, out);
        // ACTING ON NOTHING IS NOT THE SAME AS SAYING NOTHING (main, 31 December: «مفيش سكوت أبدًا»). The app's last
        // resort in ListeningService is Needs.ask - it asks, it does not go quiet - so a sentence the mirror could not
        // place is the app asking its own question, and reporting it as a silent NOTHING hid the only thing he hears.
        // an empty answer is the same thing: the app placed nothing, and its own last resort is a question
        // (17 December: «امتى التحديث الجديد» was the last wrong action on the full path, and it was this)
        if (answer == null || answer.length() == 0 || "NOTHING".equals(answer)) {
            if (out != null && out.length > 0 && (out[0] == null || out[0].length() == 0)) out[0] = Needs.ask(said);
            return "ASK";
        }
        return answer;
    }

    static String actRaw(String said, boolean correctorOn, boolean modelLive, String[] out) {
        // the app's door: the five families' verbs the recogniser misheard are put back before anything reads the
        // sentence (16 December, the bot's split of its own voice failures)
        said = Recipient.joinSeam(WordFix.fix(VerbFix.fix(said)));
        // two requests in one breath: doing the first and staying quiet about the second looks like success and leaves
        // half the sentence undone (owner's blind set, 18 December). Nothing runs until he says which
        if (Split.secondRequest(said)) { out[0] = Split.oneAtATime(Split.parts(said, splitRead())); return ask(18); }
        // «مش» in front of an order is a refusal, and a refusal is not executed (24 December)
        if (Negation.refuses(said)) { out[0] = Negation.LINE; return "SAY"; }
        // the short things he says that are not orders: «استنى»، «اسكت»، «بتعرف تعمل إيه» have answers, not «مش فاهم»
        String reply = Reply.to(said);
        if (reply.length() > 0) { out[0] = reply; return "SAY"; }
        // he changed his mind inside the sentence: the name before the correction is not the name he wants
        if (SelfFix.has(said)) { out[0] = SelfFix.ASK; return ask(19); }
        // A VOICE MESSAGE IS REFUSED WITH ITS NAME, HERE TOO (1 January): the app's parser reads «سجل صوت لماما» and
        // «سجل صوت لبابا على واتساب» as a voice message before the message path, and the mirror reached a branch that
        // answered with no line - the last silent row in the 816. The app says the refusal; the mirror says it too.
        if (Addressed.voiceMessage(said)) { out[0] = Addressed.CANNOT_VOICE; return "SAY"; }

        String first = actOnce(said, correctorOn, modelLive, out);
        // the same retry the app does: a softener at the end comes off only when the sentence as heard led nowhere
        if ("NOTHING".equals(first)) {
            if (out.length > 1) out[1] = null;
            String bare = Lead.tail(said);
            if (bare.length() > 0 && !bare.equals(said)) {
                String second = actOnce(bare, correctorOn, modelLive, out);
                if (!"NOTHING".equals(second)) return second;
            }
        }
        return first;
    }

    static String actOnce(String said, boolean correctorOn, boolean modelLive, String[] out) {
        // A SWITCH ON SOMETHING WITH NO SWITCH IS ANSWERED FIRST (main, 31 December): «قفل التسجيل الصوتي» carries
        // intent OTHER, and an intent-level branch asked «مفهمتش» before the parser was consulted - while the app
        // refuses it, because CommandParser reads it before any intent decision. This is the app's own line, at the
        // head of the same order.
        String noSwitchLine = NoSwitch.answer(said);
        if (noSwitchLine.length() > 0) { out[0] = noSwitchLine; return "CANNOT"; }
        // «عايز الصوت عالي» is a request to raise it, and the wish is what makes it one: the wish is stripped further
        // down, so the volume is read before that happens (found 19 December, tracing why the mirror said STATE for a
        // sentence the app acts on)
        // «خد صورة» is the camera, opened for him (U35, 19 December)
        // a question about the update is answered, not silence (owner's seventh set, 20 December)
        // a cry for help is answered with an offer to call the ambulance, the fire brigade or the police, and the call
        // waits for his yes (main's decision, 21 December: the numbers 123/180/122/112, one confirmation, never on its
        // own). The mirror says SAY because the offer is what the app does; the dial itself is a DEVICE_TEST
        // the app has no brightness, night-mode or font-size switch: it says so and offers the display settings, and
        // that is an answer, not silence (main's rule: never invent a capability, never leave him without words)
        String display = DisplaySay.kind(said);
        // the mirror says the same line the app says, side included: the app passes the sentence so the line can name
        // what he asked for (26 December), and a mirror that reads half the path reports a line nobody hears
        if (display.length() > 0) { out[0] = DisplaySay.line(display, said); return "SAY"; }
        String emergency = EmergencySay.number(said);
        Command emergencyCommand = CommandParser.parse(said);
        if (emergency.length() > 0 && (emergencyCommand == null || emergencyCommand.type == Command.UNKNOWN)) {
            // the measure speaks the offer with Egypt's numbers because that is the phone this is measured on; the app
            // takes the number from the phone's own country at run time (EmergencyDial)
            out[0] = EmergencySay.offer(emergency, EmergencySay.egypt(emergency));
            return "SAY";
        }
        // «اختبر نفسك»: a screen the app opens for him (main's instruction, 21 December)
        if (SelfCheck.asks(said)) { out[0] = "بفتحلك شاشة اختبر نفسك"; return "SAY"; }
        if (UpdateAsk.is(said)) { out[0] = UpdateAsk.LINE; return "SAY"; }
        // a list he asks to hear comes before anything that would read the words as a time or a search: in the app the
        // reading block sits ahead of the model that asked «يعني الساعة كام تقريبًا؟» on «اقرا التذكيرات»
        // (swept 20 December, every read verb against every list)
        if (ReadOut.thing(said).length() > 0 && ReadOut.what(said).length() == 0) { out[0] = said; return "SAY"; }
        // «خد صورة» alone does not say which picture, so it asks instead of opening the camera (owner, 20 December)
        if (Photo.asks(said)) { out[0] = Photo.QUESTION; return ask(20); }
        if (Photo.rewrite(said).length() > 0) { out[0] = said; return "OPEN"; }
        // «تقصد الساعة؟»: a word two faults from a name earns a question, not a web search for the broken word and
        // not a different action (the owner's ruling through the release gate, 21 December, decision-1077)
        String dym = DidYouMean.ask(said);
        if (dym.length() > 0) { out[0] = dym; return ask(21); }
        // «هاتلي أخبار النهاردة» asks to be shown something, not a question about what the app can do (U46, 19 December)
        if (newsShape(said)) { out[0] = said; return "SEARCH"; }
        // «هو أنا عندي حاجة بكرة؟» is a question about his own list, answered from the phone (U50, 19 December)
        String sched = Schedule.ask(said);
        if (sched.length() > 0) { out[0] = sched; return "STATE"; }
        // «اقفل واتساب» asks the app to close a program, which it cannot do: it says so instead of asking (U37, 19 December)
        // «قفل واتساب»: the app goes to the home screen and says the program is still open in the background
        // (owner's decision, 20 December) - an action, not a refusal
        if (CloseApp.is(said)) { out[0] = CloseApp.LINE; return "HOME"; }
        // a request to read something back comes before any path that would write or send (U14, U07, 19 December)
        String read0 = ReadOut.what(said);
        if (read0.length() > 0) {
            out[0] = ReadOut.NOTES.equals(read0) ? "الملاحظات"
                    : (ReadOut.REPLY.equals(read0) ? ReadOut.cannotReply() : ReadOut.cannotReadMessage());
            return "SAY";
        }
        String personal = Needs.personalQuestion(said);
        if (personal.length() > 0) { out[0] = personal; return "SAY"; }
        if (Volume.id(said).length() > 0) { out[0] = said; return "VOLUME"; }
        // «دور على سباك في جوجل» was read as an app named «دور على سباك في جوجل»: a search verb with «على/عن» is a search
        // the wish is not part of the request: «أنا عايز تصحيني بكرة» is «صحيني بكرة» from here on
        // a «و» stuck to the front of the first word is not a second request: the shape door used to refuse the
        // whole sentence as two requests, so «وافتح واتساب» went silent (measured 16 December: 7 of 10)
        said = Waw.maybe(Lead.strip(said));
        String wish = Wish.request(said);
        if (wish.length() > 0) said = wish;
        // two requests in one breath are refused before anything answers the first one: the entry decision used to
        // take the half it recognised and stop, so «شغل الكشاف واكتب ملاحظة» turned the torch on and dropped the
        // note (measured on the twenty composed requests, 15 December: 13 of 20 did half and looked successful)
        // the shape decides: a list inside one request is one request and must not be refused, and two real
        // requests are refused rather than half-done (Shape, measured on the composed held-out rows, 15 December)
        // a question about the call log is answered from the phone before anything reads the words as a search or as
        // two requests: the same gate sits in ListeningService.java before the shape door (owner's fourth set,
        // 18 December)
        // a question about his contacts is answered from the phone and nowhere else: the names live there, and main's
        // limits (the count and three names, names only) are decided in ContactsSay. The mirror says the phone answers
        // because no other component can: the same gate sits in ListeningService.java before the call-log question
        // (main's decision, 21 December, decision-1093)
        if (ContactsSay.asks(said)) { out[0] = said; return "PHONE"; }
        Command callsQ = CommandParser.parse(said);
        if (callsQ != null && (callsQ.type == Command.LAST_CALL || callsQ.type == Command.MISSED_CALLS)) {
            out[0] = said;
            return "STATE";
        }
        // the time, the date and the day: answered from the phone's clock before the shape door, the same place the
        // app answers them (owner's fifth list, 18 December)
        // THE TIME QUESTION IS ANSWERED WITH THE TIME (31 December): the mirror put the sentence back as the line, so
        // «وريني الساعة كام» and «قوللي الوقت» were measured as the app saying nothing. The app reads the clock; the
        // mirror has the same fixed clock the rest of the measure uses, and answers with it.
        if (ClockQ.which(said).length() > 0) { out[0] = ClockQ.answerFor(said, NOW); return "STATE"; }
        if (ClockQ.dayPart(said).length() > 0) { out[0] = ClockQ.answerFor(said, NOW); return "STATE"; }
        // a call to a name or a place is the address book's answer, not a question: the phone rings the contact it has
        // and says so when it has nobody by that name (main's instruction, 21 December; decision-1063). A role alone
        // still asks, two names still ask which one first, a time in the name still asks, a note or a reminder that
        // mentions calling is not a call, and a choice («يا كلم الصيدلية يا كلم المستشفى») still asks which one - that
        // last one is the row the suite caught when this gate was first written (21 December).
        // THE ORDER THE APP USES (main, 25 December). ListeningService asks the vague rule at its line 1006, before the
        // call and phone gates that follow it; this file asked the vague rule only to block a path into an app, and let
        // the phone gate run first. So «كلم حد» and «كلم ده» went to the address book here while the app asks «أكلم
        // مين؟» - the mirror's order was the lie, not the app's answer. Same question, same place in the order.
        // THE QUESTION NAMES WHAT IT UNDERSTOOD (main, 25 December): «كلم محمود بعد نص ساعة» was answered «أكلم مين؟» -
        // asking who, when he had said who. A call that carries a time asks about the time and says the name back:
        // «أكلم محمود دلوقتي ولا أفكرك بعد نص ساعة؟». This is the app's own line (ListeningService, the TimeInName call
        // gate), which the mirror never had - the mirror went to the address book instead.
        Command callT = CommandParser.parse(said);
        if (callT != null && (callT.type == Command.CALL || callT.type == Command.DIAL) && TimeInName.has(said)) {
            out[0] = callTimeLine(said, callT);
            return ask(19);
        }
        // A CALL WHOSE TARGET NAMES NOTHING ASKS BEFORE THE PHONE GATE (main, 25 December). «كلم حد» went to the
        // address book here while the app asks «أكلم مين؟»: the app asks its vague rule at ListeningService line 1006
        // and its call gates follow at 1040. Narrow on purpose - calls only. A blanket rule for every command asked
        // «أنهي واحد؟» for «شغل النور ده» and turned a torch into a question (EndToEndTest caught it), and it turned
        // the voice-message refusal «بعته فيديو لبابا» into a question, which is worse than either: a refusal the app
        // can say must not be replaced by a question it does not need to ask.
        Command callEarly = CommandParser.parse(said);
        // the sentence has to open with the call itself: «اعرفني مين رن» asks ABOUT a call and is answered from the
        // call log, and reading it as a call with a missing name turned a question the phone can answer into a
        // question it asks (measured: it was the one foreign row that moved)
        String firstWord = said.trim().split("\\s+")[0];
        boolean opensWithCall = false;
        for (int i = 0; i < CALL_OPENERS.length; i++) {
            if (NameSlot.norm(Normalize.of(CALL_OPENERS[i])).equals(NameSlot.norm(Normalize.of(firstWord)))) opensWithCall = true;
        }
        if (opensWithCall && callEarly != null && (callEarly.type == Command.CALL || callEarly.type == Command.DIAL)
                && Vague.noObject(callEarly)) {
            out[0] = "أكلم مين؟";
            return ask(16);
        }

        Command callQ = CommandParser.parse(said);
        String callTo = callQ == null || callQ.target == null ? "" : callQ.target.trim();
        boolean roleWithName = callQ != null && callQ.type == Command.CALL && callTo.indexOf(' ') > 0
                && (Roles.of(callTo).length() > 0 || !isPerson(callTo)
                    // «كلم ولدي كريم»: the role is the first word and the name follows it
                    || Roles.of(callTo.substring(0, callTo.indexOf(' '))).length() > 0);
        String callShape = Shape.of(said);
        // «كلم ولدي كريم»: a kinship word with a name after it is one person, not two («ولدي» و«كريم»)
        boolean roleThenName = callTo.indexOf(' ') > 0
                && (Addressed.person(callTo.substring(0, callTo.indexOf(' '))).length() > 0
                    || Addressed.kinship(callTo.substring(0, callTo.indexOf(' '))));
        // A CALL IS THE ONE ACT THAT CANNOT BE TAKEN BACK (main, 25 December): «كلم محمود وكلام ملوش معنى» rang محمود
        // while the sentence held a clause the app could not read, because the call gate never asked the split guard
        // the other paths ask. The wider clause test is the one that refuses rather than splits, and it belongs here,
        // before the address book: a call placed on half a sentence is worse than a question.
        if (callQ != null && (callQ.type == Command.CALL || callQ.type == Command.DIAL) && Split.secondClause(said)) {
            out[0] = Split.oneAtATime(Split.parts(said, splitRead()));
            return ask(18);
        }
        if (callQ != null && callQ.type == Command.CALL
                && ("PHONE".equals(recipientState(callQ)) || roleWithName || roleThenName)
                && (!TwoPeople.asks(said) || roleThenName) && !TimeInName.has(said) && !IntentRoute.framed(said)
                && !Addressed.writes(said) && !Shape.CHOICE.equals(callShape) && !Shape.CONDITIONAL.equals(callShape)
                // and a sentence that is talk is not a call: «هو اتصل بي»، «أخويا اتصل بي الصبح»، «كنت عايز أكلم سارة»،
                // «أنا مش فاكر أكلم مين» were turned into calls by this gate (the suite's talk set, 21 December)
                && !Talk.declarative(said)) {
            out[0] = said;
            return "PHONE";
        }
        // «الصوت واطي» is a statement about the level, answered from the phone, not a request to change it (T43);
        // a command or a wish («وطي الصوت»، «عايز الصوت عالي») is a request and the app moves it (owner's correction)
        if (Volume.stateOnly(said)) { out[0] = said; return "STATE"; }
        // «الساعة سبعة» names the clock and asks for nothing: the app asks what he means and offers the alarm (T20)
        if (Clock.namesOnlyHour(said)) { out[0] = Clock.offer(said); return ask(22); }
        // «الغي المنبه» with no name: the reading is a cancel, and which alarm is on the phone (blind set six, T38)
        // a timer is not an alarm: the app says it cannot stop or measure one (Cannot.timerThing), and the alarm list
        // is the wrong place to send him (found 20 December, sweeping every timer shape)
        String timerLine1 = Cannot.timerThing(said);
        if (timerLine1 != null) { out[0] = timerLine1; return "CANNOT"; }
        if (TakeAway.asksWhich(said)) { out[0] = said; return "PHONE"; }
        if (!Shape.single(said)) {
            out[0] = said;
            // a condition that asks the app to watch the world is one request it cannot keep, and the app says so out
            // loud instead of refusing it in silence (owner's decision, 17 December)
            // the app speaks for every shape it stops at: a condition or a choice is said back with both options
            // (ListeningService.java:863-885), two requests are said back with «أعملهم واحد واحد؟», and a condition
            // that asks the app to watch the world is refused. None of them is silence, and none of them acts.
            if (Cannot.watches(said)) return "CANNOT";
            // TWO REQUESTS IS THE APP'S OWN QUESTION, NOT A QUESTION ABOUT ONE OF THEM (main, 25 December): the app
            // says «ده طلبين: … — أعملهم واحد واحد؟» (ListeningService:1708) for a sentence it cannot read as one
            // request, and the mirror said «المنبه الساعة كام؟» - asking for the hour of a sentence that said
            // «الساعة ٧». The line is the app's, from the same splitter the detail reads.
            java.util.List<String> shapeHalves = Split.parts(said, splitRead());
            out[0] = (shapeHalves.size() > 1 || Split.secondClause(said))
                    ? Split.oneAtATime(shapeHalves) : Needs.ask(said);
            return ask(23);
        }
        // a place inside an app with a person in it: the app says the path in his words and asks before moving
        // (Ahmed, 15 December: «افتح ستوري عمر على الانستجرام» opened Instagram and dropped the section and the person)
        // a note verb opens the sentence, so nothing inside it is an order - Entry.framed's own rule, read here
        // before the path: «سجل إني روح الدرس حالا لو ينفع» went INSIDE because «روح» is a go verb and the tail
        // «حالا لو ينفع» was taken for a person (found 21 December, the second held-out set). The frame is read
        // through the wish too («أنا عايز تسجل …»), because a gate placed after the fast path never closes.
        boolean frameNote = "NOTE".equals(Entry.intent(said)) || "NOTE".equals(Entry.intent(Wish.request(said)));
        // and a request the phone cannot carry out, or one with the thing left out, is answered before any path into
        // an app: «اقفل الغسالة» went HOME while «اقفل التلاجة» was refused for the same words, and «افتح حاجة تانية»
        // opened a place inside an app called «حاجة تانية» while «افتح حاجة» asked (found 21 December, the second
        // held-out set: the appliance rule and the vague rule both sat after this branch)
        boolean cannotHere = Cannot.is(said);
        Command vagueCmd = CommandParser.parse(said);
        boolean vagueHere = vagueCmd != null && Vague.noObject(vagueCmd);
        Inside.Place place = Inside.of(said, Sections.shipped());
        if (!frameNote && !cannotHere && !vagueHere && place.needsPath(said)) {
            // THE APP SAYS THE PATH IN HIS WORDS AND ASKS BEFORE IT MOVES (main, 23 December; the app's line is
            // SectionPath.ask and the mirror said the sentence itself until 26 December). A mirror that says the
            // sentence back where the app says a question is a mirror that lies about the words, and the words are
            // the product here. The place is named in the shipped table's word - the same one the stop line checks
            // on the screen - so the question and the stop cannot disagree.
            AppSections.Row pathRow = AppSections.shipped().row(AppTable.pkgFor(place.app), place.section);
            out[0] = SectionPath.ask(place.app, SectionPath.placeWord(pathRow, place.section), place.person);
            return "INSIDE";
        }
        // the app's own rule, in the app's own place: a request this phone cannot carry out is answered, not acted on
        // the undo is read before the refusals, at the same place the app reads it
        if (Undo.limit(said).length() > 0) { out[0] = said; return "CANNOT"; }
        if (Undo.asks(said)) { out[0] = said; return Undo.pastDay(said) ? "CANNOT" : "CANCEL"; }
        // taking a reminder back by name comes before the refusals, because that is where the app reads it
        // (ListeningService.java:854 is before Cannot at 1108). The mirror read the refusal first, so
        // «الغي التذكير بتاع الدوا» was counted CANNOT on 7.92 while the app cancels it - the mirror was wrong,
        // not the app (found 20 December, scoring the owner's seventh set)
        // a cancel about something the app does not keep is answered, in the app's own place (ListeningService:827)
        String timerLine0 = Cannot.timerThing(said);
        if (timerLine0 != null) { out[0] = timerLine0; return "CANNOT"; }
        String cancelLine0 = Cannot.cancelThing(said);
        if (cancelLine0 != null) { out[0] = cancelLine0; return "CANNOT"; }
        if (TakeAway.asks(said)) {
            String named = TakeAway.name(said);
            String ambiguity = Reminders.removalQuestion(Reminders.findAll(named));
            out[0] = ambiguity.isEmpty() ? named : ambiguity;
            return ambiguity.isEmpty() ? "CANCEL" : "ASK";
        }
        // the app's own line, not the sentence echoed (main, 31 December): the mirror said the sentence, so a refusal
        // that names the missing thing counted as a refusal with no name - «ابعت صورة لسلمى» was refused by the app
        // and the measure heard his own words back
        if (Cannot.is(said)) { out[0] = Cannot.sentence(said); return "CANNOT"; }
        // a question or a complaint about the phone's own settings: answered out loud, counted as «مش قادر»
        if (Cannot.installs(said) && !MoneyGuard.is(said)) { out[0] = Cannot.INSTALL_LINE; return "CANNOT"; }
        if (Cannot.phoneThing(said)) { out[0] = Cannot.PHONE_LINE; return "CANNOT"; }
        // and the phone's own switches: airplane mode and mobile data, in the same place the app answers them
        if (Cannot.switchThing(said)) { out[0] = Cannot.PHONE_LINE; return "CANNOT"; }
        // the entry decision comes first, ahead of the parser and the model (Ahmed's rule, 15 December): a rule that
        // lives only in the route function is not a rule the app has
        // talk is not a request: «افتكرت أكلم المدير» is him saying he remembered, and it made a call
        // talk is not a request, and nothing downstream may turn it into one: the frame, the parser and the model
        // all see «افتكرت أكلم المدير» and read CALL, so the sentence stops here (his evaluation of the Muse file)
        boolean talk = Talk.declarative(said) && !MoneyGuard.is(said);
        // talk is not a request, and the app does not stay silent about it: it goes on to the fallbacks that say
        // «مش فاهم» (ListeningService.java:1161). The mirror said NOTHING, which is the silence the app never makes.
        if (talk) { out[0] = Needs.ask(said); return ask(24); }
        // a real-world verb with a target the app cannot place: «كلم المطر» is not a call, it is a question
        // the app asks «تكلم مين؟» here (ListeningService.java:706, Target.ASK_WHO); reporting silence made the
        // mirror say the app did nothing where the phone asks (17 December)
        // «الغي» with nothing to cancel asks what, instead of saying nothing (17 December, blind row E06)
        // taking a reminder back by name is something the app does now: the reminder list is searched and that one is
        // cancelled (owner's list, 18 December)
        if (TakeAway.asks(said)) { out[0] = TakeAway.name(said); return "CANCEL"; }
        // «كرر» / «ها؟» is a request about the last answer, not about the world: the app says it again
        if (Repeat.is(said)) { out[0] = said; return "SAY"; }
        if (Target.playOnly(said)) { out[0] = Target.ASK_PLAY; return ask(25); }
        if (Target.cancelOnly(said)) { out[0] = Target.ASK_CANCEL; return ask(26); }
        if (Target.mustAsk(said)) {
            // A NAME THE FROZEN BOOK DOES NOT HOLD IS THE PHONE'S TO DECIDE (main, 25 December). The app resolves
            // against his real contacts; a name this book does not hold - a mangled «طاررق»، a name he really has -
            // may well be one the phone places. Those rows are phone rows, never «asked»: the book cannot prove the
            // app would ask. What stays a question is a word that is not a person at all («كلم المطر»).
            Command tm = CommandParser.parse(said);
            String tt = tm == null || tm.target == null ? "" : tm.target.trim();
            String[] tw = tt.length() == 0 ? new String[0] : tt.split("\\s+");
            String last = tw.length == 0 ? "" : tw[tw.length - 1];
            // a word the book holds, or one the recogniser is one or two letters away from, is a name the phone may
            // place: «طاررق» is «طارق» and «هير» is «هدير». «المطر» is not near any name, and it stays the question
            // the app asks - a word that is nobody is not a name the phone can find.
            if (last.length() >= 3 && (inBook(tt) || inBook(last) || nearBook(last))) {
                // a call goes to the address book, and the phone settles the name
                if (tm.type == Command.CALL || tm.type == Command.DIAL) return "PHONE";
                // a message's missing part is the words, not the name: «ابعت لكابتن حسين» asks what to send, and a
                // question about who would be asking again for something the sentence said
                // BUT ONLY WHEN THE WORDS ARE MISSING (26 December): «قول لـههدير ان الموعد اتأجل» carries its body
                // and a name this book cannot place, and the mirror asked «أبعت إيه؟» - asking for words the sentence
                // said. The app reads both parts; the phone settles the name. Twenty held-out rows sat in «asked»
                // for this, and the comment above this branch already said those rows are the phone's.
                if (tm.type == Command.WA_MESSAGE) {
                    boolean words = tm.text != null && tm.text.trim().length() > 0;
                    if (!words) { out[0] = Body.ASK_EMPTY; return ask(3); }
                    return "PHONE";
                }
                return "PHONE";
            }
            // the app refuses an unsupported verb before it asks who (ListeningService, main 31 December): the
            // question would not change the answer, so it is not asked
            if (Addressed.voiceMessage(said)) { out[0] = Addressed.CANNOT_VOICE; return "SAY"; }
            out[0] = Target.ASK_WHO;
            return ask(27);
        }
        // «وريني» on its own opens the screen that shows the last sentence heard (Ahmed, 19 December): the app acts,
        // so the mirror says OPEN and not NOTHING - silence was the one answer he ruled out
        if (AskWhen.onlyShow(said)) { out[0] = said; return "OPEN"; }
        // a state word on its own is a question (Entry, owner order 17 December)
        // a bare state word is a question, and the app asks it (ListeningService.java:994): counting it as
        // NOTHING made the mirror report silence where the phone speaks (17 December)
        if (BareState.asks(said)) { out[0] = BareState.question(said); return ask(28); }
        // a question about the phone is answered before any command is read: the wifi, the bluetooth, the data,
        // the battery and the alarms (StateQ, ListeningService.java:995). It sat after the entry command in this
        // mirror, so «المنبه بتاع ٧ الصبح شغال» set an alarm here while the app answers it.
        if (StateQ.which(said).length() > 0) { out[0] = said; return "STATE"; }
        if (NextTime.torchCondition(said)) {
            out[0] = NextTime.TORCH_CONDITION;
            if (out.length > 1) out[1] = Utilities.capabilityPrefix(said);
            return "CANNOT";
        }
        Command fromEntry = Entry.command(said, cor);
        if (fromEntry != null) {
            out[0] = said;
            if (!"OK".equals(recipientState(fromEntry))) {
                String st = recipientState(fromEntry);
                if ("ASK".equals(st)) out[0] = recipientLine(fromEntry);
                return st;
            }
            if ((fromEntry.type == Command.CALL || fromEntry.type == Command.WA_MESSAGE) && described(said)) return ask(29);
            if (Capability.handles(fromEntry.target)) {
                // the line the capability answers with, so a panel that is opened and described is not measured as
                // silence (main, 31 December: «مفيش سكوت أبدًا»)
                String capLine = Capability.said(fromEntry.target);
                if (capLine.length() > 0) out[0] = capLine;
                String capIntent = Capability.intent(fromEntry.target);
                return capIntent == null || capIntent.length() == 0 ? "NOTHING" : capIntent;
            }
            // «مش لاقي تطبيق اسمه …» is a spoken refusal, not silence (Runner.open)
            if (fromEntry.type == Command.OPEN_APP && !openable(fromEntry.target)) return "CANNOT";
            return fromEntry.type == Command.SEARCH_IN ? "SEARCH" : "OPEN";
        }
        // money he spent, a bill, an instalment: the app reads the amounts and opens the confirmation screen before it
        // reads the sentence as a frame (ListeningService.java:1840 runs before the frame at 1903). The mirror had no
        // such path at all, so every expense sentence read as a question - or worse, as a note, because the frame read
        // «سجل ٤٥ مواصلات» as a note first.
        // a reminder or an alarm that mentions a bill is still a reminder: «فكرني أدفع فاتورة الميه» asks «إمتى؟»,
        // it does not record a bill of nothing. The note frame is the one that yields to an amount (main's rule).
        String frameFirst = Entry.intent(said);
        boolean moneyFrame = "REMIND".equals(frameFirst) || "ALARM".equals(frameFirst) || "CALENDAR".equals(frameFirst);
        // THE RECORDS PATH, as the phone runs it (main, 23 December): inside the records branch and before the
        // parse, exactly where ListeningService asks - a correction of a stored row, a bill he says he paid, and
        // what he still owes. It sits here and not at the top of the mirror: at the top it claimed sentences the
        // router sends elsewhere («سجل ٤٥ مواصلات» is an expense), which turned 51 held-out rows wrong.
        java.util.List<String> recRows = recordsStore();
        ai.ingobia.voice.SpendChat.Fix recFix = ai.ingobia.voice.SpendChat.fix(said, recRows);
        if (recFix != null) { out[0] = recFix.reply; return "FIX"; }
        ai.ingobia.voice.BillPay.Out recPaid = ai.ingobia.voice.SpendChat.paid(said, recRows);
        if (recPaid != null) { out[0] = recPaid.reply; return "PAID"; }
        String recOwed = ai.ingobia.voice.SpendChat.owed(said, recRows);
        if (recOwed != null) { out[0] = recOwed; return "OWED"; }
        if (ai.ingobia.voice.Records.reads(said)) {
            out[0] = ai.ingobia.voice.Records.Ledger.of(recRows).say();
            return "READ";
        }
        if (!moneyFrame && !MoneyGuard.is(said)) {
            Records.Plan money = Records.parse(said);
            if (money != null && !money.empty()) {
                out[0] = money.headline();
                return recordKind(money);
            }
        }
        if (NearDay.guess(said).length() == 0 && NearDay.unclearDay(said).length() > 0) {
            out[0] = NearDay.WHICH_DAY;
            return ask(30);
        }
        String nearDay = NearDay.guess(said);
        if (nearDay.length() > 0) {
            out[0] = NearDay.ask(said, nearDay);
            return ask(31);
        }
        String frameIntent = Entry.intent(said);
        if (frameIntent.length() > 0) {
            out[0] = said;
            if (out.length > 1) out[1] = frameIntent;
            // the app hands the frame to the assistant, which asks when the sentence has no time or no
            // content in it (ListeningService.java:727) — «فكرني في معاد» is a question, not a reminder
            return acted(frameIntent, said, out);
        }
        Command local = CommandParser.parse(said);
        // THE GATES, in the app's own order (ListeningService.java:972 and :986). They were missing from this
        // mirror, so it reported the app acting on «ارن على طارق بكرة» and answering a volume question as a
        // command, for releases in which the app refused both. A mirror that does not read the gates is a number
        // about a different app (found 17 December, while checking the owner's review items on this path).
        // 1. a question about the volume is answered, never acted on
        if (StateAsk.volume(said)) { out[0] = said; return "STATE"; }

        // a day said with a letter wrong: the service offers the day it thinks he said and waits for a yes
        // (ListeningService, NearDay - main's decision, 21 December). The mirror asks the same question, so a sentence
        // this offer catches by mistake shows up in the measurement instead of only on the phone.
        // 2. a request with a time to come is not done now
        // a time inside the words of a message is part of the message, not when to send it: «قول لماما إني جاي
        // بكرة» is sent now (owner's decision, 17 December, after Muse's blind row)
        boolean timeInTheBody = local != null && local.type == Command.WA_MESSAGE
                && local.text != null && local.text.trim().length() > 0
                && (local.text.trim().split("\\s+").length >= 2 || startsWithContent(local.text))
                && NextTime.has(local.text);
        // a call with a time to come is the phone's to settle: the reading is a call, and whether it happens now or
        // becomes a reminder is decided on the phone (blind set six, T12; owner's three columns, 19 December)
        if (local != null && !timeInTheBody && NextTime.has(said) && NextTime.actsNow(local)) {
            // an app at a time to come is an offer, not a refusal: the service asks once per app and never opens it
            // by itself (ListeningService.java:1550, main's instruction 21 December). This mirror returned a flat
            // CANNOT here for a whole day, so the offer that already worked on the phone read as a refusal in every
            // number taken since - 38 of the eighth seed's asked rows. The mirror reproduces the service, not the
            // other way round.
            String laterApp = LaterOpen.app(local);
            if (laterApp.length() > 0) {
                out[0] = LaterOpen.offer(laterApp, LaterOpen.whenOf(said));
                return ask(32);
            }
            out[0] = "مش بعرف أعملها في وقت جاي — أعملها دلوقتي لو تحب";
            return local.type == Command.CALL ? "PHONE" : "CANNOT";
        }
        // the app's own guard: a parser command with a placeholder where its object should be is not confident
        boolean confident = local != null && !freeTextNeedsModel(local) && !Vague.noObject(local);
        String heard = said;
        if (confident) {
            out[0] = said;
            // the shipped order for a sentence the parser read completely: try to run it as parts first
            // (PlanRun.fromParts, ListeningService.java:745), then refuse it whole if it is two requests
            // (ListeningService.java:751), and only then run it as one command
            if (Split.parts(said, splitRead()).size() > 1) return "SPLIT";
            // the app answers a compound with a question, never silence: «ده طلبين: الأول … والتاني … — أعملهم
            // واحد واحد؟» (ListeningService.java:878). The mirror counted that as doing nothing (17 December)
            if (Split.compound(said)) { out[0] = Split.oneAtATime(Split.parts(said, splitRead())); return ask(33); }
            // the same two rules on the parser's own reading: a recipient that is nobody or is described, and a
            // message with nothing in it (owner's rules, 17 December). They sat only on the model's reading, so
            // «ابعت لسارة الجديدة» and «كلم سارة» went through here.
            if ((local.type == Command.CALL || local.type == Command.WA_MESSAGE) && !"OK".equals(recipientState(local))) {
                String st = recipientState(local);
                if ("ASK".equals(st)) out[0] = recipientLine(local);
                return st;
            }
            if ((local.type == Command.CALL || local.type == Command.WA_MESSAGE) && described(said)) { out[0] = Needs.ask(said); return ask(34); }
            // Runner.runNow has no POST handler: it says «مش فاهم الأمر», not silence and not a published post.
            if (local.type == Command.POST) {
                if (out.length > 1) out[1] = "POST";
                out[0] = Needs.ask(said);
                return ask(35);
            }
            return parserIntent(local, out);
        }
        // the app refuses two requests in one breath before any model is asked: asking about the whole
        // sentence is how half of what he asked gets done and the other half silently dropped
        if (Split.compound(said)) { out[0] = Split.oneAtATime(Split.parts(said, splitRead())); return ask(36); }
        if (correctorOn && cor != null) {
            String fixed = cor.correct(said);
            if (fixed != null && fixed.length() > 0 && Better.better(cor, said, fixed)) heard = fixed;
        }
        // money, a booking or a purchase: a hard gate before any model is asked (ListeningService.java:618)
        // the app refuses out loud here (ListeningService.java:1224, MoneyGuard.LINE): silence in the mirror said the
        // app did nothing where the phone says «ده مش حاجة التطبيق يعملها» (17 December)
        if (MoneyGuard.is(heard)) { out[0] = heard; return "CANNOT"; }
        out[0] = heard;
        String target = Hybrid.of(heard);
        Understanding.Guess tg = tr.guess(target);
        // the two answers that are not failures, handled before any other reading (ListeningService.java:549):
        // "say it again" and "I know it and this phone cannot do it". Neither may fall through to a guess.
        // the words themselves outrank a model that only said «I am not sure» (ListeningService.java:1104): a
        // sentence the calculator can work out is not a sentence he has to repeat
        if (tg != null && tg.score >= Understanding.ASK_FLOOR && "ASK".equals(tg.intent)
                && Signal.sure(Signal.intent(heard))) return acted(Signal.intent(heard), heard, out);
        if (tg != null && tg.score >= Understanding.ASK_FLOOR
                && ("ASK".equals(tg.intent) || "CANNOT".equals(tg.intent))) return tg.intent;
        // an empty intent is not a decision: the reading said «I am sure» and named nothing, and acting on nothing
        // made the mirror return an empty answer where the app says it did not understand (17 December:
        // «امتى التحديث الجديد» was the last wrong action on the full path)
        // a status with nothing to post is a question, not a post: the app asks «أنشر إيه؟» (decision 174)
        if (tg != null && tg.score >= Understanding.THRESHOLD && "STATUS".equals(tg.intent)
                && (local == null || local.type != Command.WA_STATUS || local.text == null || local.text.trim().length() == 0)) {
            out[0] = "أنشر إيه؟";
            return ask(37);
        }
        boolean decides = tg != null && tg.score >= Understanding.THRESHOLD
                && tg.intent != null && tg.intent.length() > 0
                && !"ASK".equals(tg.intent) && !"CANNOT".equals(tg.intent);
        if (decides) {
            // a second clause the app cannot read, sitting beside a request it can: refused whole
            if (Split.secondClause(said)) return "NOTHING";
            return acted(tg.intent, heard, out);
        }
        if (modelLive) {
            IntentModel.Guess g = rules.classify(target, 1000L);
            // the same question, from the rules model's reading: a status with nothing to post is «أنشر إيه؟», which
            // is what the app says in Runner.status now (decision 174)
            if (g.sure() && "STATUS".equals(g.intent)
                    && (local == null || local.type != Command.WA_STATUS || local.text == null || local.text.trim().length() == 0)) {
                out[0] = "أنشر إيه؟";
                return ask(38);
            }
            if (g.sure()) {
                if (Split.secondClause(said)) return "NOTHING";
                // the model was sure and named nothing: the app acts on nothing and ends at «مش فاهم الأمر», not at
                // silence (ListeningService.java:1525 falls through to runCommand and Runner's own line)
                return g.intent == null || g.intent.length() == 0 ? "ASK" : acted(g.intent, heard, out);
            }
        }
        // the second opinion from the words themselves, in the app's own order (ListeningService.java:1350): the
        // model knew but was not sure enough to say («احسبلي عشرين في تلاتة» is a sum at 0.30). This mirror did not
        // read it, so six calculation rows that the app answers were counted as refused (17 December, Muse's forty
        // lines: the largest cluster that "asked instead of acting" was this gap in the measure, not in the app).
        String sig = Signal.intent(heard);
        if (Signal.sure(sig)) return acted(sig, heard, out);
        // the end of the app's path is not silence: it says «مش فاهم» or «مش بعرف أعملها» (ListeningService.java:1161).
        // This one line is why the mirror's silence column was never the app's silence.
        out[0] = Needs.ask(said);
        return ask(39);
    }

    static String[] cells(String line) {
        String[] raw = line.split("\\|");
        List<String> o = new ArrayList<String>();
        for (int i = 1; i < raw.length; i++) o.add(raw[i].trim().replace("*", "").replace("`", ""));
        return o.toArray(new String[0]);
    }

    static String[] tok(String s) {
        String t = Normalize.of(s).replace('\u0649', '\u064a').trim();
        return t.length() == 0 ? new String[0] : t.split("\\s+");
    }

    static boolean same(String[] a, String[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) if (!a[i].equals(b[i])) return false;
        return true;
    }

    static boolean has(String[] hay, String needle) {
        for (int i = 0; i < hay.length; i++) if (hay[i].equals(needle)) return true;
        return false;
    }

    /** 0 = as meant, 1 = damaged (an already-right word came out different), 2 = changed, 3 = missed. */
    static int verdict(String said, String meant, String got) {
        String[] s = tok(said), m = tok(meant), o = tok(got);
        if (same(o, m)) return 0;
        String corrupted = null;
        for (int i = 0; i < s.length; i++) if (i >= m.length || !s[i].equals(m[i])) { corrupted = s[i]; break; }
        int damage = 0;
        for (int i = 0; i < o.length; i++) {
            if (has(m, o[i])) continue;
            if (corrupted != null && o[i].equals(corrupted)) continue;
            damage++;
        }
        if (damage > 0) return 1;
        if (corrupted != null && has(o, corrupted)) return 3;
        return 2;
    }

    /** The switches, loaded once, for the tests that measure the path rather than a function. */
    /**
     * The store the records path is measured against: one bill he still owes and one expense he already made. Fixed
     * on purpose - a pass whose store changes between runs is a number about the store.
     */
    static java.util.List<String> recordsStore() {
        java.util.List<String> rows = new java.util.ArrayList<String>();
        rows.add("expense\t5000\tمواصلات\t\t0\tصرفت ٥٠ مواصلات\t1700000000000");
        rows.add("bill\t30000\tالكهربا\t\t0\tفاتورة الكهربا ٣٠٠\t1700000000001");
        return rows;
    }

    public static void load() throws Exception {
        TextEngine tier = TextEngine.load("assets/words-sorted.tsv", "assets/bigrams-sorted.tsv",
                "assets/hot-words.tsv", "assets/hot-index.tsv");
        cor = Corrector.load("assets/lexicon-words.tsv", "assets/bigrams.tsv");
        cor.tier = tier;
        tr = new TrainedPath(IngobiaModel.load("assets/model.bin"));
        rules = new IntentModel(); rules.seed(1000L);
        KnownApps.load("assets/apps.tsv");
        loadBook();
        // the operation path asks the contact book whether a word is a person before it reads it as an operator, and
        // the mirror's book is its own name pool - so «ابعت ٢ رسايل لزايد ٣ مرات» is decided the same way here and
        // on the phone (the release gate, 21 December)
        Calc.people(new Calc.People() {
            public boolean isPerson(String w) { return ShippedPath.isPerson(w); }
        });
    }

    public static void main(String[] a) throws Exception {
        load();

        List<String> his = new ArrayList<String>();
        for (String line : Files.readAllLines(Paths.get("data/his-correct.tsv"), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            his.add(line.split("\t", -1)[0]);
        }
        List<String[]> ext = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get(EXTERNAL), StandardCharsets.UTF_8)) {
            String l = line.trim();
            if (!l.startsWith("|")) continue;
            String[] c = cells(l);
            if (c.length < 8 || !c[0].matches("[0-9]+")) continue;
            ext.add(new String[]{c[2], c[3]});
        }

        System.out.println("config                      his65 damaged  his65 acted   ext40 as-meant  ext40 no-damage");
        boolean[][] cfgs = {{false, false}, {true, false}, {false, true}, {true, true}};
        for (int k = 0; k < cfgs.length; k++) {
            boolean con = cfgs[k][0], live = cfgs[k][1];
            int damaged = 0, acted = 0;
            for (int i = 0; i < his.size(); i++) {
                String[] out = new String[1];
                String what = act(his.get(i), con, live, out);
                if (!out[0].equals(his.get(i))) damaged++;
                if (!"NOTHING".equals(what)) acted++;
            }
            int asMeant = 0, noDamage = 0;
            for (int i = 0; i < ext.size(); i++) {
                String[] out = new String[1];
                act(ext.get(i)[0], con, live, out);
                int v = verdict(ext.get(i)[0], ext.get(i)[1], out[0]);
                if (v == 0) asMeant++;
                if (v != 1) noDamage++;
            }
            System.out.println((con ? "corrector ON  " : "corrector off ") + " " + (live ? "model_live ON " : "model_live off")
                    + "   " + damaged + " / " + his.size() + "      " + acted + " / " + his.size()
                    + "       " + asMeant + " / " + ext.size() + "          " + noDamage + " / " + ext.size());
        }

        List<String[]> taught = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get("data/taught.tsv"), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t", -1);
            if (f.length >= 2) taught.add(new String[]{f[0].trim(), f[1].trim()});
        }
        System.out.println();
        System.out.println("taught 172, corrector on   right acted  wrong acted  asked or nothing");
        boolean[] lives = {false, true};
        for (int k = 0; k < lives.length; k++) {
            int right = 0, wrong = 0, nothing = 0;
            for (int i = 0; i < taught.size(); i++) {
                String[] out = new String[1];
                String what = act(taught.get(i)[1], true, lives[k], out);
                // "ASK" is the app asking for the missing part instead of acting: it is not a wrong act, and
                // it is not the command either, so it is counted apart from both
                if ("NOTHING".equals(what) || "ASK".equals(what)) nothing++;
                else if (what.equals(taught.get(i)[0])) right++;
                else wrong++;
            }
            System.out.println((lives[k] ? "model_live ON " : "model_live off") + "           " + right + " / " + taught.size()
                    + "       " + wrong + "          " + nothing);
        }

        List<String[]> held = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get("data/corpus/heldout.tsv"), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t", -1);
            if (f.length >= 3) held.add(new String[]{f[0].trim(), f[1].trim(), f[2].trim()});
        }
        System.out.println();
        System.out.println("heldout " + held.size() + ", corrector on   right  wrong  asked  nothing   (by kind below)");
        for (int k = 0; k < lives.length; k++) {
            int right = 0, wrong = 0, nothing = 0, asked = 0;
            java.util.Map<String, int[]> byKind = new java.util.TreeMap<String, int[]>();
            for (int i = 0; i < held.size(); i++) {
                String[] out = new String[1];
                String what = act(held.get(i)[2], true, lives[k], out);
                int[] b = byKind.get(held.get(i)[0]);
                if (b == null) { b = new int[3]; byKind.put(held.get(i)[0], b); }
                // a compound sentence is handled correctly either by running both halves ("SPLIT") or by
                // refusing it whole ("NOTHING"); what must never happen is acting on it as one request
                if ("compound".equals(held.get(i)[0])) {
                    if ("NOTHING".equals(what) || "SPLIT".equals(what)) { right++; b[0]++; }
                    else { wrong++; b[1]++; System.out.println("    ACTED AS ONE: " + held.get(i)[2] + " -> " + what); }
                    continue;
                }
                if ("ASK".equals(what)) { asked++; b[2]++; }
                else if ("NOTHING".equals(what)) { nothing++; b[2]++; }
                else if (what.equals(held.get(i)[1])) { right++; b[0]++; }
                else { wrong++; b[1]++; }
            }
            System.out.println((lives[k] ? "model_live ON " : "model_live off") + "   " + right + "   " + wrong + "   " + asked + "   " + nothing);
            for (java.util.Map.Entry<String, int[]> e : byKind.entrySet()) {
                int[] b = e.getValue();
                System.out.println("    " + e.getKey() + ": right " + b[0] + ", wrong " + b[1] + ", nothing " + b[2]);
            }
        }
    }
}
