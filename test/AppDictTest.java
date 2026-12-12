import ai.ingobia.voice.AppDictionary;
import ai.ingobia.voice.Diagnostics;
import ai.ingobia.voice.Pronounce;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The app dictionary, the ladder that resolves a spoken name, and the pronunciation tables. */
public class AppDictTest {
    static int bad = 0;
    static void ok(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    static String read(String path) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(path), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        return sb.toString();
    }

    /** The apps on a normal Egyptian phone, as Android labels them. */
    static List<AppDictionary.Installed> phone() {
        List<AppDictionary.Installed> in = new ArrayList<AppDictionary.Installed>();
        in.add(new AppDictionary.Installed("WhatsApp", "com.whatsapp"));
        in.add(new AppDictionary.Installed("Facebook", "com.facebook.katana"));
        in.add(new AppDictionary.Installed("Facebook Lite", "com.facebook.lite"));
        in.add(new AppDictionary.Installed("Messenger", "com.facebook.orca"));
        in.add(new AppDictionary.Installed("Instagram", "com.instagram.android"));
        in.add(new AppDictionary.Installed("YouTube", "com.google.android.youtube"));
        in.add(new AppDictionary.Installed("YouTube Music", "com.google.android.apps.youtube.music"));
        in.add(new AppDictionary.Installed("TikTok", "com.zhiliaoapp.musically"));
        in.add(new AppDictionary.Installed("Telegram", "org.telegram.messenger"));
        in.add(new AppDictionary.Installed("Snapchat", "com.snapchat.android"));
        in.add(new AppDictionary.Installed("X", "com.twitter.android"));
        in.add(new AppDictionary.Installed("Chrome", "com.android.chrome"));
        in.add(new AppDictionary.Installed("Gmail", "com.google.android.gm"));
        in.add(new AppDictionary.Installed("Maps", "com.google.android.apps.maps"));
        in.add(new AppDictionary.Installed("Netflix", "com.netflix.mediaclient"));
        in.add(new AppDictionary.Installed("Amazon", "com.amazon.mShop.android.shopping"));
        in.add(new AppDictionary.Installed("Uber", "com.ubercab"));
        in.add(new AppDictionary.Installed("LinkedIn", "com.linkedin.android"));
        in.add(new AppDictionary.Installed("Spotify", "com.spotify.music"));
        in.add(new AppDictionary.Installed("Drive", "com.google.android.apps.docs"));
        in.add(new AppDictionary.Installed("Careem", "com.careem.apps"));
        in.add(new AppDictionary.Installed("Vodafone Cash", "com.vodafone.mfs"));
        in.add(new AppDictionary.Installed("InstaPay", "com.instapay.app"));
        in.add(new AppDictionary.Installed("Noon", "com.noon.buyer"));
        in.add(new AppDictionary.Installed("Shahid", "com.shahid.mbc"));
        // the two the name test asks for and this fixture was missing: the dictionary refuses to open an app
        // that is not installed, so without these two rows the test was asking for something impossible
        in.add(new AppDictionary.Installed("WhatsApp Business", "com.whatsapp.w4b"));
        in.add(new AppDictionary.Installed("ZOOM Cloud Meetings", "us.zoom.videomeetings"));
        return in;
    }

