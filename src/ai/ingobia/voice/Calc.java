package ai.ingobia.voice;

/**
 * «احسب ٢٥ في ٤» answered in words, without opening any app. A small safe parser, never eval: it reads
 * Arabic and Latin digits, the spoken operators, and parentheses, and says «مش فاهم العملية» rather than
 * guessing when it cannot read the sentence.
 */
public final class Calc {

    private Calc() { }

    public static final String UNSURE = "مش فاهم العملية";

    /** The answer, or null when the sentence is not an arithmetic it can do. */
    public static Double value(String said) {
        if (said == null) return null;
        String s = words(said);
        try {
            P p = new P(s);
            double v = p.expr();
            p.ws();
            if (!p.done()) return null;
            if (Double.isNaN(v) || Double.isInfinite(v)) return null;
            return Double.valueOf(v);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The sentence to say: «٢٥ في ٤ = ١٠٠». */
    public static String answer(String said) {
        Double v = value(said);
        if (v == null) return UNSURE;
        return trim(v.doubleValue());
    }

    /** A number as he would say it: no trailing .0, and Arabic-Indic digits like the rest of the app. */
    public static String trim(double v) {
        String out;
        if (Math.abs(v - Math.rint(v)) < 1e-9 && Math.abs(v) < 1e15) out = String.valueOf((long) Math.rint(v));
        else out = String.valueOf(Math.round(v * 1e6) / 1e6);
        return toArabicDigits(out);
    }

    public static String toArabicDigits(String s) {
        char[] a = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') sb.append(a[ch - '0']);
            else if (ch == '.') sb.append('٫');
            else sb.append(ch);
        }
        return sb.toString();
    }

    /** Arabic-Indic digits to Latin, then the spoken operators to symbols, then drop the filler words. */
    public static String words(String said) {
        String s = NameSlot.norm(said);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 0x0660 && ch <= 0x0669) sb.append((char) ('0' + (ch - 0x0660)));
            else if (ch >= 0x06F0 && ch <= 0x06F9) sb.append((char) ('0' + (ch - 0x06F0)));
            else sb.append(ch);
        }
        s = " " + sb.toString() + " ";
        String[][] ops = {
                {" زايد ", " + "}, {" زياده ", " + "}, {" و ", " + "}, {" بالاضافه الي ", " + "}, {" جمع ", " + "},
                {" ناقص ", " - "}, {" ناقصه ", " - "}, {" سالب ", " - "}, {" طرح ", " - "},
                {" في ", " * "}, {" ضرب ", " * "}, {" مضروب في ", " * "}, {" × ", " * "},
                {" علي ", " / "}, {" تقسيم ", " / "}, {" مقسوم علي ", " / "}, {" ÷ ", " / "},
                {" تربيع ", " ^ 2 "}, {" اس 2 ", " ^ 2 "}, {" ^ ", " ^ "},
                {" جذر ", " sqrt "}, {" الجذر التربيعي ", " sqrt "}
        };
        for (int i = 0; i < ops.length; i++) s = s.replace(ops[i][0], ops[i][1]);
        String[] drop = {" احسب ", " كام ", " يساوي ", " كم ", " الناتج ", " = ", " باين ", " ايه "};
        for (int i = 0; i < drop.length; i++) s = s.replace(drop[i], " ");
        return s.trim();
    }

    /** A recursive-descent reader over the cleaned sentence: + - , * / , ^ , parentheses, sqrt. */
    private static final class P {
        private final String s;
        private int i;
        P(String s) { this.s = s; }
        void ws() { while (i < s.length() && s.charAt(i) == ' ') i++; }
        boolean done() { return i >= s.length(); }
        double expr() {
            double v = term();
            while (true) {
                ws();
                if (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) {
                    char op = s.charAt(i++);
                    double r = term();
                    v = op == '+' ? v + r : v - r;
                } else return v;
            }
        }
        double term() {
            double v = unary();
            while (true) {
                ws();
                if (i < s.length() && (s.charAt(i) == '*' || s.charAt(i) == '/')) {
                    char op = s.charAt(i++);
                    double r = unary();
                    if (op == '/' && r == 0) throw new ArithmeticException("zero");
                    v = op == '*' ? v * r : v / r;
                } else return v;
            }
        }
        double unary() {
            ws();
            if (i < s.length() && s.charAt(i) == '-') { i++; return -unary(); }
            if (i < s.length() && s.charAt(i) == '+') { i++; return unary(); }
            return power();
        }
        double power() {
            double v = atom();
            ws();
            if (i < s.length() && s.charAt(i) == '^') {
                i++;
                double e = unary();
                return Math.pow(v, e);
            }
            return v;
        }
        double atom() {
            ws();
            if (i >= s.length()) throw new IllegalArgumentException("end");
            char ch = s.charAt(i);
            if (ch == '(') {
                i++;
                double v = expr();
                ws();
                if (i >= s.length() || s.charAt(i) != ')') throw new IllegalArgumentException("paren");
                i++;
                return v;
            }
            if (s.startsWith("sqrt", i)) {
                i += 4;
                double v = atom();
                if (v < 0) throw new ArithmeticException("negative root");
                return Math.sqrt(v);
            }
            int start = i;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
            if (start == i) throw new IllegalArgumentException("no number");
            return Double.parseDouble(s.substring(start, i));
        }
    }
}
