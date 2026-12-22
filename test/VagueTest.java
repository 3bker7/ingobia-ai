import ai.ingobia.voice.Command;
import ai.ingobia.voice.IntentRoute;
import ai.ingobia.voice.MoneyGuard;
import ai.ingobia.voice.Split;
import ai.ingobia.voice.Vague;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Two shapes that must never be acted on: a request with a placeholder where the thing should be, and two
 * requests in one breath.
 *
 * <p>The first: «دور على حاجة», «كلم حد», «افتح برنامج» are grammatically complete and mean nothing. Acting on
 * them opens a search for the word «حاجة» or looks up a contact called «حد», and he sees the app do something
 * wrong with a sentence he never finished. The answer is the question.
 *
 * <p>The second: «ابعت رسالة لطارق وافتح الانستجرام» is two requests. Running it as one does half of what he
 * asked and drops the other half without telling him, which is the worst failure in the app because it looks
 * like success.
 */
public class VagueTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static List<String[]> rows(String path, String kind) throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8)) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t", -1);
            if (f.length >= 3 && (kind == null || kind.equals(f[0].trim()))) {
                out.add(new String[]{f[0].trim(), f[1].trim(), f[2].trim()});
            }
        }
        return out;
    }

    public static void main(String[] a) throws Exception {
        // the placeholders: a request with no thing in it asks, and one with a thing acts
        String[] vague = {"دور على حاجة", "دور على حاجه", "ابحث عن", "كلم حد", "افتح برنامج", "شغل حاجة",
                "شغل التطبيق", "اكتب حاجة", "وريني", "حط", "سجل حاجة"};
        for (int i = 0; i < vague.length; i++) t(Vague.of(vague[i]), "no thing in it: «" + vague[i] + "»");
        String[] real = {"دور على قهوة", "ابحث عن فطار", "كلم محمود", "افتح الانستجرام", "شغل النور",
                "اكتب ملاحظة اشتري اللبن", "افتح الواتساب", "بعت رسالة لمحمود"};
        for (int i = 0; i < real.length; i++) t(!Vague.of(real[i]), "a real thing in it: «" + real[i] + "»");

        // the model's intent for a placeholder must not become a command
        t(IntentRoute.from("SEARCH", "ابحث عن") == null, "«ابحث عن» does not become a search");
        t(IntentRoute.from("SEARCH", "دور على حاجة") == null, "«دور على حاجة» does not become a search");
        t(IntentRoute.from("OPEN", "افتح برنامج") == null, "«افتح برنامج» does not open a program");
        Command search = IntentRoute.from("SEARCH", "دور على قهوة");
        t(search != null && search.target.contains("قهوة"), "a real search still goes ahead");
        Command open = IntentRoute.from("OPEN", "افتح الانستجرام");
        t(open != null && open.target.contains("الانستجرام"), "a real app still opens");

        // every compound sentence in the held-out set is either split or refused whole, never run as one
        List<String[]> compound = rows("data/corpus/heldout.tsv", "compound");
        t(compound.size() > 0, "the compound rows are there to test: " + compound.size());
        int actedAsOne = 0;
        for (int i = 0; i < compound.size(); i++) {
            String s = compound.get(i)[2];
            boolean handled = Split.compound(s) || Split.parts(s).size() > 1;
            if (!handled) {
                actedAsOne++;
                System.out.println("BAD  would run as one: «" + s + "»");
            }
        }
        t(actedAsOne == 0, "zero compound sentences run as one request, of " + compound.size());

        // money, a booking or a purchase is never a message, a note or a search
        String[] money = {"ابعت فلوس لحد", "ابعت رسالة على الايميل", "اطلب اكل من بره", "احجز دكتور",
                "ادفع الاشتراك", "حول مبلغ لمحمود", "اشحن الكارت"};
        for (int i = 0; i < money.length; i++) t(MoneyGuard.is(money[i]), "money is refused: «" + money[i] + "»");
        String[] notMoney = {"ابعت رسالة لمحمود", "دور على فطار", "سجلها عندك دفع الميه",
                "كلم محمود", "افتح الانستجرام"};
        for (int i = 0; i < notMoney.length; i++) t(!MoneyGuard.is(notMoney[i]), "not money, not refused: «" + notMoney[i] + "»");

        // and the guard is on the path, before any model is asked, or it is a rule nobody runs
        String service = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/ListeningService.java")),
                StandardCharsets.UTF_8);
        int guardAt = service.indexOf("MoneyGuard.is(");
        int actAt = service.indexOf("run(fromModel)");
        int localAt = service.indexOf("runCommand(local)");
        t(guardAt > 0, "the money guard is called in the service");
        t(guardAt > 0 && actAt > 0 && guardAt < actAt, "and it is called before anything the model proposed runs");
        t(guardAt > 0 && localAt > 0 && guardAt < localAt, "and before a locally parsed command runs");
        t(service.contains("MoneyGuard.LINE"), "and the refusal is said out loud, not silent");

        // a carrying word inside the request is not the thing he asked for: the front-only skip let the «من» in
        // «شغل حاجة من التطبيقات» count as an object, the model read OPEN and the phone opened a program called that
        // (phone corpus row 30, 22 December - the last wrong row of the «ask» family on the device)
        t(Vague.of("شغل حاجة من التطبيقات"), "a preposition inside a placeholder sentence does not make it a request");
        t(Vague.of("شغل حاجة"), "and the short form still asks");
        t(Vague.of("افتح البرنامج"), "and a placeholder behind a verb still asks");
        t(!Vague.of("شغل الواتساب"), "a real name is still a request");
        t(!Vague.of("دور على قهوة"), "and a real object after a preposition is still a request");

        // not this sentence only: no carrying word may be read as the thing he asked for
        String[] carry = Vague.carryingWords();
        int refused = 0;
        for (int i = 0; i < carry.length; i++) {
            String w = carry[i];
            boolean noObject = Vague.word(w) && Vague.of("شغل " + w) && Vague.of("شغل حاجة " + w)
                    && Vague.of("ابحث " + w + " حاجة");
            if (noObject) refused++;
            else System.out.println("BAD  a carrying word read as an object: «" + w + "»");
        }
        t(refused == carry.length, "all " + carry.length + " carrying words are refused as an object, not just «من»");
        t(!Vague.word("الواتساب") && !Vague.of("شغل الواتساب"), "and a real name is still an object");

        // main, 22 December: an open whose target names nothing asks BEFORE it opens. «شغل حاجة من التطبيقات» was
        // answered OPEN_APP by the parser and the door ran it while the model was still unsure.
        String[] vague2 = {"شغل حاجة من التطبيقات", "افتح برنامج", "شغل التطبيق", "دور على حاجة", "كلم حد", "ابعت رسالة"};
        int guarded = 0;
        for (int i = 0; i < vague2.length; i++) {
            ai.ingobia.voice.Command c = ai.ingobia.voice.CommandParser.parse(vague2[i]);
            boolean ok = c == null || c.type == Command.UNKNOWN || Vague.noObject(c);
            if (ok) guarded++;
            else System.out.println("BAD  an empty target is actable: «" + vague2[i] + "» -> " + c.typeName() + " «" + c.target + "»");
        }
        t(guarded == vague2.length, "every sentence with a placeholder target is caught before it acts (" + guarded + "/" + vague2.length + ")");
        t(service.contains("Vague.noObject(chosen)"), "and the service asks before it opens one");
        String runner = new String(Files.readAllBytes(Paths.get("src/ai/ingobia/voice/Runner.java")),
                StandardCharsets.UTF_8);
        t(runner.contains("MoneyGuard.is(c.raw)") && runner.contains("أبعت إيه؟"),
                "and the send gate sits at the one place a message leaves");

        System.out.println(bad == 0 ? "VagueTest: all passed" : "VagueTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
