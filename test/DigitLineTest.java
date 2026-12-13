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
 * The digit reader, on crops it never trained on: real PNG files from the held-out set, whose fonts are not in the
 * training families at all. Every number here is read by the same code the app would run.
 *
 * Two numbers are printed and both matter: how many whole numbers came out exactly right, and how many single
 * glyphs did. The second is the one that says whether the net replay in Java is the net that was trained; if the
 * replay were wrong, glyph accuracy would collapse to chance rather than sit near the 89.48% the training run
 * measured.
 */
public final class DigitLineTest {

    private static int fails = 0;

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : "test/fixtures/digitline";
        DigitNet net = load();
        List<String[]> rows = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get(dir, "expected.tsv"), StandardCharsets.UTF_8)) {
            if (line.trim().isEmpty()) {
                continue;
            }
            rows.add(line.split("\t"));
        }
        if (rows.isEmpty()) {
            System.out.println("FAIL: no fixtures in " + dir);
            System.exit(1);
        }
        int exact = 0;
        int glyphs = 0;
        int glyphsRight = 0;
        int refused = 0;
        StringBuilder wrong = new StringBuilder();
        for (String[] row : rows) {
            String name = row[0];
            String want = Digits.toWestern(row[1]);
            BufferedImage img = ImageIO.read(new File(dir, name));
            if (img == null) {
                System.out.println("FAIL: cannot read " + name);
                fails++;
                continue;
            }
            int w = img.getWidth();
            int h = img.getHeight();
            byte[] gray = new byte[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int rgb = img.getRGB(x, y);
                    int r = (rgb >> 16) & 0xff;
                    int g = (rgb >> 8) & 0xff;
                    int b = rgb & 0xff;
                    gray[y * w + x] = (byte) ((r * 299 + g * 587 + b * 114) / 1000);
                }
            }
            DigitLine.Read read = DigitLine.read(net, gray, w, h);
            if (read.refused) {
                refused++;
            }
            if (read.western.equals(want)) {
                exact++;
            } else if (wrong.length() < 400) {
                wrong.append("  ").append(name).append(": read ").append(read.western)
                     .append(" want ").append(want)
                     .append(read.refused ? " (refused)" : "").append('\n');
            }
            int n = Math.min(read.text.length(), row[1].length());
            for (int i = 0; i < n; i++) {
                glyphs++;
                if (read.text.charAt(i) == row[1].charAt(i)) {
                    glyphsRight++;
                }
            }
            int longer = Math.max(read.text.length(), row[1].length());
            for (int i = n; i < longer; i++) {
                glyphs++;
            }
        }
        float cropRate = exact / (float) rows.size();
        float glyphRate = glyphs == 0 ? 0f : glyphsRight / (float) glyphs;
        System.out.println("DigitLineTest: " + rows.size() + " crops, " + exact + " exact ("
                + Math.round(cropRate * 100f) + "%), glyphs " + glyphsRight + " of " + glyphs + " ("
                + Math.round(glyphRate * 100f) + "%), refused " + refused);
        if (wrong.length() > 0) {
            System.out.print(wrong);
        }
        // These floors are a regression guard, not a claim that the reader is good. What it reads today is
        // printed above: the net was measured at 89.48% per glyph on clean rendered glyphs, and a six digit number
        // compounds that to about half read exactly. The row stays open until a number is read reliably, which
        // needs the two readers to agree (row 89) and needs the ٠ the training run misses nine times in ten.
        if (glyphRate < 0.55f) {
            System.out.println("FAIL: glyph accuracy " + Math.round(glyphRate * 100f) + "% fell below the 55% floor");
            fails++;
        }
        if (cropRate < 0.40f) {
            System.out.println("FAIL: only " + exact + " of " + rows.size() + " whole numbers read exactly, floor is 40%");
            fails++;
        }
        if (fails > 0) {
            System.out.println("FAILED " + fails);
            System.exit(1);
        }
        System.out.println("DigitLineTest: PASS");
    }

    private static DigitNet load() throws Exception {
        byte[] blob = Files.readAllBytes(Paths.get("app-libs/digit-net.bin"));
        String json = new String(Files.readAllBytes(Paths.get("app-libs/digit-net.bin.json")), StandardCharsets.UTF_8);
        DigitNet net = DigitNet.fromJson(blob, json);
        if (net.classes().length != 23) {
            System.out.println("FAIL: the net has " + net.classes().length + " classes, the training run wrote 23");
            System.exit(1);
        }
        return net;
    }
}
