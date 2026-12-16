package ai.ingobia.voice;

/**
 * Two shapes the recogniser produces that the app has to survive: a word with a letter missing, and a «و» stuck to the
 * front of the next word. Measured through the order the app actually runs, not on the corrector alone.
 */
public class LetterWaw {

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String[] kind = {
                "MISSING", "افتح وتساب", "افتح واتساب", "MISSING", "كلم مامه", "كلم ماما",
                "MISSING", "نبهني بعد ساعه", "نبهني بعد ساعة", "MISSING", "شغل يوتيوب", "شغل يوتيوب",
                "MISSING", "روح للاعدادات", "روح للإعدادات", "MISSING", "ابعت رساله لمحمود", "ابعت رسالة لمحمود",
                "MISSING", "افتح الانتجرام", "افتح إنستجرام", "MISSING", "قوللي الجو", "قوللي الجو",
                "WAW", "وافتح واتساب", "افتح واتساب", "WAW", "واقفل النور", "اقفل النور",
                "WAW", "وكلم ماما", "كلم ماما", "WAW", "وشغل يوتيوب", "شغل يوتيوب",
                "WAW", "وابعت رسالة لمحمود", "ابعت رسالة لمحمود", "WAW", "ونبهني بعد ساعة", "نبهني بعد ساعة",
                "WAW", "وقولي الجو عامل ايه", "قوللي الجو عامل ايه", "WAW", "وافتح الكاميرا", "افتح الكاميرا",
                "WAW", "ووروح للاعدادات", "روح للإعدادات", "WAW", "ومسح الرسالة", "امسح الرسالة",
        };
        String[] out = new String[1];
        int same = 0, changed = 0, n = 0;
        for (int i = 0; i < kind.length; i += 3) {
            String k = kind[i], sent = kind[i + 1], plain = kind[i + 2];
            String got = ShippedPath.act(sent, true, true, out);
            String base = ShippedPath.act(plain, true, true, out);
            n++;
            boolean ok = got != null && got.equals(base);
            if (ok) same++; else changed++;
            System.out.println((ok ? "same   " : "DIFFER ") + k + "  «" + sent + "» -> " + got
                    + "   | plain -> " + base);
        }
        System.out.println("LETTER/WAW: " + n + " rows, " + same + " same as the plain sentence, " + changed + " differ");
    }
}
