package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.List;

/**
 * The walkthrough to the settings switches this app needs, in his language, for the phone he actually
 * holds.
 *
 * The dictionary carries oem_path rows: one per phone skin and per need (turn the accessibility service
 * on, allow autostart, stop the system killing the app in the background), each with a breadcrumb path
 * and a confidence. This class turns the right row into steps he can follow, and says plainly when the
 * row was written by a model and not confirmed on his phone.
 *
 * It never presses anything. A wrong tap in Settings can change a setting he did not ask about, so this
 * is guidance he follows with his own finger, and the most it does on the screen is read the labels to
 * tell him whether he is standing in the right place.
 */
public final class OemPath {

    public static final String A11Y = "enable accessibility service";
    public static final String AUTOSTART = "allow autostart";
    public static final String BATTERY = "exempt battery optimization";

    private OemPath() { }

    /** The skin name the dictionary uses, from what the system reports about the phone. */
    public static String skin(String manufacturer, String brand) {
        String s = ((manufacturer == null ? "" : manufacturer) + " " + (brand == null ? "" : brand)).toLowerCase();
        if (s.contains("oppo") || s.contains("realme") || s.contains("oneplus")) return "ColorOS";
        if (s.contains("xiaomi") || s.contains("redmi") || s.contains("poco")) return "MIUI";
        if (s.contains("samsung")) return "One UI";
        if (s.trim().length() == 0) return "Stock Android";
        // a phone whose skin the table does not name: the general path is used, and said to be general
        return "";
    }

    /** One step of the path: what the settings screen calls it, and what he should look for. */
    public static final class Step {
        public final String raw;
        public final String ar;
        public final boolean translated;
        Step(String raw, String ar, boolean translated) { this.raw = raw; this.ar = ar; this.translated = translated; }
        public String say() { return translated ? ar : raw; }
    }

    /** The walkthrough for one need on one skin. */
    public static final class Guide {
        public final String skin;
        public final String need;
        public final String app;
        public final String confidence;
        public final String source;
        public final List<Step> steps = new ArrayList<Step>();
        /** True when the dictionary had no path for this need on this phone. */
        public final boolean missing;
        /** True when the path exists but only as a model's guess, so it may not match his screen. */
        public final boolean unconfirmed;
        /** True when the path is the general Android one, because the table has nothing for this skin. */
        public boolean general;

        Guide(String skin, String need, String app, String confidence, String source, boolean missing) {
            this.skin = skin; this.need = need; this.app = app;
            this.confidence = confidence; this.source = source;
            this.missing = missing;
            this.unconfirmed = !missing && Dict.MODEL.equals(confidence);
        }

        /** The whole path in one line, for the log and for a screen he can read at his own speed. */
        public String all() {
            if (missing) return "مش عندي مسار للإعداد ده على «" + skin + "»";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < steps.size(); i++) {
                if (i > 0) sb.append(" › ");
                sb.append(steps.get(i).say());
            }
            return sb.toString();
        }

        /** What is said before the first step, including the honest bit about a guessed path. */
        public String intro() {
            if (missing) return "مش عندي مسار للإعداد ده على «" + skin + "» — هدور عليه معاك من الإعدادات";
            String base = "تليفونك «" + (skin.length() == 0 ? "مش معروف عندي" : skin) + "» — "
                    + Calc.toArabicDigits(String.valueOf(steps.size()))
                    + (steps.size() == 1 ? " خطوة" : " خطوات") + " في الإعدادات";
            if (general) return base + "، والمسار ده هو المسار العام مش مسار تليفونك بالظبط";
            if (unconfirmed) return base + "، والمسار ده مش متأكد منه على تليفونك";
            return base;
        }

        /** One step, numbered, so a long path is not a wall of words. */
        public String step(int i) {
            if (missing || i < 0 || i >= steps.size()) return "";
            return "الخطوة " + Calc.toArabicDigits(String.valueOf(i + 1)) + " من "
                    + Calc.toArabicDigits(String.valueOf(steps.size())) + ": " + steps.get(i).say();
        }

