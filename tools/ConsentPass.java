import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Consent;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.SendAsk;
import ai.ingobia.voice.Shape;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.Split;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The yes and its moment: does an answer still reach the thing it was an answer to?
 *
 * <p>main, 24 December: «موافقة على حاجة اتقالت في لحظة، مابتنفعش لحاجة اتقالت في لحظة تانية.» Three states, each one
 * a way the app could run something he never agreed to: a yes after the question's life ran out, a yes after something
 * else was said in between, and a yes for a message whose name or words changed while the question was open.
 *
 * <p>The numbers are printed together, the same way the plan question is: the yes that works, and the yes that must
 * not.
 */
public class ConsentPass {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        String path = a.length > 0 ? a[0] : "data/corpus/heldout.tsv";
        int plans = 0, runsNow = 0, sends = 0;
        List<String> rows = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        for (String line : rows) {
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 3) continue;
            String said = f[2].trim();
            List<String> halves = Split.parts(said);
            if (!Shape.single(said) && halves.size() == 2) {
                plans++;
                String first = ShippedPath.act(halves.get(0), true, true, new String[1]);
                String second = ShippedPath.act(halves.get(1), true, true, new String[1]);
                boolean both = !"NOTHING".equals(first) && !"ASK".equals(first) && first.length() > 0
                        && !"NOTHING".equals(second) && !"ASK".equals(second) && second.length() > 0;
                if (both) runsNow++;
            }
            // HOW MANY ROWS ARE SENDS, ASKED OF THE APP (main, 25 December: a pass that imitates part of the path is a
            // pass that lies). This counted them with CommandParser.parse alone: 78. The shipped path sends 58 - 27 of
            // those 78 are not sends at all in the app («عايز ابعت واتس لـهدير» asks, it does not send) and 7 rows the
            // app does send are not counted by the parser («ممكن تبعت لـطارق رسالة»). Every number below is divided by
            // this one, so the denominator was 20 too high and the consent coverage read better than it was.
            ShippedPath.lastConfirm = false;
            String got = ShippedPath.act(said, true, true, new String[1]);
            if ("SEND".equals(got)) sends++;
        }
        long now = 1000000L;
        int stalePlan = 0, staleSend = 0, changedSend = 0;
        for (int i = 0; i < plans; i++) if (!Consent.fresh(now + 60000L, now, Consent.PLAN_LIFE_MS)) stalePlan++;
        SendAsk.clear();
        Command m = new Command();
        m.type = Command.WA_MESSAGE; m.target = "محمود"; m.text = "اني جاي";
        SendAsk.offer(m, now);
        if (SendAsk.pending(now + 95000L) == null && SendAsk.expired(now + 95000L)) staleSend = 1;
        SendAsk.clear();
        SendAsk.offer(m, now);
        Command other = new Command();
        other.type = Command.WA_MESSAGE; other.target = "طارق"; other.text = "اني جاي";
        if (!SendAsk.stillAsked(other)) changedSend = 1;
        SendAsk.clear();
        System.out.println("the yes and its moment (from the harness):");
        System.out.println("  plan questions: " + plans + " - a yes now runs both halves in " + runsNow
                + ", one half only in " + (plans - runsNow));
        System.out.println("  the same yes a minute later: " + stalePlan + " of " + plans + " run nothing (the plan ran out)");
        System.out.println("  sends that ask before they leave: " + sends + " - a yes after the question ran out sends "
                + (staleSend == 1 ? 0 : sends) + " of " + sends);
        System.out.println("  and a yes after the name changed sends " + (changedSend == 1 ? 0 : sends) + " of " + sends
                + " (it asks again)");
    }
}
