package ai.ingobia.voice;

/** What the app answers for the sentences given on the command line. */
public class SayProbe {
    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        KnownApps.load("assets/apps.tsv");
        java.util.List<String> lines = java.nio.file.Files.readAllLines(
                java.nio.file.Paths.get(a[0]), java.nio.charset.StandardCharsets.UTF_8);
        for (String line : lines) {
            if (line.trim().length() == 0) continue;
            String[] out = new String[2];
            String act = ShippedPath.act(line.trim(), true, true, out);
            System.out.println(line.trim() + "\t" + act + "\t" + (out[0] == null ? "" : out[0].trim())
                    + "\tcap=" + Utilities.capability(line.trim()));
        }
    }
}
