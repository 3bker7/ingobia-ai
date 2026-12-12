// not a suite test: a probe: it prints engine answers to read, asserts nothing
import ai.ingobia.voice.Action;
import ai.ingobia.voice.Diagnostics;
import ai.ingobia.voice.Engine;
import ai.ingobia.voice.EnginePick;
import ai.ingobia.voice.Grammar;
import ai.ingobia.voice.Steps;
import ai.ingobia.voice.VoskEngine;
import ai.ingobia.voice.Words;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The engine layer without a phone: the grammar the recogniser is allowed to hear, the words coming
 * back out of its JSON, which engine may listen and why, and the learned steps store.
 * When VOSK_LIB and VOSK_MODEL are set it also runs the real streaming engine over the recorded
 * commands and prints what it heard and how long it took.
 */
public class EngineTest {
    static int bad = 0;
    static void ok(boolean c, String label) {
        if (!c) bad++;
        System.out.println((c ? "OK   " : "BAD  ") + label);
    }

    public static void main(String[] a) throws Exception {
        Diagnostics.clear();

        // ---- the words the recogniser may hear
        List<String> p = new ArrayList<String>();
        p.add("اتصل على محمود");
        p.add("اتصل على محمود");
        p.add("  كلم   محمود  ");
        p.add("");
        String g = Grammar.json(p);
        ok(g != null && g.startsWith("[\"اتصل على محمود\",\"كلم محمود\",\"[unk]\"]"), "grammar: cleaned, deduped, [unk] last -> " + g);
        ok(Grammar.json(new ArrayList<String>()) == null, "grammar: empty list is null, so no engine opens on nothing");
        List<String> q = new ArrayList<String>();
        q.add("قل \"كذا\"");
        ok(Grammar.json(q).contains("\\\"كذا\\\""), "grammar: a quote inside a command is escaped");

        // ---- the words coming back
        ok("اتصل على محمود".equals(Words.field("{\"text\" : \"اتصل على محمود\"}", "text")), "words: text field");
        ok("اتصل".equals(Words.field("{\"partial\" : \"اتصل\"}", "partial")), "words: partial field");
        ok("".equals(Words.field("{\"result\":[]}", "text")), "words: missing field is empty");
        ok("a\"b".equals(Words.field("{\"text\":\"a\\\"b\"}", "text")), "words: escaped quote unescaped");
        ok("مح".equals(Words.field("{\"text\":\"\\u0645\\u062d\"}", "text")), "words: unicode escape");

        // ---- which engine may listen, and the refusal to fall back
        EnginePick v = EnginePick.decide("vosk", true, "", true, "", false);
        ok("vosk".equals(v.name) && v.usable(), "pick: vosk ready -> vosk");
        EnginePick noFallback = EnginePick.decide("vosk", false, "الحزمة مش موجودة", true, "", true);
        ok(!noFallback.usable(), "pick: vosk chosen but not ready -> nothing listens, no fallback to whisper or google");
        ok(noFallback.screen.length() > 0 && noFallback.reason.contains("فوسك"), "pick: the refusal says why in plain words");
        ok("vosk".equals(EnginePick.decide("", true, "", false, "", false).name), "pick: unset choice -> vosk");
        ok("whisper".equals(EnginePick.decide("whisper", false, "", true, "", false).name), "pick: whisper ready -> whisper");
        ok(!EnginePick.decide("google", true, "", true, "", false).usable(), "pick: google chosen but not allowed -> nothing listens");
        ok("google".equals(EnginePick.decide("google", true, "", true, "", true).name), "pick: google allowed -> google");
        ok(!EnginePick.decide("nonsense", true, "", true, "", true).usable(), "pick: unknown choice -> nothing listens");

        // ---- the action as data, and the steps it went through
        List<String> args = new ArrayList<String>();
        args.add("صلي على النبي");
        Action act = new Action(Action.STATUS, "whatsapp", args).withStep("open").withStep("type");
        ok(Action.STATUS.equals(act.verb) && "whatsapp".equals(act.target), "action: verb and target kept as data");
        ok("صلي على النبي".equals(act.arg(0)) && "".equals(act.arg(3)), "action: argument by position, missing is empty");
        ok(act.steps.size() == 2 && act.line().contains("steps=2"), "action: steps recorded -> " + act.line());
        ok("STATUS|whatsapp".equals(act.key()), "action: key for the learned steps");

        // ---- learned steps: storage and reading only
        File store = new File(System.getProperty("java.io.tmpdir"), "ingobia-steps-test.tsv");
        if (store.isFile()) store.delete();
        List<String> none = Steps.bestSteps(store, Action.STATUS, "whatsapp");
        ok(none.isEmpty(), "steps: nothing learned yet -> empty");
        Steps.learn(store, act, true);
        Steps.learn(store, new Action(Action.OPEN, "com.whatsapp", null).withStep("launch"), true);
        List<Steps.Run> runs = Steps.recall(store, Action.STATUS, "whatsapp", 5);
        ok(runs.size() == 1 && runs.get(0).ok, "steps: one run remembered");
        List<String> best = Steps.bestSteps(store, Action.STATUS, "whatsapp");
        ok(best.size() == 2 && "open".equals(best.get(0)) && "type".equals(best.get(1)), "steps: the steps that worked come back in order");
        ok(Steps.bestSteps(store, Action.CALL, "mama").isEmpty(), "steps: another action is not mixed in");
        ok(Steps.recall(new File(store.getAbsolutePath() + ".missing"), Action.STATUS, "whatsapp", 5).isEmpty(), "steps: missing file is empty, not an error");
        store.delete();

        System.out.println("--- log");
        for (String line : Diagnostics.tail(3)) System.out.println("   " + line);

        String lib = System.getenv("VOSK_LIB");
        String model = System.getenv("VOSK_MODEL");
        String labels = System.getenv("VOSK_LABELS");
        if (lib == null || model == null || labels == null) {
            System.out.println("SKIP real engine: set VOSK_LIB, VOSK_MODEL and VOSK_LABELS to run it");
        } else {
            real(new File(model), new File(labels));
        }

        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        if (bad != 0) System.exit(1);
    }

