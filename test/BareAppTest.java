import ai.ingobia.voice.AppNames;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A bare app name is a request, and it has to be one for every app on the phone, not just the one he noticed.
 *
 * <p>Row 32 found the gap: «يوتيوب» on its own, with no verb in front of it, was the one command the rules missed
 * out of the 172 the app teaches. That is how a person asks for an app, and the name was already in the table, so
 * the fix is the parser asking the table when nothing else matched.
 *
 * <p>This test does not check that one word. It walks every app name in the shipped table and asserts the same
 * shape for all of them, then asserts the two things that would make the rule dangerous if it were written
 * loosely: with no table loaded the parser must answer nothing rather than guess, and a name inside a longer
 * sentence must not become a bare-name command.
 */
public class BareAppTest {

    static int pass = 0, fail = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fail++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] a) throws Exception {
        Set<String> names = new LinkedHashSet<String>();
        for (String line : Files.readAllLines(Paths.get("assets/apps.tsv"), StandardCharsets.UTF_8)) {
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (f.length < 2) continue;
            String arabic = f[1].trim();
            if (f[0].trim().length() == 0 || arabic.length() < 2 || arabic.indexOf(' ') >= 0) continue;
            names.add(arabic);
        }
        List<String> all = new ArrayList<String>(names);
        ok("the table has names to walk", all.size() >= 20);

        CommandParser.setAppNames(null);
        ok("with no table, a bare name stays unknown",
                CommandParser.parse("يوتيوب").type == Command.UNKNOWN);

        AppNames table = AppNames.load("assets/apps.tsv", "assets/app-ambiguous.tsv");
        CommandParser.setAppNames(table);

        int tried = 0, opened = 0;
        List<String> missed = new ArrayList<String>();
        for (int i = 0; i < all.size(); i++) {
            String name = all.get(i);
            AppNames.Answer answer = table.find(name);
            if (!answer.found()) continue;
            tried++;
            Command c = CommandParser.parse(name);
            boolean isOpen = c.type == Command.OPEN_APP && name.equals(c.target == null ? "" : c.target.trim());
            if (isOpen) opened++;
            else missed.add(name + " -> type " + c.type);
        }
        ok("every app name in the table opens when said alone (" + opened + " of " + tried + ")", missed.isEmpty());
        for (int i = 0; i < missed.size() && i < 10; i++) System.out.println("  MISSED " + missed.get(i));

        ok("«يوتيوب» alone is a request to open it", CommandParser.parse("يوتيوب").type == Command.OPEN_APP);

        Command verb = CommandParser.parse("افتح واتساب");
        ok("a verb still decides the sentence", verb.type == Command.OPEN_APP);
        ok("and the target is what he named", verb.target != null && verb.target.indexOf("واتساب") >= 0);
        ok("a name is not a command inside a longer sentence",
                CommandParser.parse("ابعت رسالة لمحمود").type != Command.OPEN_APP);
        ok("a word that is not an app stays unknown", CommandParser.parse("محمود").type == Command.UNKNOWN);
        ok("a greeting stays unknown", CommandParser.parse("صباح الخير").type == Command.UNKNOWN);

        CommandParser.setAppNames(null);
        System.out.println("BareAppTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
