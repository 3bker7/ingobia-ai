import ai.ingobia.voice.Clock;
import ai.ingobia.voice.Numbers;
import ai.ingobia.voice.When;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Calendar;
import java.util.List;

/**
 * اللحظة اللي التطبيق بيرجّعها، مش نوع الطلب: من ١٦ ديسمبر ٢٠٢٦ الساعة ١:٠٠ م.
 *
 * <p>الـ٥٩٠ والخمس عائلات بيقيسوا نوع الطلب (حسبة، منبه، ميعاد) ومابيقيسوش الوقت اللي بيرجع. فساعتين كانوا
 * بيعدّوا وهما غلط: «بعد ٨ ساعات» كانت ترجع ٨ الصبح، و«بعد ساعة إلا ربع» ساعة كاملة. الملف ده بيحرس اللحظة:
 * كل سطر فيه جملة والوقت أو المدة المطلوبة، والفحص بيسقط لو أي سطر «مطلوب» ماطابقش.
 */
public class TimeMomentTest {

    static int bad = 0, ok = 0, deferred = 0;

    static void t(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "ok   " : "FAIL ") + label);
    }

    public static void main(String[] a) throws Exception {
        // الوقت اللي الملف اتبنى عليه: الأربع ١٦ ديسمبر ٢٠٢٦، ١:٠٠ م بتوقيت القاهرة
        Calendar now = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        now.clear();
        now.set(2026, Calendar.DECEMBER, 16, 13, 0, 0);
        long at = now.getTimeInMillis();
        List<String> lines = Files.readAllLines(Paths.get("data/corpus/time.tsv"), StandardCharsets.UTF_8);
        int rows = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.startsWith("#") || line.trim().length() == 0) continue;
            String[] f = line.split("\t");
            if (f.length < 4) continue;
            rows++;
            String kind = f[0].trim(), said = f[1].trim(), want = f[2].trim(), status = f[3].trim();
            String got = measure(said, kind, at);
            boolean pass = want.equals(got);
            if ("مؤجل".equals(status)) {
                deferred++;
                if (!pass) System.out.println("مؤجل «" + said + "» -> " + got + " والمطلوب " + want);
                else System.out.println("مؤجل بقى شغال «" + said + "» -> " + got);
                continue;
            }
            if (pass) ok++; else bad++;
            if (!pass) System.out.println("FAIL «" + said + "» -> " + got + " والمطلوب " + want);
        }
        // a day with no hour is asked about, and the question carries the hour the app would use, so one «آه» is
        // enough and nothing is guessed (Ahmed, 16 December)
        When.Out sunday = When.resolve("الأحد الجاي", at);
        t(sunday.at == 0 && sunday.why.contains("٨ الصبح"),
                "«الأحد الجاي» asks with the hour it would use: «" + sunday.why + "»");
        When.Out withHour = When.resolve("الأحد الجاي الساعة ١٠ الصبح", at);
        t(withHour.at > 0, "and «الأحد الجاي الساعة ١٠ الصبح» is not asked about");
        // the night is two halves (20 December): «١ بالليل» was one in the afternoon and «١٢ بالليل» was noon, so a
        // reminder set for midnight rang at twelve. One to four are the hours after midnight, and twelve is the start
        // of the day.
        Calendar mid = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        mid.clear();
        mid.set(2026, Calendar.DECEMBER, 19, 15, 0, 0);
        long night = mid.getTimeInMillis();
        t(When.resolve("١٢ بالليل", night).at == When.resolve("بكرة الساعة ١٢ بالليل", night).at,
                "«١٢ بالليل» is midnight");
        t(hourOf(When.resolve("١٢ بالليل", night).at) == 0, "and the clock says 00");
        t(hourOf(When.resolve("١١ بالليل", night).at) == 23, "and «١١ بالليل» is eleven at night");
        // his rule, 20 December: «٢ بالليل» is two after midnight - «٢ الضهر» is what the afternoon is called - and
        // five and six are asked about, because they sit on the line between dawn and night
        t(hourOf(When.resolve("٢ بالليل", night).at) == 2, "«٢ بالليل» is two after midnight");
        t(hourOf(When.resolve("٤ بالليل", night).at) == 4, "and «٤ بالليل» is four after midnight");
        t(When.resolve("٥ بالليل", night).at <= 0, "«٥ بالليل» is asked about, not guessed");
        t(When.resolve("٦ بالليل", night).at <= 0, "and so is «٦ بالليل»");
        // the third of an hour (20 December): «سبعة وتلت» is twenty past, and it was dropped without a word - the
        // reminder landed on seven exactly. «إلا تلت» was read as a count of minutes, failed, and the app answered
        // «مش عارف أظبط الوقت ده» for a time he said clearly.
        t(hourOf(When.resolve("٧ وتلت بالليل", night).at) == 19 && minuteOf(When.resolve("٧ وتلت بالليل", night).at) == 20,
                "«٧ وتلت بالليل» is twenty past seven");
        t(When.resolve("٧ إلا تلت بالليل", night).why.contains("6:40"),
                "«٧ إلا تلت بالليل» is twenty to seven: «" + When.resolve("٧ إلا تلت بالليل", night).why + "»");
        t(hourOf(When.resolve("٧ ونص بالليل", night).at) == 19 && minuteOf(When.resolve("٧ ونص بالليل", night).at) == 30,
                "and «٧ ونص» is still half past");
        // the date on the night side of midnight (owner, 20 December): at eleven at night, «٢ بالليل» is tomorrow's two
        // in the morning, «١٢:٣٠ بالليل» is half past midnight tonight, and «١١ بالليل» is today - the day never slides
        // without a word
        Calendar sun11 = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        sun11.clear();
        sun11.set(2026, Calendar.DECEMBER, 20, 23, 0, 0);
        long lateNight = sun11.getTimeInMillis();
        When.Out two = When.resolve("٢ بالليل", lateNight);
        t(dayOf(two.at) == 21 && hourOf(two.at) == 2, "at 11pm on the 20th, «٢ بالليل» is the 21st at two");
        When.Out half = When.resolve("١٢:٣٠ بالليل", lateNight);
        t(dayOf(half.at) == 21 && hourOf(half.at) == 0 && minuteOf(half.at) == 30,
                "and «١٢:٣٠ بالليل» is the 21st at half past midnight");
        When.Out eleven = When.resolve("١١ بالليل", lateNight);
        t(dayOf(eleven.at) == 20 && hourOf(eleven.at) == 23, "and «١١ بالليل» at eleven at night is still today");
        t(hourOf(When.resolve("١٢ الظهر", night).at) == 12, "«١٢ الظهر» stays noon");
        t(hourOf(When.resolve("١٢ الفجر", night).at) == 0, "«١٢ الفجر» is midnight too");
        System.out.println("TIME MOMENT: " + ok + " right, " + bad + " wrong of " + rows + " rows (" + deferred + " مؤجل)");
        System.out.println(bad == 0 ? "PASS TimeMomentTest" : "FAIL TimeMomentTest: " + bad);
        if (bad != 0) System.exit(1);
    }

    /** اليوم في الشهر للحظة اللي التطبيق رجعها. */
    static int dayOf(long at) {
        Calendar c = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        c.setTimeInMillis(at);
        return c.get(Calendar.DAY_OF_MONTH);
    }

    /** الدقيقة في الساعة للحظة اللي التطبيق رجعها. */
    static int minuteOf(long at) {
        Calendar c = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        c.setTimeInMillis(at);
        return c.get(Calendar.MINUTE);
    }

    /** الساعة في اليوم بتوقيت القاهرة للحظة اللي التطبيق رجعها. */
    static int hourOf(long at) {
        Calendar c = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        c.setTimeInMillis(at);
        return c.get(Calendar.HOUR_OF_DAY);
    }

    /** الوقت أو المدة اللي بترجع من الجملة، بصيغة الملف. */
    static String measure(String said, String kind, long at) {
        String digits = Numbers.digits(said);
        if ("مدة".equals(kind)) {
            long d = Clock.duration(digits);
            return String.valueOf(d <= 0 ? -1 : d / 60000L);
        }
        When.Out w = When.resolve(digits, at);
        if (w == null || w.at <= 0) return "ASK";
        Calendar c = Calendar.getInstance(java.util.TimeZone.getTimeZone("Africa/Cairo"));
        c.setTimeInMillis(w.at);
        return String.format("%04d-%02d-%02d %02d:%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }
}