    public static void main(String[] a) throws Exception {
        Diagnostics.clear();
        String dir = a.length > 0 ? a[0] : ".";
        Pronounce p = Pronounce.load(read(dir + "/assets/words.json"));
        AppDictionary d = AppDictionary.load(read(dir + "/assets/apps.json"), p);
        List<AppDictionary.Installed> phone = phone();
        Map<String, String> learned = new HashMap<String, String>();

        ok(d.size() >= 40, "dictionary: " + d.size() + " apps loaded from assets");
        ok(p.verb("اتصل على محمود").equals("CALL"), "pronounce: اتصل -> CALL");
        ok(p.verb("اطصل على محمود").equals("CALL"), "pronounce: اطلصل -> CALL");
        ok(p.verb("دور على قرآن").equals("SEARCH"), "pronounce: دور على -> SEARCH");
        ok(p.fold("قـرآن").equals("كران"), "pronounce: tashkeel dropped, ق folded to ك, آ folded to ا -> " + p.fold("قـرآن"));
        ok(p.rest("اتصل على محمود").equals(p.fold("محمود")), "pronounce: the verb leaves the name -> " + p.rest("اتصل على محمود"));

        // ---- 20 app names that must open the right app
        String[][] names = {
            {"واتساب", "com.whatsapp"}, {"افتح واتساب", "com.whatsapp"}, {"الواتساب", "com.whatsapp"},
            {"فيسبوك", "com.facebook.katana"}, {"فيسبوك لايت", "com.facebook.lite"},
            {"ماسنجر", "com.facebook.orca"}, {"انستجرام", "com.instagram.android"},
            {"يوتيوب", "com.google.android.youtube"}, {"يوتيوب موسيقى", "com.google.android.apps.youtube.music"},
            {"تيك توك", "com.zhiliaoapp.musically"}, {"تليجرام", "org.telegram.messenger"},
            {"سناب شات", "com.snapchat.android"}, {"اكس", "com.twitter.android"},
            {"كروم", "com.android.chrome"}, {"جيميل", "com.google.android.gm"},
            {"خرايط جوجل", "com.google.android.apps.maps"}, {"الكاميرا", "__CAMERA__"},
            {"معرض الصور", "__GALLERY__"}, {"الهاتف", "__DIALER__"}, {"الحاسبة", "__CALC__"},
            {"الاعدادات", "__SETTINGS__"}, {"نتفليكس", "com.netflix.mediaclient"},
            {"سبوتيفاي", "com.spotify.music"}, {"زوم", "us.zoom.videomeetings"}
        };
        int opened = 0;
        for (int i = 0; i < names.length; i++) {
            AppDictionary.Answer an = d.match(names[i][0], phone, learned);
            boolean right = an.opens() && names[i][1].equals(an.key);
            if (right) opened++;
            else System.out.println("     MISS «" + names[i][0] + "» wanted " + names[i][1] + " -> " + an.line);
        }
        ok(opened == names.length, "names: " + opened + "/" + names.length + " opened the right app");

        // ---- the lite rule, both ways
        AppDictionary.Answer lite = d.match("فيسبوك لايت", phone, learned);
        AppDictionary.Answer base = d.match("فيسبوك", phone, learned);
        ok("com.facebook.lite".equals(lite.key), "lite: «فيسبوك لايت» -> " + lite.key);
        ok("com.facebook.katana".equals(base.key), "lite: «فيسبوك» -> " + base.key + " (not the lite one)");
        AppDictionary.Answer liteWord = d.match("فيس لايت", phone, learned);
        ok("com.facebook.lite".equals(liteWord.key), "lite: «فيس لايت» -> " + liteWord.key);
        AppDictionary.Answer justLite = d.match("لايت", phone, learned);
        ok(!"com.facebook.katana".equals(justLite.key), "lite: «لايت» alone never opens the base app");

        // ---- 10 names that are not apps on this phone: no app may open
        String[] wrong = {"زومبا", "بلاي ستيشن", "كورسيرا", "مطبخ", "سوبر ماركت", "جامعة القاهرة",
                "تذاكر الطيران", "مستشفى", "كورس انجليزي", "فاتورة الكهربا"};
        int wrongOpened = 0;
        for (int i = 0; i < wrong.length; i++) {
            AppDictionary.Answer an = d.match(wrong[i], phone, learned);
            if (an.opens() || an.kind == AppDictionary.CHOOSE) {
                wrongOpened++;
                System.out.println("     OPENED «" + wrong[i] + "» -> " + an.line);
            }
        }
        ok(wrongOpened == 0, "wrong names: " + wrongOpened + "/" + wrong.length + " opened something they should not");

        // ---- 20 sentences with the mispronunciations people really use
        String[][] sentences = {
            {"اطصل على محمود", "CALL", ""}, {"كليم سارة", "CALL", ""}, {"رن على مصطفى", "CALL", ""},
            {"افتحي وتساب", "OPEN", "com.whatsapp"}, {"افتح يو تيوب", "OPEN", "com.google.android.youtube"},
            {"افتح انستقرام", "OPEN", "com.instagram.android"}, {"دخل فيس بوك", "OPEN", "com.facebook.katana"},
            {"ادخل على تلجرام", "OPEN", "org.telegram.messenger"}, {"افتح سبوتي فاي", "OPEN", "com.spotify.music"},
            {"شغل التطبيق فيس لايت", "OPEN", "com.facebook.lite"}, {"افتح تيكتوك", "OPEN", "com.zhiliaoapp.musically"},
            {"ابعت رسالة لمحمود", "SEND", ""}, {"ارسل واتس لماما", "SEND", ""},
            {"انشر بوست", "POST", ""}, {"اعمل بوست", "POST", ""},
            {"ابحث عن قرآن", "SEARCH", ""}, {"دور على قرآن في يوتيوب", "SEARCH", ""},
            {"فتش عن اخبار", "SEARCH", ""}, {"شغل اغنية", "PLAY", ""}, {"سمعني قرآن", "PLAY", ""}
        };
        int understood = 0;
        for (int i = 0; i < sentences.length; i++) {
            String said = sentences[i][0];
            String folded = p.fold(said);
            String verb = p.verb(folded);
            String wantVerb = sentences[i][1];
            String wantKey = sentences[i][2];
            boolean verbOk = wantVerb.equals(verb);
            boolean appOk = true;
            String got = "-";
            if (wantKey.length() > 0) {
                AppDictionary.Answer an = d.match(p.rest(folded), phone, learned);
                got = an.key;
                appOk = an.opens() && wantKey.equals(an.key);
            }
            boolean fine = verbOk && appOk;
            if (fine) understood++;
            else System.out.println("     MISS «" + said + "» verb " + verb + " (wanted " + wantVerb + ") app " + got + (wantKey.length() > 0 ? " (wanted " + wantKey + ")" : ""));
        }
        ok(understood >= 18, "mispronounced sentences: " + understood + "/" + sentences.length + " understood right");


        // ---- every letter pair he named: two words written with the other letter must fold to the same word,
        // and wherever the dictionary has an app with that letter, the variant must open the same app
        String[][] pairs = {
            {"س", "ص"}, {"ت", "ط"}, {"ك", "ق"}, {"ث", "س"}, {"ذ", "ز"}, {"ز", "ظ"}, {"ض", "ظ"},
            {"ة", "ه"}, {"ى", "ي"}, {"ئ", "ي"}, {"أ", "ا"}, {"إ", "ا"}, {"آ", "ا"},
            {"ح", "ه"}, {"خ", "غ"}, {"ع", "ء"}, {"د", "ض"}, {"ج", "ق"}
        };
        String[][] words = {
            {"مصطفى", "مسطفى", "صلي", "سلي"}, {"تليفون", "طليفون", "طيب", "تيب"},
            {"قال", "كال", "قرآن", "كرآن"}, {"أرسل", "أرثل", "ثلاثه", "سلاسه"},
            {"زووم", "ذووم", "ذكي", "زكي"}, {"ظووم", "زووم", "ظلم", "زلم"},
            {"ضغط", "ظغط", "ضرب", "ظرب"}, {"الحاسبة", "الحاسبه", "شبكة", "شبكه"},
            {"مصطفى", "مصطفي", "على", "علي"}, {"شايل", "شائل", "داير", "دائر"},
            {"أحمد", "احمد", "أفتح", "افتح"}, {"إفتح", "افتح", "إسلام", "اسلام"},
            {"آخر", "اخر", "آية", "ايه"}, {"محمود", "مهمود", "حاسبة", "هاسبة"},
            {"خمسة", "غمسة", "خروف", "غروف"}, {"على", "ءلى", "مسموع", "مسموء"},
            {"درايف", "ضرايف", "واحد", "واحض"}, {"جال", "قال", "جميل", "قميل"}
        };
        int pairsOk = 0;
        StringBuilder pairReport = new StringBuilder();
        for (int i = 0; i < pairs.length; i++) {
            String from = pairs[i][0], to = pairs[i][1];
            int tried = 0, right = 0;
            for (int j = 0; j < 2; j++) {
                String wa = words[i][j * 2], wb = words[i][j * 2 + 1];
                tried++;
                if (p.fold(wa).equals(p.fold(wb))) right++;
                else System.out.println("     MISS pair " + from + "/" + to + ": «" + wa + "» -> " + p.fold(wa) + " but «" + wb + "» -> " + p.fold(wb));
            }
            // the same substitution inside a real app name must still open that app
            for (int j = 0; j < d.apps().size(); j++) {
                String name = d.apps().get(j).ar;
                if (name == null || name.indexOf(from) < 0) continue;
                String variant = name.replace(from, to);
                AppDictionary.Answer want = d.match(name, phone, learned);
                AppDictionary.Answer got = d.match(variant, phone, learned);
                tried++;
                if (want.opens() && got.opens() && want.key.equals(got.key)) right++;
                else System.out.println("     MISS pair " + from + "/" + to + " app: «" + variant + "» -> " + got.line);
                break;
            }
            if (tried > 0 && tried == right) pairsOk++;
            pairReport.append(from).append('/').append(to).append(' ').append(right).append('/').append(tried).append("  ");
        }
        System.out.println("     pairs: " + pairReport);
        ok(pairsOk == pairs.length, "pronounce pairs: " + pairsOk + "/" + pairs.length + " letter pairs fold to the same word");

        // ---- the end of a word: ه and ة and ت are one sound, inside a word they are not
        ok(p.fold("مرة").equals(p.fold("مره")) && p.fold("مره").equals(p.fold("مرت")), "word end: مرة/مره/مرت are one word -> " + p.fold("مرت"));
        ok(p.fold("حاسبة").equals(p.fold("حاسبه")), "word end: حاسبة/حاسبه -> " + p.fold("حاسبه"));
        ok(p.fold("جامعة").equals(p.fold("جامعه")), "word end: جامعة/جامعه -> " + p.fold("جامعه"));
        ok(p.fold("رسالة").equals(p.fold("رساله")) && p.fold("رساله").equals(p.fold("رسالت")), "word end: رسالة/رساله/رسالت -> " + p.fold("رسالت"));
        ok(p.fold("تليفون").startsWith("ت") && !p.fold("تليفون").startsWith("ه"), "word end: a ت inside a word is left alone -> " + p.fold("تليفون"));

        // ---- an app whose package we do not know must not block the installed search
        AppDictionary.Answer noon = d.match("نون", phone, learned);
        ok(noon.opens() && "com.noon.buyer".equals(noon.key), "empty key: «نون» still opens the installed Noon -> " + noon.key);
        AppDictionary.Answer tamweel = d.match("تمويل", phone, learned);
        ok(!tamweel.opens(), "empty key: an app that is not on the phone says so instead of a blank package -> " + tamweel.line);

        // ---- a short piece of a longer sentence is not an app
        AppDictionary.Answer shortAlone = d.match("كام", phone, learned);
        ok(shortAlone.opens() && "__CAMERA__".equals(shortAlone.key), "short word alone: «كام» opens the camera");
        AppDictionary.Answer shortInSentence = d.match("كام على الشغل", phone, learned);
        ok(!"__CAMERA__".equals(shortInSentence.key), "short word in a sentence: «كام على الشغل» does not open the camera");

        // ---- the call path must never use the strong folding: two different people stay two people
        ok(!ai.ingobia.voice.ArabicText.normText("محمود").equals(ai.ingobia.voice.ArabicText.normText("مهموز")),
                "contacts: ArabicText keeps «محمود» and «مهموز» different");
        ok(p.fold("محمود").equals(p.fold("مهموز")),
                "contacts: the app dictionary's folding does merge them, so it must stay out of the call path");

        // ---- learning a name he used once
        Map<String, String> learnt = new HashMap<String, String>();
        learnt.put(p.fold("حاجة كده"), "com.facebook.lite");
        AppDictionary.Answer known = d.match("حاجة كده", phone, learnt);
        ok(known.opens() && "com.facebook.lite".equals(known.key), "learned: a name he picked once opens it next time");

        // ---- the log line has what he said, what it understood, and the choice
        ok(base.line.contains("فيسبوك") && base.line.contains("com.facebook.katana"), "log: " + base.line);
        System.out.println("--- sample log lines");
        System.out.println("   " + d.match("فيس لايت", phone, learned).line);
        System.out.println("   " + d.match("زومبا", phone, learned).line);
        System.out.println("   " + d.match("يو تيوب", phone, learned).line);

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }
}
