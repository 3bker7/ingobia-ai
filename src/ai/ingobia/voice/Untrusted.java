package ai.ingobia.voice;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/**
 * The words the lexicon has as words but which only exist because our own corpus damaged a real one.
 *
 * <p>Why this exists, measured 13 December 2026: the corrector's largest single blocker was not a shape it
 * could not understand, it was the known-word gate. A token with a corpus count of three or more is never
 * rewritten, so a misspelling that our own generator produced often enough became a word, and the corrector then
 * defended it: وتساب (4), واتسب (8), فيسبك (6), يوتوب (6), واتسا (11), and the run-together forms the generator
 * makes on purpose to teach the splitter, which the lexicon absorbed as words: ابعتواتس (37), كلممحمود (6),
 * افتحفيسبوك (7). Seventeen of the nineteen in-reach misses in `MistakeTest` were this, not the algorithm.
 *
 * <p>What this class is not: a second lexicon and not a deletion. The word stays in the lexicon and keeps its
 * count, so the sentence score still sees it and nothing else about the engine moves. All that changes is one
 * gate: a token on this list is not treated as "known, leave it alone", so the ordinary repair path gets its
 * turn. If the repair does not clear its own bar, the token still comes through exactly as it was heard.
 *
 * <p>Two rules keep it honest. The list is a file (`assets/untrusted.tsv`), one token and its reason per line,
 * so every entry says why it is there. And the list is loaded by the caller: if nothing loads it, `has` is false
 * for everything and the engine behaves exactly as it does today, which is the safe direction for a failure.
 *
 * <p>Deliberately small. A word that is merely rare is not on this list: Arabic has real forms one letter apart
 * from other real forms («تبعت» and «ابعت», «دلوقي» and «دلوقتي», «وتنساش» and «ومتنساش»), and untrusting one of
 * those would make the corrector rewrite something he actually said. An entry belongs here only when it is a
 * misspelling or two words run together with no other reading.
 */
public final class Untrusted {

    private static final Set<String> WORDS = new HashSet<String>();
    private static int lines = 0;

    private Untrusted() { }

    /** Reads `token TAB reason` lines. Anything malformed is skipped rather than guessed at. */
    public static synchronized void load(File f) {
        WORDS.clear();
        lines = 0;
        if (f == null || !f.exists()) return;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(
                    new FileInputStream(f), StandardCharsets.UTF_8));
            try {
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.length() == 0 || line.charAt(0) == '#') continue;
                    int tab = line.indexOf('\t');
                    String w = (tab > 0 ? line.substring(0, tab) : line).trim();
                    if (w.length() == 0 || w.indexOf(' ') >= 0) continue;
                    WORDS.add(IngobiaModel.norm(w));
                    lines++;
                }
            } finally {
                r.close();
            }
        } catch (Throwable t) {
            // a list that cannot be read leaves nothing untrusted, which is exactly today's behaviour
            WORDS.clear();
            lines = 0;
        }
    }

    /** Whether this token is on the list. False for everything until a list is loaded. */
    public static boolean has(String token) {
        if (token == null || WORDS.isEmpty()) return false;
        return WORDS.contains(IngobiaModel.norm(token));
    }

    public static int size() { return WORDS.size(); }

    /** How many lines the file had, for the log line that says the list was read. */
    public static int lines() { return lines; }

    public static void clear() {
        WORDS.clear();
        lines = 0;
    }
}
