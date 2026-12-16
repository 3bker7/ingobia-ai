package ai.ingobia.voice;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * الجدول قبل وبعد، على جمل مكتوبة بالشكل اللي التفريغ بيسمعه.
 *
 * <p>المجموعتين الكبار (الـ٥٩٠ والخمس عائلات) مفيهمهمش الأشكال دي، فمابيقيسوش الجدول. الملف ده فيه الشكل اللي بيتسمع
 * فعلًا، وبيتقاس مرتين: مرة والجدول مقفول (قبل) ومرة وهو شغال (بعد)، بنفس الكود.
 */
public class VerbFixMeasure {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String path = a.length > 0 ? a[0] : "data/corpus/misheard.tsv";
        List<String> lines = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        for (int pass = 0; pass < 2; pass++) {
            VerbFix.enabled = pass == 1;   // pass 0 = قبل، pass 1 = بعد
            int right = 0, asked = 0, wrong = 0, n = 0;
            StringBuilder bad = new StringBuilder();
            String[] out = new String[1];
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                if (line.startsWith("#") || line.trim().length() == 0) continue;
                String[] f = line.split("\t");
                if (f.length < 3) continue;
                String said = f[1].trim(), want = f[2].trim();
                String got = ShippedPath.act(said, true, true, out);
                if (got == null) got = "";
                boolean nothing = "NOTHING".equals(got) || "ASK".equals(got) || "CANNOT".equals(got) || got.length() == 0;
                n++;
                if ("ASK".equals(want)) {
                    if (nothing) right++; else { wrong++; if (bad.length() < 800) bad.append("  «").append(said).append("» -> ").append(got).append(" (لازم يسأل)\n"); }
                } else if (want.equals(got)) right++;
                else if (nothing) { asked++; if (bad.length() < 800) bad.append("  «").append(said).append("» -> ").append(got).append(" wanted ").append(want).append("\n"); }
                else { wrong++; if (bad.length() < 800) bad.append("  «").append(said).append("» -> ").append(got).append(" wanted ").append(want).append("\n"); }
            }
            System.out.println((pass == 0 ? "BEFORE the table: " : "AFTER the table:  ") + right + " right, " + asked
                    + " asked, " + wrong + " wrong (of " + n + " misheard written sentences)");
            if (bad.length() > 0) System.out.println(bad);
        }
    }
}
