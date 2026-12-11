package ai.ingobia.voice;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;

/**
 * One button that proves the whole chain on his own phone and leaves evidence: it records through the
 * real engine, writes the exact audio it heard to a playable file, parses the command the same way the
 * microphone path does, and reports the intent that would fire. Everything it finds goes to the screen,
 * to the log and to «آخر الأخطاء», so a claim of "it works" can be checked instead of trusted.
 */
public final class SelfTest {

    public interface Report {
        void onStep(String line);
        void onDone(String summary);
    }

    private SelfTest() { }

    /** Runs the whole path once. Never on the main thread; the report comes back on a worker thread. */
    public static void run(final Context c, final String phrase, final Report report) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                StringBuilder out = new StringBuilder();
                try {
                    step(c, report, "1) المحرك: " + (Apps.localEngineActive(c) ? "محلي (Vosk)" : "المسار القديم"));
                    if (!Apps.localEngineActive(c)) {
                        done(c, report, "الحزمة مش نازلة — نزّلها الأول من الزرار تحت، وبعدها الاختبار ده هيشتغل");
                        return;
                    }
                    VoskEngine engine = new VoskEngine(VoskPack.dir(c), Apps.grammarPhrases(c));
                    long t0 = System.currentTimeMillis();
                    if (!engine.open()) {
                        done(c, report, "المحرك مش قادر يفتح: " + engine.lastError());
                        return;
                    }
                    long openMs = System.currentTimeMillis() - t0;
                    step(c, report, "2) فتح الموديل: " + openMs + " مللي");
                    StreamRecorder.Result r = StreamRecorder.capture(engine, StreamRecorder.MAX_MS, new StreamRecorder.Screen() {
                        public void heard(String partial) { }
                    });
                    engine.close();
                    step(c, report, "3) سمع: «" + (r.text == null || r.text.length() == 0 ? "-" : r.text) + "» في "
                            + r.ms + " مللي" + (r.why == null ? "" : " (" + r.why + ")"));

                    String wav = writeWav(c, r.pcm);
                    step(c, report, "4) الصوت اتسجل: " + wav);

                    if (!r.ok()) {
                        done(c, report, "مسمعتش كلام — جرّب تاني واتكلم بعد ما تقول «دوس»");
                        return;
                    }
                    String folded = Apps.pronounce(c).fold(r.text);
                    String verb = Apps.pronounce(c).verb(folded);
                    String rest = Apps.pronounce(c).rest(folded);
                    step(c, report, "5) الفعل: " + (verb.length() == 0 ? "مش معروف" : verb) + " · الهدف: «" + rest + "»");

                    Command cmd = CommandParser.parse(r.text);
                    step(c, report, "6) الأمر: " + (cmd == null ? "مرفوض" : ("type=" + cmd.type + " target=" + cmd.target)));
                    String intent = wouldFire(c, cmd, r.text);
                    step(c, report, "7) اللي هيتنفذ: " + intent);
                    done(c, report, "خلص — التفاصيل فوق وفي «آخر الأخطاء»");
                } catch (Throwable e) {
                    done(c, report, "الاختبار وقع: " + e.getClass().getSimpleName());
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    /** The exact action the runner would take, without taking it: this is the proof the box is wired. */
    static String wouldFire(Context c, Command cmd, String said) {
        if (cmd == null) return "مفيش تنفيذ — الكلام مرفوض";
        switch (cmd.type) {
            case Command.CALL: {
                Contacts.Match m = Contacts.find2(c, cmd.target);
                if (m == null || m.p == null) return "اتصال: مش لاقي «" + cmd.target + "» في جهات الاتصال";
                if (m.ambiguous) return "اتصال: «" + cmd.target + "» فيه أكتر من واحد — هيسأل «هو ده؟» الأول";
                return "اتصال بـ«" + m.p.name + "» (" + m.p.number + ") بعد تأكيد «اتصل» — ACTION_CALL";
            }
            case Command.OPEN_APP: {
                AppDictionary.Answer a = Apps.resolve(c, cmd.target);
                if (a != null && a.opens()) {
                    AppIndex.Hit h = AppIndex.hitFor(c, a.key, cmd.target);
                    if (h != null) return "فتح «" + h.label + "» — " + h.intent.getAction() + " " + h.intent.getData();
                    return "فتح «" + a.label + "» (" + a.key + ")";
                }
                return "فتح: مش لاقي «" + cmd.target + "»";
            }
            case Command.WA_STATUS:
                return "حالة واتساب: «" + cmd.target + "» — بيفتح خانة الحالة ويكتب، والنشر بتأكيد";
            case Command.WA_MESSAGE:
                return "رسالة واتساب لـ«" + cmd.target + "» — بتأكيد قبل الإرسال";
            default:
                return cmd.type + " — " + said;
        }
    }

    /** A real 16 kHz mono WAV he can play, written from the exact bytes the engine heard. */
    static String writeWav(Context c, byte[] pcm) {
        if (pcm == null || pcm.length == 0) return "مفيش صوت محفوظ";
        File dir = new File(c.getFilesDir(), "selftest");
        if (!dir.isDirectory() && !dir.mkdirs()) return "مش قادر يعمل فولدر";
        File f = new File(dir, "last-" + System.currentTimeMillis() + ".wav");
        try {
            FileOutputStream out = new FileOutputStream(f, false);
            int dataLen = pcm.length;
            int byteRate = 16000 * 2;
            byte[] h = new byte[44];
            h[0] = 'R'; h[1] = 'I'; h[2] = 'F'; h[3] = 'F';
            putInt(h, 4, 36 + dataLen);
            h[8] = 'W'; h[9] = 'A'; h[10] = 'V'; h[11] = 'E';
            h[12] = 'f'; h[13] = 'm'; h[14] = 't'; h[15] = ' ';
            putInt(h, 16, 16);
            putShort(h, 20, 1);
            putShort(h, 22, 1);
            putInt(h, 24, 16000);
            putInt(h, 28, byteRate);
            putShort(h, 32, 2);
            putShort(h, 34, 16);
            h[36] = 'd'; h[37] = 'a'; h[38] = 't'; h[39] = 'a';
            putInt(h, 40, dataLen);
            out.write(h);
            out.write(pcm);
            out.flush();
            out.close();
            long ms = dataLen / 32L;
            return f.getAbsolutePath() + " · " + dataLen + " بايت · " + ms + " مللي";
        } catch (Throwable t) {
            return "مش قادر يكتب الملف: " + t.getClass().getSimpleName();
        }
    }

    private static void putInt(byte[] b, int at, int v) {
        b[at] = (byte) (v & 0xff);
        b[at + 1] = (byte) ((v >> 8) & 0xff);
        b[at + 2] = (byte) ((v >> 16) & 0xff);
        b[at + 3] = (byte) ((v >> 24) & 0xff);
    }

    private static void putShort(byte[] b, int at, int v) {
        b[at] = (byte) (v & 0xff);
        b[at + 1] = (byte) ((v >> 8) & 0xff);
    }

    private static void step(Context c, Report r, String line) {
        Trail.add(c, "اختبار: " + line);
        Diagnostics.add("selftest", "", "", 0, "step", line);
        if (r != null) r.onStep(line);
    }

    private static void done(Context c, Report r, String line) {
        Trail.add(c, "اختبار: " + line);
        Diagnostics.add("selftest", "", "", 0, "done", line);
        if (r != null) r.onDone(line);
    }
}
