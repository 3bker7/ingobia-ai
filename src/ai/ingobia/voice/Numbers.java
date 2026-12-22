package ai.ingobia.voice;

/**
 * The numbers he says, turned into the numbers a machine compares: «خمسة وعشرون في أربعة» becomes «25 في 4».
 *
 * <p>Why it is here first, 16 December (Muse's measure of the five families): most of what looked like a listening error
 * was the engine writing the number out in words. «خمسة وعشرون في أربعة» against «25 في 4» is not a different answer, it
 * is the same answer spelled differently - and every comparison that does not normalise first is wrong by thirty to
 * forty points. So nothing is compared, and nothing is parsed, before this has run.
 *
 * <p>It reads what Egyptians actually say: «مية»، «ميتين»، «تلتمية»، «خمسة وعشرون»، «نص»، «إلا ربع»، «الف»، «الفين»،
 * «مية وخمسين».
 */
public final class Numbers {

    private Numbers() { }

    /** Every Arabic-Indic and Persian digit in the sentence becomes a Western one. */
    public static String westernDigits(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x0660 && c <= 0x0669) b.append((char) ('0' + (c - 0x0660)));
            else if (c >= 0x06F0 && c <= 0x06F9) b.append((char) ('0' + (c - 0x06F0)));
            else if (c == '٫') b.append('.');
            else b.append(c);
        }
        return b.toString();
    }

    /**
     * Whether this word carries a number: a numeral, a number word, or a fraction like «ربع».
     *
     * <p>Added 22 December. {@link Better} guards a word that carries meaning from being changed by a correction, and
     * it asked {@code digits(w).length() > 0} for "is this a number" - but {@code digits} hands back the whole sentence
     * with the numbers written as digits, so it is never empty for any word at all. Every word of every sentence read
     * as a number, every correction was refused for changing one, and 509 of the 938 repairs the corrector proposed on
     * the 1178 held-out sentences were thrown away, «معاد» → «موعد» among them. 23 were accepted.
     */
    public static boolean isNumber(String t) {
        if (t == null || t.length() == 0) return false;
        for (int i = 0; i < t.length(); i++) if (Character.isDigit(t.charAt(i))) return true;
        String n = NameSlot.norm(t);
        return !digits(t).equals(n);
    }

    /** The sentence with every number word written as a digit, so two ways of saying the same number compare equal. */
    public static String digits(String said) {
        if (said == null) return "";
        String s = " " + westernDigits(NameSlot.norm(said)).replaceAll("\\s+", " ") + " ";
        // the fractions that are a word of their own, before the numbers they belong to
        s = s.replace(" الا ربع ", " -0.25 ").replace(" إلا ربع ", " -0.25 ");
        s = s.replace(" تلات ترباع ", " 0.75 ").replace(" تلات ارباع ", " 0.75 ");
        s = s.replace(" ونص ", " 0.5 ").replace(" ونصه ", " 0.5 ");
        s = s.replace(" نص ", " 0.5 ").replace(" نصه ", " 0.5 ");
        s = s.replace(" ربع ", " 0.25 ").replace(" تلت ", " 0.3333 ");
        String[] tok = s.trim().split(" ");
        StringBuilder out = new StringBuilder();
        long acc = 0;          // what has been read of the current number
        boolean inNumber = false;
        for (int i = 0; i < tok.length; i++) {
            String t = tok[i];
            // «خمسة وعشرون»: the «و» is glued to the second half of the number, and it is not a word of its own
            if (t.length() > 2 && t.charAt(0) == 'و' && word(t.substring(1)) > 0) t = t.substring(1);
            long v = word(t);
            if (v > 0 || (v == 0 && isZero(t))) {
                if (v >= 1000) {
                    acc = (acc == 0 ? 1 : acc) * v;
                } else {
                    acc = acc + v;
                }
                inNumber = true;
                continue;
            }
            if (inNumber) {
                out.append(acc).append(' ');
                acc = 0;
                inNumber = false;
            }
            out.append(t).append(' ');
        }
        if (inNumber) out.append(acc).append(' ');
        String flat = out.toString().trim().replaceAll("\\s+", " ");
        // «تلاتة إلا ربع» is three less a quarter: the «إلا» quantity is taken off the number in front of it
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(\\d+(?:\\.\\d+)?) -0\\.(\\d+)").matcher(flat);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            double v = Double.parseDouble(m.group(1)) - Double.parseDouble("0." + m.group(2));
            m.appendReplacement(sb, String.valueOf(Math.round(v * 10000.0) / 10000.0));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    static boolean isZero(String t) {
        return "صفر".equals(t) || "زيرو".equals(t);
    }

    /** The value of one number word, or 0 when it is not one. */
    static long word(String t) {
        String[] units = {"واحد", "واحده", "اثنين", "اتنين", "تنين", "تلاته", "تلات", "ثلاثه", "اربعه", "اربع",
            "خمسه", "خمس", "سته", "ست", "سبعه", "سبع", "تمانيه", "تمنيه", "تمان", "تسعه", "تسع", "عشره", "عشر"};
        for (int i = 0; i < units.length; i++) {
            if (units[i].equals(t)) return (i / 2) + 1 > 10 ? 10 : valueOfUnit(t);
        }
        String[][] tens = {{"عشرون", "20"}, {"عشرين", "20"}, {"تلاتين", "30"}, {"تلاتيين", "30"}, {"اربعين", "40"}, {"خمسين", "50"},
            {"ستين", "60"}, {"سبعين", "70"}, {"تمانين", "80"}, {"تسعين", "90"}};
        for (int i = 0; i < tens.length; i++) if (tens[i][0].equals(t)) return Long.parseLong(tens[i][1]);
        // each word carries its own number: the list had two spellings of eleven and read the number off the list's
        // position, so every word after the first was one too high - «اتناشر» was thirteen and a reminder for twelve
        // rang at one (found 20 December, sweeping the same hour said in words and in digits)
        String[][] teens = {{"حداشر", "11"}, {"احداشر", "11"}, {"اتناشر", "12"}, {"اتنعشر", "12"},
            {"تلتاشر", "13"}, {"تلاتاشر", "13"}, {"اربعتاشر", "14"}, {"خمستاشر", "15"}, {"ستاشر", "16"},
            {"سبعتاشر", "17"}, {"تمنتاشر", "18"}, {"تسعتاشر", "19"}};
        for (int i = 0; i < teens.length; i++) if (teens[i][0].equals(t)) return Long.parseLong(teens[i][1]);
        String[] hundreds = {"ميه", "مية", "ميتين", "تلتميه", "تلتمية", "تلتميتين", "ربعميه", "ربعمية",
            "خمسميه", "خمسمية", "خمسميتين", "ستميه", "ستميه", "سبعميه", "سبعمية", "تمنميه", "تمنمية",
            "تسعميه", "تسعمية"};
        for (int i = 0; i < hundreds.length; i++) if (hundreds[i].equals(t)) return hundredsValue(t);
        if ("تلاف".equals(t) || "الاف".equals(t) || "ألاف".equals(t)) return 1000;
        if ("الاف".equals(t)) return 1000;
        if ("الف".equals(t) || "ألف".equals(t)) return 1000;
        if ("الفين".equals(t) || "ألفين".equals(t)) return 2000;
        if ("مليون".equals(t)) return 1000000;
        return 0;
    }

    static long valueOfUnit(String t) {
        if (t.startsWith("واحد")) return 1;
        if (t.startsWith("اثن") || t.startsWith("اتن") || t.startsWith("تن")) return 2;
        if (t.startsWith("تلات") || t.startsWith("ثلاث")) return 3;
        if (t.startsWith("اربع")) return 4;
        if (t.startsWith("خمس")) return 5;
        if (t.startsWith("ست")) return 6;
        if (t.startsWith("سبع")) return 7;
        if (t.startsWith("تمان") || t.startsWith("تمن")) return 8;
        if (t.startsWith("تسع")) return 9;
        if (t.startsWith("عشر")) return 10;
        return 0;
    }

    static long hundredsValue(String t) {
        if (t.startsWith("ميه") || t.startsWith("مية")) return 100;
        if (t.startsWith("ميتين")) return 200;
        if (t.startsWith("تلت") || t.startsWith("تلات")) return 300;
        if (t.startsWith("ربع")) return 400;
        if (t.startsWith("خمس")) return 500;
        if (t.startsWith("ست")) return 600;
        if (t.startsWith("سبع")) return 700;
        if (t.startsWith("تمن")) return 800;
        if (t.startsWith("تسع")) return 900;
        return 0;
    }

    /** Two sentences are the same when their numbers are: «خمسة وعشرون في أربعة» and «٢٥ في ٤». */
    public static boolean same(String a, String b) {
        return digits(a).equals(digits(b));
    }
}
