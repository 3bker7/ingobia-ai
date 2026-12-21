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
        String s = ((manufacturer == null ? "" : manufacturer) + " " + (brand == null ? "" : brand)).toLowerCase(java.util.Locale.ROOT);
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

    /** How sure the table is that this path is his own phone's, worst to best. */
    public static final int MODEL_EXACT = 0, SKIN_ONLY = 1, GENERAL = 2, NONE = 3;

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
        /** MODEL_EXACT, SKIN_ONLY, GENERAL or NONE: what the intro is allowed to promise. */
        public int match = SKIN_ONLY;
        /** The phone this was written for, as the app read it, so the intro can name it. */
        public String device = "";
        /**
         * A second path the table has for the same need on the same skin, when two rows disagree. On this
         * phone the ColorOS battery need has one row from a community report and one from a model, and
         * only his screen can say which one is there: so both are shown, the chosen one first.
         */
        public String also = "";

        /** The other path, when the table disagrees with itself about this screen. */
        public String alternative() {
            if (also.length() == 0) return "";
            return "ولو المسار ده مش زي ما هو على شاشتك، في مسار تاني مكتوب لنفس الإعداد: " + also;
        }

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

        /**
         * What is said before the first step. It names his phone when the app knows it, and it never
         * promises more than the table can back: a path written for his model, a path written for his
         * skin but not his model, or the general Android path.
         */
        public String intro() {
            String who = device.length() > 0 ? "«" + device + "»" : "«" + (skin.length() == 0 ? "مش معروف عندي" : skin) + "»";
            if (missing) return "مش عندي مسار للإعداد ده على " + who + " — هدور عليه معاك من الإعدادات";
            String base = "تليفونك " + who + (skin.length() > 0 && device.length() > 0 ? " (" + skin + ")" : "")
                    + " — " + Calc.toArabicDigits(String.valueOf(steps.size()))
                    + (steps.size() == 1 ? " خطوة" : " خطوات") + " في الإعدادات";
            if (match == GENERAL) return base + "، واللي جاي هو المسار العام لأندرويد مش مسار تليفونك بالظبط — ممكن يختلف";
            if (match == SKIN_ONLY) {
                return base + "، ومفيش مسار مكتوب لتليفونك بالظبط، فده مسار " + skin
                        + " وممكن يختلف على تليفونك" + (unconfirmed ? "، ومش متأكد منه كمان" : "");
            }
            if (unconfirmed) return base + "، والمسار ده مش متأكد منه على تليفونك"
                    + (alternative().length() > 0 ? " — " + alternative() : "");
            return base + "، والمسار ده متأكد منه على تليفونك"
                    + (alternative().length() > 0 ? " — " + alternative() : "");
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
        return forDevice(dict, Device.skinOnly(skin), need, app);
    }

    /**
     * The guide for one need on one phone. A row written for his model wins, then any row for his skin,
     * and only then the general Android path - each one saying which of the three it is, because he
     * follows it with his own finger and a confident wrong path is worse than an honest general one.
     */
    public static Guide forDevice(Dict dict, Device d, String need, String app) {
        String appName = app == null || app.length() == 0 ? "إنجوبيا AI" : app;
        String skin = d == null ? "" : d.skin;
        String model = d == null ? "" : d.model;
        Guide exact = pick(dict, skin, need, appName, skin, model);
        if (exact != null) {
            exact.match = MODEL_EXACT;
            exact.device = model;
            return exact;
        }
        Guide skinOnly = pick(dict, skin, need, appName, skin, "");
        if (skinOnly != null) {
            skinOnly.match = SKIN_ONLY;
            skinOnly.device = model;
            return skinOnly;
        }
        // nothing for this skin: the general path, marked as general rather than presented as his own
        Guide general = pick(dict, "Stock Android", need, appName, skin, "");
        if (general != null) {
            general.general = true;
            general.match = GENERAL;
            general.device = model;
            return general;
        }
        Guide none = new Guide(skin, need, appName, "", "", true);
        none.match = NONE;
        none.device = model;
        return none;
    }

    /** The model a row was written for, when its note says so: "model:CPH1923". "" for every other row. */
    static String rowModel(Dict.Row r) {
        String note = r == null ? "" : r.note;
        if (note == null) return "";
        String low = note.trim().toLowerCase(java.util.Locale.ROOT);
        if (!low.startsWith("model:")) return "";
        return note.trim().substring(6).trim();
    }

    /**
     * The best row for this skin and, when a model is given, for that model only. An empty model means
     * "any row for the skin", which is what the fallback asks for.
     */
    private static Guide pick(Dict dict, String skin, String need, String appName, String label, String model) {
        Dict.Row best = null;
        int bestRank = -1;
        Dict.Row second = null;
        int secondRank = -1;
        if (dict != null) {
            for (int i = 0; i < dict.rows.size(); i++) {
                Dict.Row r = dict.rows.get(i);
                if (!Dict.OEM_PATH.equals(r.kind) || r.dropped()) continue;
                if (!sameSkin(r.app, skin) || !sameNeed(r.key, need)) continue;
                if (model != null && model.length() > 0 && !model.equalsIgnoreCase(rowModel(r))) continue;
                int rank = rank(r);
                if (rank < 0) continue;
                if (rank > bestRank) {
                    second = best; secondRank = bestRank;
                    bestRank = rank; best = r;
                } else if (rank > secondRank) {
                    secondRank = rank; second = r;
                }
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
        // a second row for the same need that says something different is a real disagreement, and the
        // honest answer is to show both rather than to pick one and sound sure
        if (second != null && second.hint != null && !second.hint.equals(best.hint)) {
            String[] alt = second.hint.split(">");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < alt.length; i++) {
                String raw = cleanStep(alt[i], appName);
                if (raw.length() == 0) continue;
                if (sb.length() > 0) sb.append(" › ");
                sb.append(translate(raw, appName));
            }
            g.also = sb.toString();
        }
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
            // «Auto launch / Auto-launch» are one word twice: he must not read the same step twice
            if (out.indexOf(ar) >= 0) continue;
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
