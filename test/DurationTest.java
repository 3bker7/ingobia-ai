import ai.ingobia.voice.Clock;
import ai.ingobia.voice.KnownApps;
import ai.ingobia.voice.Numbers;
import ai.ingobia.voice.ShippedPath;
import ai.ingobia.voice.When;

import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Every length of time he says, in a reminder and in an alarm.
 *
 * <p>Measured 20 December, twenty lengths at a fixed clock: «بعد دقيقة» and «بعد ثانية» were the two the app did not
 * read - a reminder a minute away asked «أفكرك إمتى؟» - while «بعد ساعتين» and «بعد يومين» already worked. The pairs
 * were in the code and the singular was not, which is the shape of a list that was written from the plural.
 */
public class DurationTest {

    static int bad = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static final String[] DUR = {"بعد ساعة", "بعد ساعتين", "بعد ٣ ساعات", "بعد نص ساعة", "بعد ربع ساعة",
        "بعد تلت ساعة", "بعد ١٠ دقايق", "بعد ٥ دقايق", "بعد ٤٥ دقيقة", "بعد يوم", "بعد يومين", "بعد اسبوع",
        "بعد ٢٠ دقيقه", "بعد ساعة ونص", "بعد ساعة وربع", "بعد ٣ ساعات ونص", "بعد ١٠ دقائق", "بعد دقيقة",
        "بعد ساعه", "بعد ٩٠ دقيقة"};

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        long now = ZonedDateTime.of(2026, 12, 19, 15, 0, 0, 0, ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli();
        ShippedPath.fixNow(now);
        KnownApps.load("assets/apps.tsv");

        int n = 0, bad2 = 0;
        for (String d : DUR) {
            for (String shape : new String[]{"فكرني أدفع الكهربا " + d, "نبهني " + d}) {
                n++;
                long ms = Clock.duration(d);
                When.Out w = When.resolve(Numbers.digits(shape), now);
                if (ms <= 0 || w.at <= 0) {
                    bad2++;
                    System.out.println("     «" + shape + "» length=" + (ms / 60000) + "m at=" + (w.at <= 0 ? "ASK" : "ok"));
                }
            }
        }
        t(bad2 == 0, "every length he says is a length: " + (n - bad2) + " of " + n);
        t(Clock.duration("بعد دقيقة") == 60000L, "«بعد دقيقة» is one minute: " + Clock.duration("بعد دقيقة") / 1000 + "s");
        t(Clock.duration("بعد ثانية") == 1000L, "«بعد ثانية» is one second: " + Clock.duration("بعد ثانية") + "ms");
        t(Clock.duration("بعد ساعة") == 3600000L, "and «بعد ساعة» is still an hour");

        System.out.println(bad == 0 ? "DurationTest: PASS" : "DurationTest: " + bad + " failed");
        if (bad > 0) System.exit(1);
    }
}
