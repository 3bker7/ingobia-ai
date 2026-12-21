package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * «اختبر نفسك»: one press, and the app runs every check it can run without his hands and says what works.
 *
 * <p>Main's instruction, 21 December: everything measured today was measured on a computer, not on his phone, and the
 * list waiting for him is fifteen items - a big number for a man who does not answer messages. So the app answers most
 * of them itself, on one screen, in one sentence per item: «تمام»، «لأ»، «محتاج إذن».
 *
 * <p>What it may do: read and show. No call, no send, no setting changed. The items that genuinely need his hand (a
 * ring, a ringtone, hearing his own voice) stay in the short list for him.
 *
 * <p>Pure: it is handed the facts and decides what each line says, so the wording is testable without a phone.
 */
public final class SelfCheck {

    public static final String OK = "تمام";
    public static final String NO = "لأ";
    public static final String NEEDS = "محتاج إذن";

    public static final String TITLE = "اختبر نفسك";
    public static final String UNDER = "التطبيق بيقرا وبيعرض بس. مفيش اتصال ولا إرسال ولا تغيير إعدادات من الشاشة دي.";
    public static final String ASKS = "اختبر نفسك";

    /** One line of the screen: what was checked, how it came out, and the sentence he reads. */
    public static final class Row {
        public final String what, state, line;
        public Row(String what, String state, String line) {
            this.what = what;
            this.state = state;
            this.line = line;
        }
    }

    private SelfCheck() { }

    /** Whether he asked for the self test. */
    public static boolean asks(String said) {
        if (said == null) return false;
        String n = NameSlot.norm(Normalize.of(said)).trim();
        if (n.length() == 0) return false;
        return n.indexOf("اختبر نفسك") >= 0 || n.indexOf("اختبرى نفسك") >= 0
                || n.indexOf("اختبار التطبيق") >= 0 || n.indexOf("اختبر التطبيق") >= 0;
    }

    public static Row contacts(int count, boolean allowed) {
        if (!allowed) return new Row("جهات الاتصال", NEEDS, "محتاج إذن جهات الاتصال عشان أقرا الأسماء");
        if (count <= 0) return new Row("جهات الاتصال", NO, "الإذن موجود بس مفيش أسماء على التليفون");
        return new Row("جهات الاتصال", OK, "عندك " + Calc.toArabicDigits(String.valueOf(count)) + " اسم");
    }

    public static Row emergency(String country, String number) {
        if (number != null && number.length() > 0) {
            String where = country == null || country.length() == 0 ? "" : " (" + country + ")";
            return new Row("أرقام الطوارئ", OK, "الإسعاف " + Calc.toArabicDigits(number) + where);
        }
        return new Row("أرقام الطوارئ", NEEDS, "التليفون مش عارف رقم الطوارئ — هفتحلك شاشة الطوارئ");
    }

    public static Row microphone(boolean granted) {
        return granted ? new Row("الميكروفون", OK, "مسموح، وبسمعك")
                : new Row("الميكروفون", NEEDS, "محتاج إذن الميكروفون عشان أسمعك");
    }

    public static Row usage(boolean granted) {
        return granted ? new Row("معرفة البرامج المفتوحة", OK, "مسموح")
                : new Row("معرفة البرامج المفتوحة", NEEDS, "محتاج إذن «الاستخدام» عشان أعرف البرنامج اللي قدامك");
    }

    public static Row android(String release) {
        String v = release == null ? "" : release.trim();
        if (v.length() == 0) return new Row("نسخة أندرويد", NO, "مش قادر أقرا نسخة أندرويد");
        return new Row("نسخة أندرويد", OK, "أندرويد " + v);
    }

    public static Row app(String name, boolean found) {
        String who = name == null || name.length() == 0 ? "البرنامج" : name;
        return found ? new Row("برنامج للتجربة", OK, "لقيت " + who + " وجاهز أفتحه")
                : new Row("برنامج للتجربة", NO, "مش لاقي " + who + " على التليفون ده");
    }

    /** The whole screen, in the order he reads it. */
    public static List<Row> all(int contacts, boolean contactsAllowed, String country, String emergencyNumber,
            boolean mic, boolean usage, String release, String appName, boolean appFound) {
        List<Row> rows = new ArrayList<Row>();
        rows.add(contacts(contacts, contactsAllowed));
        rows.add(emergency(country, emergencyNumber));
        rows.add(microphone(mic));
        rows.add(usage(usage));
        rows.add(android(release));
        rows.add(app(appName, appFound));
        return rows;
    }

    /** How many came out whole, for the one line at the top. */
    public static int working(List<Row> rows) {
        int n = 0;
        for (int i = 0; i < rows.size(); i++) if (OK.equals(rows.get(i).state)) n++;
        return n;
    }

    /** The summary line: «٤ من ٦ شغالين» and the ones that are not. */
    public static String summary(List<Row> rows) {
        if (rows == null || rows.isEmpty()) return "مفيش حاجة اتجربت";
        int ok = working(rows);
        StringBuilder b = new StringBuilder();
        b.append(Calc.toArabicDigits(String.valueOf(ok))).append(" من ")
                .append(Calc.toArabicDigits(String.valueOf(rows.size()))).append(" شغالين");
        StringBuilder bad = new StringBuilder();
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (OK.equals(r.state)) continue;
            bad.append(bad.length() == 0 ? ": " : " و").append(r.what);
        }
        return b.toString() + bad;
    }
}
