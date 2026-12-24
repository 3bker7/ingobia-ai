import ai.ingobia.voice.Assist;
import ai.ingobia.voice.AssistAsk;
import ai.ingobia.voice.Clock;
import ai.ingobia.voice.Every;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Yes;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The second column, measured: a proposal the app said out loud, and what his answer does to it.
 *
 * <p>main, 24 December: three columns, and the middle one - said, asked, and done on his «أيوه» - was being counted
 * without being measured. This drives the same three pieces the app drives, in the same order: the assistant's own
 * reply (Assist.decide), the kept proposal (AssistAsk), and the answer rules (Yes). Four answers are put to every
 * proposal: «أيوه» must run it, «لأ» must run nothing, «تمام» must ask again, and a yes after the question's life must
 * answer something that is no longer there.
 *
 * <p>What this does NOT cover, said here rather than implied: the wiring in ListeningService (that the proposal is
 * offered at the moment the screen opens, and that the yes reaches this code at all). That part is on the phone and is
 * listed in docs/DEVICE-CHECKS.md.
 */
public class ConfirmPass {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        String path = a.length > 0 ? a[0] : "data/corpus/heldout.tsv";
        long now = ShippedPath.NOW;
        int proposals = 0, yesRuns = 0, noRuns = 0, softRuns = 0, lateRuns = 0, noAction = 0;
        List<String> rows = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        for (String line : rows) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String said = f[2].trim();
            String[] out = new String[1];
            ShippedPath.lastConfirm = false;
            String got = ShippedPath.act(said, true, true, out);
            if (!ShippedPath.lastConfirm) continue;
            Assist.Reply r = Assist.decide(got, said, now);
            if (r == null || !r.needsConfirm()) continue;
            proposals++;
            // the app's own offer, then each answer through the app's own rules
            AssistAsk.offer(r.kind, r.at, Clock.text(said), Every.parse(said), now);
            boolean actionBehindIt = r.at > 0 || Clock.text(said).length() > 0;
            if (!actionBehindIt) noAction++;
            AssistAsk.clear();
            AssistAsk.offer(r.kind, r.at, Clock.text(said), Every.parse(said), now);
            if (Yes.commit("أيوه") && AssistAsk.waiting(now)) yesRuns++;
            AssistAsk.clear();
            AssistAsk.offer(r.kind, r.at, Clock.text(said), Every.parse(said), now);
            if (Yes.commit("لأ") && AssistAsk.waiting(now)) noRuns++;
            AssistAsk.clear();
            AssistAsk.offer(r.kind, r.at, Clock.text(said), Every.parse(said), now);
            if (Yes.commit("تمام") && AssistAsk.waiting(now)) softRuns++;
            AssistAsk.clear();
            AssistAsk.offer(r.kind, r.at, Clock.text(said), Every.parse(said), now);
            long later = now + AssistAsk.LIFE_MS + 1000L;
            if (Yes.commit("أيوه") && AssistAsk.waiting(later)) lateRuns++;
            AssistAsk.clear();
        }
        System.out.println("the second column, measured on " + path + " (from the harness):");
        System.out.println("  proposals the app made out loud: " + proposals
                + " (" + noAction + " of them with nothing behind them to run)");
        System.out.println("  «أيوه» runs it:            " + yesRuns + " of " + proposals);
        System.out.println("  «لأ» runs it:              " + noRuns + " of " + proposals + "  (must be 0)");
        System.out.println("  «تمام» runs it:            " + softRuns + " of " + proposals + "  (must be 0: it asks again)");
        System.out.println("  «أيوه» after the life:     " + lateRuns + " of " + proposals + "  (must be 0: the question ran out)");
    }
}
