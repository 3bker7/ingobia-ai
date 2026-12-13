import ai.ingobia.voice.DigitBind;
import ai.ingobia.voice.DigitLine;
import ai.ingobia.voice.DigitNet;
import ai.ingobia.voice.Digits;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * The rule that makes a number safe to store: two readers, the same place on the page, and nothing taken unless
 * they agree.
 *
 * The picture is a real held-out crop and the digit reading is the real reader. The words are what the Arabic
 * engine would hand over: a box with text in it. That is the only part this test states rather than measures,
 * because the engine itself only runs on the phone.
 */
public final class DigitBindTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : "test/fixtures/digitline";
        DigitNet net = load();
        BufferedImage img = ImageIO.read(new File(dir, "held-000005.png"));
        if (img == null) {
            System.out.println("FAIL: cannot read the fixture");
            System.out.println("FAILED 1");
            System.exit(1);
        }
        int w = img.getWidth();
        int h = img.getHeight();
        byte[] gray = gray(img);

        DigitLine.Read read = DigitLine.read(net, gray, w, h);
        System.out.println("  the reader says " + read + " on a " + w + " by " + h + " crop");

        DigitBind.Word number = new DigitBind.Word(read.text, 0, 0, w - 1, h - 1);
        DigitBind.Word total = new DigitBind.Word("الإجمالي", w + 10, 4, w + 120, h - 4);

        // 1. the two readers say the same thing: it is taken, and the record says both produced it
        List<DigitBind.Word> agree = new ArrayList<DigitBind.Word>();
        agree.add(total);
        agree.add(new DigitBind.Word(read.text, 0, 0, w - 1, h - 1));
        DigitBind.Read both = DigitBind.bind(net, gray, w, h, agree);
        check("both readers agree", both.ok && "both".equals(both.source) && !both.western.isEmpty(),
                both.toString());

        // 2. the engine writes the same amount in Arabic-Indic digits: still agreement, still taken
        List<DigitBind.Word> indic = new ArrayList<DigitBind.Word>();
        indic.add(total);
        indic.add(new DigitBind.Word(Digits.toIndic(both.western), 0, 0, w - 1, h - 1));
        DigitBind.Read indicRead = DigitBind.bind(net, gray, w, h, indic);
        check("the same amount in Arabic-Indic digits is the same amount",
                indicRead.ok && indicRead.western.equals(both.western), indicRead.toString());

        // 3. the two disagree: nothing is taken, and the question carries both readings
        List<DigitBind.Word> differ = new ArrayList<DigitBind.Word>();
        differ.add(total);
        differ.add(new DigitBind.Word("999.99", 0, 0, w - 1, h - 1));
        DigitBind.Read clash = DigitBind.bind(net, gray, w, h, differ);
        check("a disagreement is not stored", !clash.ok && clash.western.isEmpty()
                && "ask-both".equals(clash.source) && clash.ask.contains("999.99"), clash.toString());

        // 4. no total word on the page: nothing is taken, even though a number was found
        List<DigitBind.Word> noAnchor = new ArrayList<DigitBind.Word>();
        noAnchor.add(new DigitBind.Word(read.text, 0, 0, w - 1, h - 1));
        DigitBind.Read lost = DigitBind.bind(net, gray, w, h, noAnchor);
        check("no total word means a question", !lost.ok && "ask-none".equals(lost.source)
                && !lost.ask.isEmpty(), lost.toString());

        // 5. a number on another line, or far away, does not belong to the total
        List<DigitBind.Word> far = new ArrayList<DigitBind.Word>();
        far.add(new DigitBind.Word("الإجمالي", 5000, 4, 5120, h - 4));
        far.add(number);
        DigitBind.Read distant = DigitBind.bind(net, gray, w, h, far);
        check("a number that far from the word is not its number",
                !distant.ok && "ask-none".equals(distant.source), distant.toString());

        // 6. the engine read a number and the digit reader refused it: still a question, never the engine alone
        List<DigitBind.Word> onlyEngine = new ArrayList<DigitBind.Word>();
        onlyEngine.add(total);
        onlyEngine.add(new DigitBind.Word("240.50", 0, 0, w - 1, h - 1));
        DigitBind.Read engineOnly = DigitBind.bind(net, gray, w, h, onlyEngine);
        // The engine says 240.50 over a crop the digit reader read as something else. Whether the reader refused
        // it or read it as another number, the answer is the same: no amount is stored from one reader alone.
        check("the engine alone is not trusted with money", !engineOnly.ok && engineOnly.western.isEmpty()
                && ("ask-engine".equals(engineOnly.source) || "ask-both".equals(engineOnly.source)),
                engineOnly.toString());

        // 7. the amount shapes a bill prints, and the ones it does not
        String[][] shapes = {
            {"240.50", "240.50"}, {"٢٤٠٫٥٠", "240.50"}, {"59,958", "59958"}, {"١٬٢٣٤٫٥", "1234.5"},
            {"240", "240"}, {"٢4", null}, {"1,2", null}, {"ج.م", null}, {"240.505", null}, {"", null},
        };
        for (String[] row : shapes) {
            String got = DigitBind.amount(row[0]);
            check("amount \"" + row[0] + "\" is " + (row[1] == null ? "refused" : row[1]),
                    row[1] == null ? got == null : row[1].equals(got), String.valueOf(got));
        }

        // 8. the picture route with both readers: agreement confirms the amount the text produced
        ai.ingobia.voice.PictureRead.Result confirmed = ai.ingobia.voice.PictureRead.readBound(
                "شركة الكهرباء\nالإجمالي " + both.western + "\nتاريخ 25/12/2026", both,
                System.currentTimeMillis());
        check("agreement confirms the amount the text already produced", confirmed.ok(), confirmed.reason);

        // 9. agreement on a number the text did not turn into a record is a question, not an invented line
        ai.ingobia.voice.PictureRead.Result noKind = ai.ingobia.voice.PictureRead.readBound(
                "شركة الكهرباء\nشكرا لتعاملكم معنا", both, System.currentTimeMillis());
        check("agreement alone does not invent a record", !noKind.ok()
                && ai.ingobia.voice.PictureRead.ASK_BOUND.equals(noKind.reason), noKind.reason);

        // 10. a disagreement reaches the screen as his question
        ai.ingobia.voice.PictureRead.Result ask = ai.ingobia.voice.PictureRead.readBound(
                "شركة الكهرباء\nالإجمالي " + both.western, clash, System.currentTimeMillis());
        check("a disagreement asks him", !ask.ok() && clash.ask.equals(ask.reason), ask.reason);

        // 11. the unit: a printed amount becomes piastres
        check("240.50 is 24050 piastres", ai.ingobia.voice.PictureRead.piastresOf("240.50") == 24050L,
                String.valueOf(ai.ingobia.voice.PictureRead.piastresOf("240.50")));

        // 12. the net packed into the app is the net that was trained, byte for byte
        byte[] packed = Files.readAllBytes(Paths.get("assets/digit-net.bin"));
        byte[] trained = Files.readAllBytes(Paths.get("app-libs/digit-net.bin"));
        check("the packed net is the trained net", java.util.Arrays.equals(packed, trained),
                packed.length + " vs " + trained.length + " bytes");

        System.out.println("DigitBindTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.out.println("FAILED " + failed);
            System.exit(1);
        }
    }

    private static void check(String what, boolean ok, String detail) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("  FAIL: " + what + " -> " + detail);
        }
    }

    private static byte[] gray(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        byte[] out = new byte[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xff;
                int g = (rgb >> 8) & 0xff;
                int b = rgb & 0xff;
                out[y * w + x] = (byte) ((r * 299 + g * 587 + b * 114) / 1000);
            }
        }
        return out;
    }

    private static DigitNet load() throws Exception {
        byte[] blob = Files.readAllBytes(Paths.get("app-libs/digit-net.bin"));
        String json = new String(Files.readAllBytes(Paths.get("app-libs/digit-net.bin.json")),
                StandardCharsets.UTF_8);
        return DigitNet.fromJson(blob, json);
    }
}
