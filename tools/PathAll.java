package ai.ingobia.voice;

/**
 * Every sentence the day's exams are about, run through the order the app actually runs.
 *
 * <p>Ahmed's rule, 15 December: a number on a function alone has no value. This prints, per exam, how many of its
 * sentences reach the right decision on the full path, and names the ones that do not.
 */
public class PathAll {
    static int right = 0, wrong = 0;
    static StringBuilder fails = new StringBuilder();

    static String acted(String said, String[] out) throws Exception {
        return ShippedPath.act(said, true, true, out);
    }

    static void check(String set, String said, boolean ok) {
        if (ok) right++;
        else { wrong++; fails.append("  ").append(set).append(": «").append(said).append("»\n"); }
    }

    public static void main(String[] a) throws Exception {
        ShippedPath.load();
        String[] out = new String[1];

        // 1) the frame: a reminder or a note that mentions an order is not an order
        String[] frame = {"فكرني لما أوصل الشغل أكلم المدير", "فكرني أكلم المدير بكرة", "افتكرني أكلم المدير بكرة",
                "فكرني إني أكلم المدير", "نبهني أكلم المدير الصبح", "دوّن عندي إني أكلم المدير بكرة",
                "اكتب عندك إني أكلم المدير", "فكرني أبعت للمدير الرسالة", "فكرني أرد على ماما",
                "سجل إني اتصلت بالمدير", "نبهني لما أرجع أكلم بابا"};
        for (int i = 0; i < frame.length; i++) {
            String did = acted(frame[i], out);
            check("frame", frame[i], "REMIND".equals(did) || "NOTE".equals(did) || "NOTHING".equals(did) || "ASK".equals(did));
        }
        String[] calls = {"كلم المدير", "اتصل بماما", "عايز أكلم ابني", "هاتلي محمود على التليفون",
                "كلم ماما بكرة الصبح"};
        for (int i = 0; i < calls.length; i++) check("frame", calls[i], "CALL".equals(acted(calls[i], out)));
        String[] sends = {"ابعت لماما إني جاي", "قول لماما إني جاي"};
        for (int i = 0; i < sends.length; i++) check("frame", sends[i], "SEND".equals(acted(sends[i], out)));

        // 2) the torch, both directions, and the vague ones still asking
        String[][] torch = {{"شغل الكشاف", "TORCH_ON"}, {"شغل النور", "TORCH_ON"}, {"شغل الفلاش", "TORCH_ON"},
                {"الكشاف", "TORCH_ON"}, {"torch on", "TORCH_ON"}, {"شغل الكشاف ده", "TORCH_ON"},
                {"اقفل الكشاف", "TORCH_OFF"}, {"طفي النور", "TORCH_OFF"}, {"اقفل الفلاش", "TORCH_OFF"},
                {"طفي الكشاف", "TORCH_OFF"}, {"اطفي الكشاف", "TORCH_OFF"}, {"اطفي النور", "TORCH_OFF"},
                {"اطفي الفلاشة", "TORCH_OFF"}, {"اطفي النور ده", "TORCH_OFF"}, {"اقفل الكشاف ده", "TORCH_OFF"},
                {"ولع الكشاف", "TORCH_ON"}, {"ولع النور", "TORCH_ON"}, {"ولع الفلاش", "TORCH_ON"},
                {"ولع الكشاف ده", "TORCH_ON"}};
        for (int i = 0; i < torch.length; i++) {
            String did = acted(torch[i][0], out);
            String heard = out[0] == null ? torch[i][0] : out[0];
            String cap = Utilities.capability(heard);
            if (cap.length() == 0) cap = Utilities.capabilityPrefix(heard);
            boolean ok = "TORCH".equals(did) && cap.equals(torch[i][1]);
            check("torch", torch[i][0], ok);
            if (!ok) System.out.println("   torch row: «" + torch[i][0] + "» heard «" + heard + "» acted " + did + " cap " + cap);
        }
        String[] vague = {"اطفي", "اطفي ده"};
        for (int i = 0; i < vague.length; i++) check("torch", vague[i], !"TORCH".equals(acted(vague[i], out)));

        // 3) «شوف»: an app opens, a subject searches, with his own words
        String[] apps = {"شوف الواتساب", "شوف الفيسبوك", "شوف الانستجرام", "شوف يوتيوب",
                "شوف الواتساب بتاع الشغل", "شوف التليجرام", "شوف الواتساب ده"};
        for (int i = 0; i < apps.length; i++) check("see", apps[i], "OPEN".equals(acted(apps[i], out)));
        String[] subjects = {"شوف أخبار الأهلي", "شوف أخبار النهاردة", "شوف نتايج الماتش", "شوف أسعار الدولار",
                "شوف الطقس بكرة", "شوف مباراة الأهلي", "شوف الجو عامل إيه"};
        for (int i = 0; i < subjects.length; i++) {
            String did = acted(subjects[i], out);
            Command c = Entry.command(subjects[i]);
            String want = subjects[i].substring(subjects[i].indexOf(' ') + 1).trim();
            check("see", subjects[i], "SEARCH".equals(did) && c != null && want.equals(c.target));
        }
        String[] plain = {"افتح الواتساب", "افتح الفيسبوك", "افتح الكاميرا"};
        for (int i = 0; i < plain.length; i++) check("see", plain[i], "OPEN".equals(acted(plain[i], out)));
        check("see", "شغل الكشاف", "TORCH".equals(acted("شغل الكشاف", out)) || "OPEN".equals(acted("شغل الكشاف", out)));

        // 4) the reminders: the path must reach the reminder, whatever hour it resolves to
        String[] when = {"فكرني بكرة الصبح آخد الدوا", "نبهني الصبح", "نبهني 7 الصبح", "نبهني 5 العصر",
                "نبهني بعد العشا", "فكرني بكرة 10 الصبح", "نبهني بالليل", "نبهني الساعة 9",
                "فكرني قبل ما أنام آخد الدوا", "نبهني قبل النوم", "فكرني لما أرجع البيت",
                "نبهني لما أخلص الشغل", "فكرني لما أوصل", "نبهني", "فكرني بكرة آخد الدوا",
                "فكرني بكرة الظهر", "نبهني بكرة الفجر"};
        for (int i = 0; i < when.length; i++) check("when", when[i], "REMIND".equals(acted(when[i], out)));

        System.out.println("right=" + right + " wrong=" + wrong + " of " + (right + wrong));
        if (fails.length() > 0) System.out.println("not reached on the path:\n" + fails);
    }
}
