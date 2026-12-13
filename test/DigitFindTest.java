import ai.ingobia.voice.DigitFind;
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
 * Finding numbers in a picture with no OCR engine at all: the same held-out crops the digit reader is measured on,
 * located by their own ink and read by the same code the app runs.
 *
 * This is the piece that was missing. The reader could only be reached through the OCR engine's word boxes, and the
 * OCR engine needs a model file the app does not ship, so on a phone with nothing installed the picture route read
 * nothing. Here the crop is handed over as a whole picture, which is what a phone without that model has.
 */
public final class DigitFindTest {

    private static int fails = 0;
    private static int pass = 0;

    static void ok(String what, boolean b) {
        if (b) { pass++; return; }
        fails++;
        System.out.println("FAIL " + what);
    }

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : "test/fixtures/digitline";
        DigitNet net = load();
        List<String[]> rows = new ArrayList<String[]>();
        for (String line : Files.readAllLines(Paths.get(dir, "expected.tsv"), StandardCharsets.UTF_8)) {
            if (line.trim().isEmpty()) continue;
            rows.add(line.split("\t"));
        }
        if (rows.isEmpty()) {
            System.out.println("FAIL: no fixtures in " + dir);
            System.exit(1);
        }
        int exact = 0;
        int found = 0;
        int asked = 0;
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
                    int r = (rgb >> 16) & 0xff, g = (rgb >> 8) & 0xff, b = rgb & 0xff;
                    gray[y * w + x] = (byte) ((r * 299 + g * 587 + b * 114) / 1000);
                }
            }
            DigitFind.Best best = DigitFind.best(net, gray, w, h);
            if (!best.ok()) {
                asked++;
                wrong.append("  ").append(name).append(": asked (").append(best.why).append(")\n");
                continue;
            }
            found++;
            if (want.equals(best.found.read.western)) {
                exact++;
            } else {
                wrong.append("  ").append(name).append(": read ").append(best.found.read.western)
                        .append(", want ").append(want).append("\n");
            }
        }
        System.out.println("DigitFindTest: " + rows.size() + " pictures, " + found + " read, " + exact
                + " exact, " + asked + " asked");
        if (wrong.length() > 0) System.out.print(wrong);
        ok("a picture with nothing in it is not a number", !DigitFind.best(net, new byte[28 * 24], 28, 24).ok());
        ok("the locator never invents a number from blank paper",
                DigitFind.all(net, new byte[200 * 60], 200, 60).isEmpty());
        ok("a number shape is digits and at most one separator", DigitFind.looksLikeNumber("240.50"));
        ok("a separator at the end is not a number", !DigitFind.looksLikeNumber("240."));
        ok("two separators are not a number", !DigitFind.looksLikeNumber("2.40.50"));
        ok("letters are not a number", !DigitFind.looksLikeNumber("240abc"));
        System.out.println("DigitFindTest: " + pass + " checks passed, " + fails + " failed");
        if (fails > 0) {
            System.out.println("FAILED " + fails);
            System.exit(1);
        }
    }

    private static DigitNet load() throws Exception {
        byte[] blob = Files.readAllBytes(Paths.get("app-libs/digit-net.bin"));
        String json = new String(Files.readAllBytes(Paths.get("app-libs/digit-net.bin.json")), StandardCharsets.UTF_8);
        return DigitNet.fromJson(blob, json);
    }
}