    /** The same code the phone runs, over recorded commands: what it heard, how long, how much memory. */
    static void real(File modelDir, File labels) throws Exception {
        List<String> phrases = new ArrayList<String>();
        List<String> clips = new ArrayList<String>();
        List<String> want = new ArrayList<String>();
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(labels), "UTF-8"));
        String line;
        while ((line = r.readLine()) != null) {
            String[] p = line.split("\t");
            if (p.length < 2) continue;
            clips.add(p[0]);
            want.add(p[1]);
            phrases.add(p[1]);
        }
        r.close();

        long rss0 = rss();
        VoskEngine e = new VoskEngine(modelDir, phrases);
        long t0 = System.currentTimeMillis();
        boolean opened = e.open();
        long openMs = System.currentTimeMillis() - t0;
        ok(opened, "real: model opened in " + openMs + " ms" + (e.lastError().length() > 0 ? " — " + e.lastError() : ""));
        long rss1 = rss();
        if (!opened) return;

        int right = 0;
        long totalMs = 0;
        long audioMs = 0;
        for (int i = 0; i < clips.size(); i++) {
            short[] pcm = readWav(new File(clips.get(i)));
            if (pcm == null) { System.out.println("BAD  real: cannot read " + clips.get(i)); bad++; continue; }
            if (!e.open()) { System.out.println("BAD  real: reopen failed " + e.lastError()); bad++; break; }
            long a0 = System.currentTimeMillis();
            int block = 1600;   // 100 ms, exactly what the microphone hands over
            String partialSeen = "";
            for (int at = 0; at < pcm.length; at += block) {
                int n = Math.min(block, pcm.length - at);
                short[] chunk = new short[n];
                System.arraycopy(pcm, at, chunk, 0, n);
                e.feed(chunk, n);
                if (partialSeen.length() == 0) partialSeen = e.partial();
            }
            String heard = e.finish();
            long ms = System.currentTimeMillis() - a0;
            totalMs += ms;
            audioMs += (long) pcm.length * 1000L / 16000L;
            boolean same = want.get(i).equals(heard);
            if (same) right++;
            System.out.println("     " + (same ? "ok  " : "MISS") + " want «" + want.get(i) + "» heard «" + heard
                    + "» " + ms + " ms" + (partialSeen.length() > 0 ? " (partial «" + partialSeen + "»)" : ""));
        }
        long rss2 = rss();
        e.close();
        VoskEngine.closeModel();
        System.gc();
        Thread.sleep(200);
        long rss3 = rss();
        System.out.println("real: " + right + "/" + clips.size() + " exact, audio " + audioMs + " ms, engine "
                + totalMs + " ms (avg " + (clips.size() == 0 ? 0 : totalMs / clips.size()) + " ms/clip), open " + openMs + " ms");
        System.out.println("real: RSS before " + rss0 + " MB, with model " + rss1 + " MB (+" + (rss1 - rss0)
                + "), after close " + rss3 + " MB (freed " + (rss2 - rss3) + ")");
        ok(right >= clips.size() - 3, "real: at least " + (clips.size() - 3) + " of " + clips.size() + " heard word for word");

        // ---- what it does when nobody is talking: it must say nothing at all
        int noise = 0;
        for (int kind = 0; kind < 2; kind++) {
            for (int run = 0; run < 3; run++) {
                short[] quiet = new short[16000 * 3];
                if (kind == 1) {                       // room noise, still far below a voice
                    java.util.Random rnd = new java.util.Random(run + 7);
                    for (int i = 0; i < quiet.length; i++) quiet[i] = (short) (rnd.nextGaussian() * 60);
                }
                if (!e.open()) { System.out.println("BAD  real: reopen failed " + e.lastError()); bad++; break; }
                for (int at = 0; at < quiet.length; at += 1600) {
                    int n = Math.min(1600, quiet.length - at);
                    short[] chunk = new short[n];
                    System.arraycopy(quiet, at, chunk, 0, n);
                    e.feed(chunk, n);
                }
                String heard = e.finish();
                if (heard.length() > 0) {
                    noise++;
                    System.out.println("MISS silence (" + (kind == 0 ? "zeros" : "room noise") + " run " + run + ") heard «" + heard + "»");
                }
            }
        }
        ok(noise == 0, "real: 6 quiet turns, " + noise + " invented words");
    }

    static long rss() {
        BufferedReader r = null;
        try {
            r = new BufferedReader(new InputStreamReader(new FileInputStream("/proc/self/status")));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("VmRSS:")) {
                    return Long.parseLong(line.replaceAll("[^0-9]", "")) / 1024L;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (r != null) try { r.close(); } catch (Throwable ignored) { }
        }
        return -1;
    }

    /** 16 kHz mono PCM16, the format the microphone gives. */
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
            ByteBuffer b = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
            if (all.length < 44) return null;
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
