package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * One sentence, two commands. «افتح واتساب وبعدين ابعت لمحمود» is split only where both halves are
 * commands the app already knows: a split that leaves half a sentence behind is not a split.
 */
public final class Split {

    /** The joiners he actually says, longest first so «وبعدين» is not read as «و». */
    private static final String[] JOINERS = {"وبعد كده", "وبعدين", "بعد كده", "بعدين", "ثم", "و"};

    private Split() { }

    /** The parts of the sentence that are each a known command, or just the whole sentence. */
    public static List<String> parts(String said) {
        List<String> out = new ArrayList<String>();
        String s = said == null ? "" : said.trim();
        if (s.length() == 0) return out;
        // «و» sticks to the next word («وانشر»), so it is tried on the letter itself
        for (int i = 1; i < s.length() - 1; i++) {
            if (s.charAt(i) != 'و') continue;
            if (s.charAt(i - 1) != ' ') continue;
            String left = s.substring(0, i).trim();
            String right = s.substring(i + 1).trim();
            if (known(left) && known(right)) {
                out.addAll(parts(left));
                out.addAll(parts(right));
                return out;
            }
        }
        for (int j = 0; j < JOINERS.length; j++) {
            String joiner = JOINERS[j];
            int at = s.indexOf(" " + joiner + " ");
            while (at > 0) {
                String left = s.substring(0, at).trim();
                String right = s.substring(at + joiner.length() + 2).trim();
                if (known(left) && known(right)) {
                    out.addAll(parts(left));
                    out.addAll(parts(right));
                    return out;
                }
                at = s.indexOf(" " + joiner + " ", at + 1);
            }
        }
        out.add(s);
        return out;
    }

    private static boolean known(String text) {
        return text.length() > 0 && CommandParser.parse(text).type != Command.UNKNOWN;
    }
}