        /**
         * Whether the screen in front looks like the step he is on. It reads labels, presses nothing:
         * the match is on the step's own words, in Arabic or in English, and a miss is not an error,
         * because a skin may word the same screen differently.
         */
        public boolean here(int i, List<String> frontLabels) {
            if (missing || i < 0 || i >= steps.size() || frontLabels == null) return false;
            Step s = steps.get(i);
            String wantAr = NameSlot.norm(Normalize.of(s.ar));
            String wantEn = NameSlot.norm(Normalize.of(s.raw));
            for (int j = 0; j < frontLabels.size(); j++) {
                String got = NameSlot.norm(Normalize.of(frontLabels.get(j)));
                if (got.length() == 0) continue;
                if (hits(got, wantAr) || hits(got, wantEn)) return true;
            }
            return false;
        }

        /**
         * The furthest step whose words are on the screen in front, or -1 when none of them is. Settings
         * screens keep their parent labels visible, so the furthest match is the honest answer to "where
         * is he now", and a skin that words things differently gives -1 rather than a wrong step.
         */
        public int progress(List<String> frontLabels) {
            int best = -1;
            for (int i = 0; i < steps.size(); i++) if (here(i, frontLabels)) best = i;
            return best;
        }

        /** What he hears about where he is: a state, never an instruction the app could mistake for a command. */
        public String where(int i, List<String> frontLabels) {
            if (missing) return "مش عندي مسار للإعداد ده على «" + skin + "»";
            if (here(i, frontLabels)) return "إنت في المكان الصح — «" + steps.get(i).say() + "» باينة قدامي";
            return "لسه مش هنا — «" + steps.get(i).say() + "» مش باينة على الشاشة اللي قدامي";
        }
    }

    private static boolean hits(String got, String want) {
        if (want.length() < 3) return false;
        return got.equals(want) || got.contains(want) || want.contains(got);
    }

    /**
     * The guide for one need on one phone. The row is chosen by confidence first, so a documented path
     * beats a community one and a community one beats a guess, and a row with no path ("-") is skipped
     * rather than shown as an empty walkthrough.
     */
    public static Guide forNeed(Dict dict, String skin, String need, String app) {
        String appName = app == null || app.length() == 0 ? "إنجوبيا AI" : app;
        Guide exact = pick(dict, skin, need, appName, skin);
        if (exact != null) return exact;
        // nothing for this skin: the general path, marked as general rather than presented as his own
        Guide general = pick(dict, "Stock Android", need, appName, skin);
        if (general != null) { general.general = true; return general; }
        return new Guide(skin, need, appName, "", "", true);
    }

    /** The best row for exactly this skin, or null when the table has none. */
    private static Guide pick(Dict dict, String skin, String need, String appName, String label) {
        Dict.Row best = null;
        int bestRank = -1;
        if (dict != null) {
            for (int i = 0; i < dict.rows.size(); i++) {
                Dict.Row r = dict.rows.get(i);
                if (!Dict.OEM_PATH.equals(r.kind) || r.dropped()) continue;
                if (!sameSkin(r.app, skin) || !sameNeed(r.key, need)) continue;
                int rank = rank(r);
                if (rank < 0) continue;
                if (rank > bestRank) { bestRank = rank; best = r; }
            }
        }
        if (best == null) return null;
        Guide g = new Guide(label, need, appName, best.confidence, best.source, false);
        String[] parts = best.hint.split(">");
        for (int i = 0; i < parts.length; i++) {
            String raw = cleanStep(parts[i], appName);
            if (raw.length() == 0) continue;
            String ar = translate(raw, appName);
            g.steps.add(new Step(raw, ar, !ar.equals(raw)));
        }
        if (g.steps.isEmpty()) return null;
        return g;
    }

    /** documented 2, community 1, model 0, and a row with no path at all is not a candidate. */
    static int rank(Dict.Row r) {
        if (!r.hasHint()) return -1;
        if (r.isDocumented()) return 2;
        if (r.isCommunity()) return 1;
        if (r.isModel()) return 0;
        return -1;
    }

    static boolean sameSkin(String rowApp, String skin) {
        String a = rowApp == null ? "" : rowApp.trim().toLowerCase(java.util.Locale.ROOT);
        String b = skin == null ? "" : skin.trim().toLowerCase(java.util.Locale.ROOT);
        if (a.equals(b)) return true;
        // the table writes the stock rows both ways
        return a.startsWith("stock") && b.startsWith("stock");
    }

    /** The table names the same need two ways ("allow autostart" and "autostart"), so both answer. */
    static boolean sameNeed(String rowKey, String need) {
        String a = rowKey == null ? "" : rowKey.trim().toLowerCase(java.util.Locale.ROOT);
        String b = need == null ? "" : need.trim().toLowerCase(java.util.Locale.ROOT);
        if (a.equals(b)) return true;
        if (b.contains("autostart") || b.contains("auto launch")) return a.contains("autostart") || a.contains("auto launch");
        if (b.contains("battery")) return a.contains("battery");
        if (b.contains("accessibility")) return a.contains("accessibility");
        return false;
    }

    /** A step as the table writes it, with the app's own name where the path says [App]. */
    static String cleanStep(String raw, String app) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.length() == 0 || s.equals("-")) return "";
        s = s.replace("[App]", app).replace("[Service]", app).replace("[app]", app).replace("[service]", app);
        return s;
    }

    /**
     * The settings words he will actually see in Arabic. Only the terms the paths use are here, and a
     * term that is not here is shown as the phone writes it rather than invented.
     */
    static final String[][] TERMS = {
            {"Settings", "الإعدادات"},
            {"System settings", "إعدادات النظام"},
            {"Additional settings", "إعدادات إضافية"},
            {"Additional Settings", "إعدادات إضافية"},
            {"Accessibility", "إمكانية الوصول"},
            {"Downloaded apps", "التطبيقات التي تم تنزيلها"},
            {"Installed apps", "التطبيقات المثبتة"},
            {"Apps", "التطبيقات"},
            {"App management", "إدارة التطبيقات"},
            {"Manage apps", "إدارة التطبيقات"},
            {"App permissions", "أذونات التطبيق"},
            {"Permissions", "الأذونات"},
            {"Auto launch", "التشغيل التلقائي"},
            {"Auto-launch", "التشغيل التلقائي"},
            {"Autostart", "التشغيل التلقائي"},
            {"Background autostart", "التشغيل التلقائي في الخلفية"},
            {"Battery", "البطارية"},
            {"Battery usage", "استهلاك البطارية"},
            {"App battery usage", "استهلاك البطارية للتطبيق"},
            {"Allow background activity", "السماح بالنشاط في الخلفية"},
            {"Allow background usage", "السماح بالاستخدام في الخلفية"},
            {"Unrestricted", "غير مقيّد"},
            {"Background usage limits", "حدود استخدام الخلفية"},
            {"Never sleeping apps", "تطبيقات لا تنام أبداً"},
            {"Special access", "وصول خاص"},
            {"Optimize battery usage", "تحسين استهلاك البطارية"},
            {"Battery saver", "موفّر البطارية"},
            {"No restrictions", "بدون قيود"},
            {"Battery & Performance", "البطارية والأداء"},
            {"Manage apps battery usage", "إدارة استهلاك البطاريات"},
            {"Choose apps", "اختيار التطبيقات"},
            {"Security", "الأمان"},
            {"High background power consumption", "استهلاك عالي للبطارية في الخلفية"},
            {"Battery & performance", "البطارية والأداء"},
            {"Your app", "التطبيق بتاعك"},
            {"Enable", "تفعيل"},
            {"Turn on", "تفعيل"},
            {"On", "مفعّل"}
    };

    /**
     * One step in Arabic. Alternatives ("A / B") and parenthetical variants are kept, because his phone
     * may show either, and an untranslated step is returned as written instead of being guessed at.
     */
    static String translate(String raw, String app) {
        String s = raw.trim();
        String paren = "";
        int open = s.indexOf('(');
        if (open > 0) {
            int close = s.indexOf(')', open);
            if (close > open) {
                paren = s.substring(open + 1, close).trim();
                s = (s.substring(0, open) + s.substring(close + 1)).trim();
            }
        }
        if (s.startsWith("or ")) s = s.substring(3).trim();
        String[] alts = s.split("/");
        StringBuilder out = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < alts.length; i++) {
            String one = alts[i].trim();
            if (one.length() == 0) continue;
            String ar = term(one);
            if (ar == null) { if (alts.length == 1) return raw.trim(); continue; }
            if (out.length() > 0) out.append(" أو ");
            out.append(ar);
            any = true;
        }
        if (!any) return raw.trim();
        if (paren.length() > 0) {
            String p = term(paren);
            if (p == null && paren.toLowerCase(java.util.Locale.ROOT).startsWith("or ")) p = term(paren.substring(3).trim());
            if (p != null && !out.toString().contains(p)) out.append(" أو ").append(p);
        }
        return out.toString();
    }

    private static String term(String one) {
        for (int i = 0; i < TERMS.length; i++) {
            if (TERMS[i][0].equalsIgnoreCase(one)) return TERMS[i][1];
        }
        return null;
    }
}
