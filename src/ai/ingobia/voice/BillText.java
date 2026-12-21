package ai.ingobia.voice;

/**
 * A bill's text turned into a record: the amount, what the bill is for, and when it is due.
 *
 * This is the half of "add this electricity bill" that does not need a camera. Whatever reads the paper - an OCR
 * engine later, or text he pastes - lands here, and the rules are the ones the recording engine already holds: the
 * amount is the one printed as a total, and when the paper does not print one the line says the amount is still
 * missing rather than inventing a number.
 */
public final class BillText {

    /** What he calls the biller, in his own words, from what the paper calls itself. */
    static final String[][] NAMES = {
            {"كهربا", "كهرباء", "الكهرباء", "electric"},
            {"غاز", "الغاز", "gas"},
            {"مياه", "المياه", "ميه", "water"},
            {"تليفون", "اتصالات", "الموبايل", "موبايل", "telecom", "phone"},
            {"انترنت", "الانترنت", "نت", "internet", "adsl"},
            {"ايجار", "الإيجار", "rent"},
            {"تأمين", "التأمين", "insurance"},
            {"مدرسة", "المدرسة", "school", "tuition"},
    };

    /** The words a total is printed next to. Only a number beside one of these is taken as the amount. */
    static final String[] TOTALS = {
            "الإجمالي", "الاجمالي", "اجمالي", "إجمالي", "المستحق", "المطلوب", "المبلغ المطلوب",
            "الصافي", "total", "amount due", "balance",
    };

    private BillText() { }

    /** The record for one bill, or null when the text has nothing to work with at all. */
    public static Records.Plan plan(String text, long now) {
        /* أرقام الفاتورة ممكن تكون عربية-هندية أو لاتينية؛ التحويل في مكان واحد (Digits) قبل أي قراءة */
        text = Digits.toWestern(text);
        if (text == null) return null;
        String body = normalize(text).trim();
        if (body.length() < 3) return null;
        long piastres = amount(body);
        String category = category(body);
        String when = due(body);
        Records.Plan p = new Records.Plan(body);
        p.add(new Records.Line("BILL", piastres, category, when));
        return p;
    }

    /** The printed total in piastres, or 0 when the paper does not print one. */
    static long amount(String body) {
        String[] lines = body.split("\n");
        boolean sawTotal = false;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            for (int t = 0; t < TOTALS.length; t++) {
                if (line.toLowerCase(java.util.Locale.ROOT).indexOf(TOTALS[t].toLowerCase(java.util.Locale.ROOT)) >= 0) {
                    sawTotal = true;
                    long v = totalOn(line);
                    if (v > 0) return v;
                }
            }
        }
        // the paper names a total and prints no number next to it: that is a total with no amount, and the
        // largest other number on the page (a hotline, an account) is not a substitute for it
        if (sawTotal) return 0;
        // no total word anywhere: the largest number that cannot be a date, a phone number or an account
        long best = 0;
        String[] words = body.split("[\\s;]+");
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.indexOf('/') >= 0 || w.indexOf('-') >= 0) continue;   // a date is not an amount
            if (digitsIn(w) > 6) continue;                              // a phone number or an account
            long v = numberIn(w);
            if (v > best) best = v;
        }
        return best;
    }

    /**
     * The amount printed on a line that names a total, or 0 when that line carries no amount at all.
     *
     * The amount is the number that comes after the total word - «الإجمالي 240.50» - because that is where a bill
     * prints it. Anything before it is not the total: a hotline («للاستفسار 19777») is a number the paper prints
     * before the total, and taking it would save a bill a hundred times its price. A date is not an amount either,
     * and a line that has only a date after the total word has no total on it at all.
     */
    static long totalOn(String line) {
        String[] words = line.split("[\\s;]+");
        int at = -1;
        for (int i = 0; i < words.length && at < 0; i++) {
            for (int t = 0; t < TOTALS.length; t++) {
                if (words[i].toLowerCase(java.util.Locale.ROOT).indexOf(TOTALS[t].toLowerCase(java.util.Locale.ROOT)) >= 0) { at = i; break; }
            }
        }
        if (at < 0) return 0;
        for (int i = at; i < words.length; i++) {
            String w = words[i];
            if (w.indexOf('/') >= 0 || w.indexOf('-') >= 0) continue;   // a date is not an amount
            if (digitsIn(w) > 6) continue;                              // a phone number or an account
            long v = numberIn(w);
            if (v > 0) return v;
        }
        return 0;
    }

    /** The biller in his words: the first name the paper uses that he has a word for, else its first line. */
    static String category(String body) {
        String low = body.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < NAMES.length; i++) {
            for (int j = 0; j < NAMES[i].length; j++) {
                if (low.indexOf(NAMES[i][j].toLowerCase(java.util.Locale.ROOT)) >= 0) return NAMES[i][0];
            }
        }
        String first = body.split("\n")[0].trim();
        if (first.length() == 0) return "فاتورة";
        return first.length() > 40 ? first.substring(0, 40).trim() : first;
    }

    /** The due date the paper prints, as «٢٥/١٢», or "" when it prints none. */
    static String due(String body) {
        String[] words = body.split("[\\s,;]+");
        for (int i = 0; i < words.length; i++) {
            String d = dateIn(words[i]);
            if (d.length() > 0) return d;
        }
        return "";
    }

    /** «25/12/2026» or «2026-12-25» as «٢٥/١٢», or "" when it is not a date. */
    static String dateIn(String w) {
        String s = w.replace('-', '/').replace('.', '/');
        String[] f = s.split("/");
        if (f.length < 2) return "";
        int d, m;
        try {
            if (f[0].length() == 4) { m = Integer.parseInt(f[1]); d = Integer.parseInt(f[2]); }
            else { d = Integer.parseInt(f[0]); m = Integer.parseInt(f[1]); }
        } catch (Throwable t) {
            return "";
        }
        if (d < 1 || d > 31 || m < 1 || m > 12) return "";
        return Records.arabic(d) + "/" + Records.arabic(m);
    }

    /** How many digits a token carries, so a phone number or an account is not mistaken for an amount. */
    static int digitsIn(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= '0' && s.charAt(i) <= '9') n++;
        return n;
    }

    /** The first number in a piece of text, in piastres, or 0. «240.50» is 24050, and «1,240.00» is 124000. */
    static long numberIn(String s) {
        StringBuilder whole = new StringBuilder();
        StringBuilder frac = new StringBuilder();
        boolean dot = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                if (!dot) whole.append(c);
                else if (frac.length() < 2) frac.append(c);
            } else if (c == ',') {
                continue;   // a thousands separator: Arabic bills write the decimal as ٫
            } else if (c == '.' && whole.length() > 0 && !dot) {
                dot = true;
            } else if (whole.length() > 0) {
                break;
            }
        }
        if (whole.length() == 0 || whole.length() > 9) return 0;
        try {
            long w = Long.parseLong(whole.toString());
            long f = 0;
            if (frac.length() == 1) f = Long.parseLong(frac.toString()) * 10L;
            else if (frac.length() == 2) f = Long.parseLong(frac.toString());
            return w * 100L + f;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** His numerals and the Arabic separators become the ones the code reads. */
    static String normalize(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int ar = "٠١٢٣٤٥٦٧٨٩".indexOf(c);
            if (ar >= 0) sb.append((char) ('0' + ar));
            else if (c == '٫') sb.append('.');
            else if (c == '٬' || c == '،') sb.append(' ');
            else if (c == '\u00A0') sb.append(' ');
            else sb.append(c);
        }
        return sb.toString();
    }
}
