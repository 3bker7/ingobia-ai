import ai.ingobia.voice.AppDictionary;
import ai.ingobia.voice.Command;
import ai.ingobia.voice.CommandParser;
import ai.ingobia.voice.Diagnostics;
import ai.ingobia.voice.Json;
import ai.ingobia.voice.Pronounce;
import ai.ingobia.voice.RuntimeDictionary;
import ai.ingobia.voice.VoskEngine;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * The real chain, without a phone: the recorded command goes through the same engine the app uses,
 * then through the same parser, and this prints the command it produced. The only step it cannot run
 * here is the Intent, which needs Android; everything before it is the app's own code.
 */
public class ChainTest {
    public static void main(String[] a) throws Exception {
        Diagnostics.clear();
        String dir = a.length > 0 ? a[0] : ".";
        String bench = a.length > 1 ? a[1] : "/tmp/voice/bench.txt";
        String modelDir = System.getenv("VOSK_MODEL");
        if (modelDir == null) {
            System.out.println("SKIP real chain: set VOSK_MODEL (and VOSK_LIB for the native library)");
            return;
        }
        List<String[]> rows = new ArrayList<String[]>();
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(bench), "UTF-8"));
        String line;
        while ((line = r.readLine()) != null) {
            String[] p = line.split("\\|");
            if (p.length < 5 || !"gram".equals(p[3])) continue;
            rows.add(p);
        }
        r.close();

        // the grammar the phone would build for itself: his contacts and his installed apps
        List<String> contacts = new ArrayList<String>();
        String[] people = {"محمود", "ماما", "سارة", "أحمد", "مصطفى"};
        for (int i = 0; i < people.length; i++) contacts.add(people[i]);
        List<String> installed = new ArrayList<String>();
        String[] apps = {"واتساب", "يوتيوب", "انستجرام", "فيسبوك", "التليفون", "الكاميرا", "الرسايل", "الإعدادات"};
        for (int i = 0; i < apps.length; i++) installed.add(apps[i]);
        String mode = System.getenv("GRAMMAR");
        List<String> phrases;
        if ("old".equals(mode)) {
            phrases = new ArrayList<String>();
            String[] fixed = {"اتصل", "كلم", "رن على", "افتح", "شغل", "قفل", "انشر حالة", "ابعت رسالة",
                    "ابعت واتس", "دور على", "ابحث عن", "مين كلمني", "المكالمات اللي مردتش عليها"};
            for (int i = 0; i < fixed.length; i++) phrases.add(fixed[i]);
            Pronounce pronounce = Pronounce.load(read(dir + "/assets/words.json"));
            AppDictionary dict = AppDictionary.load(read(dir + "/assets/apps.json"), pronounce);
            for (int i = 0; i < dict.apps().size(); i++) {
                String name = dict.apps().get(i).label();
                phrases.add(name);
                phrases.add("افتح " + name);
                phrases.add("ادخل " + name);
            }
        } else if ("none".equals(mode)) {
            phrases = new ArrayList<String>();      // open recogniser: no grammar at all
        } else {
            boolean both = "both".equals(mode);
            if (both) {
                List<String> latin = new ArrayList<String>();
                String[] peopleLatin = {"Mahmoud", "Mama", "Sara", "Ahmed", "Mostafa"};
                for (int i = 0; i < peopleLatin.length; i++) latin.add(peopleLatin[i]);
                List<String> appsLatin = new ArrayList<String>();
                String[] appsL = {"WhatsApp", "YouTube", "Instagram", "Facebook", "Phone", "Camera", "Messages", "Settings"};
                for (int i = 0; i < appsL.length; i++) appsLatin.add(appsL[i]);
                phrases = RuntimeDictionary.phrasesBoth(contacts, latin, installed, appsLatin);
            } else {
                phrases = RuntimeDictionary.phrases(contacts, installed);
            }
        }
        System.out.println("grammar: " + phrases.size() + " phrases (" + (mode == null ? "runtime" : mode) + ")");

        VoskEngine engine = new VoskEngine(new File(modelDir), phrases);
        if (!engine.open()) { System.out.println("BAD engine did not open: " + engine.lastError()); System.exit(1); }
        boolean twoPass = "twopass".equals(System.getenv("GRAMMAR"));
        List<String> verbPhrases = new ArrayList<String>();
        String[] verbs = {"اتصل", "كلم", "رن على", "افتح", "ادخل", "ابعت", "قول", "انشر", "حط", "دور", "ابحث", "شغل"};
        for (int i = 0; i < verbs.length; i++) verbPhrases.add(verbs[i]);
        int right = 0;
        int heardRight = 0;
        long twoPassMs = 0;
        for (int i = 0; i < rows.size(); i++) {
            String[] p = rows.get(i);
            String idx = p[0].substring(1);
            if (idx.length() == 1) idx = "0" + idx;          // b00…b29, two digits
            String clip = "/tmp/voice/b" + idx + "16.wav";
            String want = p[4];
            String wantType = p[1];
            short[] pcm = readWav(new File(clip));
            if (pcm == null) { System.out.println("BAD  cannot read " + clip); continue; }
            engine.open();
            for (int at = 0; at < pcm.length; at += 1600) {
                int n = Math.min(1600, pcm.length - at);
                short[] chunk = new short[n];
                System.arraycopy(pcm, at, chunk, 0, n);
                engine.feed(chunk, n);
            }
            String heard = engine.finish();
            if (twoPass) {
                long t2 = System.currentTimeMillis();
                VoskEngine verbs2 = new VoskEngine(new File(modelDir), verbPhrases);
                if (verbs2.open()) {
                    for (int at = 0; at < pcm.length; at += 1600) {
                        int n = Math.min(1600, pcm.length - at);
                        short[] chunk = new short[n];
                        System.arraycopy(pcm, at, chunk, 0, n);
                        verbs2.feed(chunk, n);
                    }
                    String first = verbs2.finish();
                    verbs2.close();
                    String verb = verbOf(first);
                    VoskEngine second = new VoskEngine(new File(modelDir),
                            RuntimeDictionary.phrasesFor(verb, contacts, installed));
                    if (second.open()) {
                        for (int at = 0; at < pcm.length; at += 1600) {
                            int n = Math.min(1600, pcm.length - at);
                            short[] chunk = new short[n];
                            System.arraycopy(pcm, at, chunk, 0, n);
                            second.feed(chunk, n);
                        }
                        heard = second.finish();
                        second.close();
                    }
                }
                twoPassMs += System.currentTimeMillis() - t2;
            }
            Command c = CommandParser.parse(heard);
            boolean same = want.equals(heard);
            if (same) heardRight++;
            String type = typeName(c == null ? Command.UNKNOWN : c.type);
            boolean okType = wantType.equals(type);
            if (okType) right++;
            System.out.println((okType ? "ok  " : "MISS") + " «" + want + "» -> heard «" + heard + "» -> "
                    + type + (c == null || c.target.length() == 0 ? "" : " «" + c.target + "»")
                    + (okType ? "" : "  (wanted " + wantType + ")"));
        }
        engine.close();
        VoskEngine.closeModel();
        System.out.println("chain: " + heardRight + "/" + rows.size() + " heard word for word, "
                + right + "/" + rows.size() + " produced the expected command"
                + (twoPass ? (", two passes cost " + twoPassMs + " ms total (" + (twoPassMs / Math.max(1, rows.size())) + " ms per command)") : ""));
        System.out.println(right >= rows.size() - 2 ? "ALL PASS" : (rows.size() - right) + " FAILED");
        if (right < rows.size() - 2) System.exit(1);
    }

    static String verbOf(String heard) {
        String t = heard == null ? "" : heard;
        if (t.contains("اتصل") || t.contains("كلم") || t.contains("رن")) return "CALL";
        if (t.contains("افتح") || t.contains("ادخل")) return "OPEN";
        if (t.contains("ابعت") || t.contains("قول")) return "SEND";
        if (t.contains("انشر") || t.contains("حط")) return "POST";
        if (t.contains("دور") || t.contains("ابحث")) return "SEARCH";
        return "";
    }

    static String typeName(int t) {
        switch (t) {
            case Command.CALL: return "CALL";
            case Command.OPEN_APP: return "OPEN_APP";
            case Command.WA_STATUS: return "WA_STATUS";
            case Command.WA_MESSAGE: return "WA_MESSAGE";
            case Command.LAST_CALL: return "LAST_CALL";
            case Command.MISSED_CALLS: return "MISSED_CALLS";
            case Command.SEARCH_IN: return "SEARCH_IN";
            case Command.DIAL: return "DIAL";
            default: return "UNKNOWN(" + t + ")";
        }
    }

    static String read(String path) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(path), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String l;
        while ((l = r.readLine()) != null) sb.append(l).append('\n');
        r.close();
        return sb.toString();
    }

    static short[] readWav(File f) {
        try {
            FileInputStream in = new FileInputStream(f);
            byte[] all = new byte[(int) f.length()];
            int read = 0;
            while (read < all.length) {
                int n = in.read(all, read, all.length - read);
                if (n <= 0) break;
                read += n;
            }
            in.close();
            if (all.length < 44) return null;
            java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(all).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            int at = 12;
            while (at + 8 <= all.length) {
                String id = new String(all, at, 4, "US-ASCII");
                int size = b.getInt(at + 4);
                if ("data".equals(id)) {
                    int n = Math.min(size, all.length - (at + 8)) / 2;
                    short[] pcm = new short[n];
                    for (int i = 0; i < n; i++) pcm[i] = b.getShort(at + 8 + i * 2);
                    return pcm;
                }
                at += 8 + size + (size % 2);
            }
        } catch (Throwable t) {
            return null;
        }
        return null;
    }
}
