package ai.ingobia.voice;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * The grammar built from his own phone at the moment he speaks: the verbs he uses, the names of his
 * contacts as they are written there, and the names of the apps actually installed, with and without
 * the definite article. Whole sentences, not fragments: the measurement showed fragments drag the
 * recogniser into the nearest wrong sentence.
 *
 * Free-form speech is not thrown away: when a sentence is not in this list the caller still has the
 * open recogniser. This class only decides what the closed list may contain. Plain Java, tested off
 * the device.
 */
public final class RuntimeDictionary {

    public static final int MAX_PHRASES = 400;

    /** True when the list hit the cap, so the caller can say so instead of dropping the tail in silence. */
    public static boolean hitCap(List<String> phrases) {
        return phrases != null && phrases.size() >= MAX_PHRASES;
    }

    /**
     * One command type only: the verb pass says which, and this is the second pass. Calls get contact
     * sentences, opens get app sentences, status and search keep their own few shapes.
     */
    public static List<String> phrasesFor(String verb, List<String> contactNames, List<String> appNames) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        String v = verb == null ? "" : verb;
        if ("CALL".equals(v)) {
            if (contactNames != null) {
                for (int i = 0; i < contactNames.size() && out.size() < MAX_PHRASES; i++) {
                    String name = clean(contactNames.get(i));
                    if (name.length() == 0) continue;
                    out.add("اتصل على " + name);
                    out.add("اتصل ب" + name);
                    out.add("كلم " + name);
                    out.add("رن على " + name);
                }
            }
        } else if ("OPEN".equals(v)) {
            if (appNames != null) {
                for (int i = 0; i < appNames.size() && out.size() < MAX_PHRASES; i++) {
                    String name = clean(appNames.get(i));
                    if (name.length() == 0) continue;
                    out.add("افتح " + name);
                    out.add("افتح ال" + name);
                    out.add("ادخل " + name);
                }
            }
        } else if ("SEND".equals(v)) {
            if (contactNames != null) {
                for (int i = 0; i < contactNames.size() && out.size() < MAX_PHRASES; i++) {
                    String name = clean(contactNames.get(i));
                    if (name.length() == 0) continue;
                    out.add("ابعت رسالة ل" + name);
                    out.add("ابعت واتس ل" + name);
                    out.add("قول ل" + name + " إني جاي");
                }
            }
        } else if ("POST".equals(v)) {
            out.add("انشر حالة");
            out.add("انشر حالة صلي على النبي");
            out.add("حط حالة النهاردة جميل");
        } else if ("SEARCH".equals(v)) {
            out.add("دور على قرآن");
            out.add("ابحث عن قرآن");
            out.add("دور في يوتيوب على قرآن");
        } else {
            String[] fixed = {"مين آخر حد كلمني", "المكالمات اللي مردتش عليها", "مكالمات فايتة",
                    "شغل قرآن", "شغل سورة البقرة", "انشر حالة"};
            for (int i = 0; i < fixed.length; i++) out.add(fixed[i]);
        }
        return new ArrayList<String>(out);
    }

    private RuntimeDictionary() { }

    /**
     * Full command sentences for one phone, in both languages: the name as it is stored (Arabic or
     * Latin) and the other spelling of the same name, so he can say either and be understood the same.
     * A name that appears in two spellings is two entries in the list, nothing more.
     */
    public static List<String> phrasesBoth(List<String> contactNames, List<String> contactOther,
                                           List<String> appNames, List<String> appOther) {
        List<String> contacts = new ArrayList<String>();
        if (contactNames != null) contacts.addAll(contactNames);
        if (contactOther != null) contacts.addAll(contactOther);
        List<String> apps = new ArrayList<String>();
        if (appNames != null) apps.addAll(appNames);
        if (appOther != null) apps.addAll(appOther);
        return phrases(contacts, apps);
    }

    /** Full command sentences for one phone. Empty inputs give the fixed sentences only. */
    public static List<String> phrases(List<String> contactNames, List<String> appNames) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        String[] fixed = {"انشر حالة", "انشر حالة صلي على النبي", "مين آخر حد كلمني",
                "المكالمات اللي مردتش عليها", "مكالمات فايتة", "شغل قرآن", "شغل سورة البقرة",
                "افتح الرسايل", "افتح الإعدادات", "افتح الكاميرا", "افتح التليفون", "افتح الحاسبة"};
        for (int i = 0; i < fixed.length; i++) out.add(fixed[i]);

        if (appNames != null) {
            for (int i = 0; i < appNames.size() && out.size() < MAX_PHRASES; i++) {
                String name = clean(appNames.get(i));
                if (name.length() == 0) continue;
                out.add(name);
                out.add("افتح " + name);
                if (!name.startsWith("ال")) {
                    out.add("افتح ال" + name);
                    out.add("ال" + name);
                } else {
                    out.add("افتح " + name.substring(2));
                }
                out.add("ادخل " + name);
                out.add("دور في " + name + " على قرآن");
            }
        }
        if (contactNames != null) {
            for (int i = 0; i < contactNames.size() && out.size() < MAX_PHRASES; i++) {
                String name = clean(contactNames.get(i));
                if (name.length() == 0) continue;
                out.add("اتصل على " + name);
                out.add("اتصل ب" + name);          // «اتصل بمحمود» is how it comes out most of the time
                out.add("كلم " + name);
                out.add("رن على " + name);
                out.add("ابعت رسالة ل" + name);
                out.add("ابعت واتس ل" + name);
                out.add("قول ل" + name + " إني جاي");
                out.add("اتصل " + name);
            }
        }
        List<String> list = new ArrayList<String>(out);
        return list;
    }

    static String clean(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        boolean space = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20) { space = sb.length() > 0; continue; }
            if (space) { sb.append(' '); space = false; }
            sb.append(c);
        }
        return sb.toString().trim();
    }
}
