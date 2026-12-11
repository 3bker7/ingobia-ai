package ai.ingobia.voice;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

/**
 * Listens once, in 100 ms blocks, straight into a streaming engine: the words arrive while he is still
 * talking, and the turn ends 320 ms after the last sound. Four rules, because a microphone that fails
 * quietly turns into nonsense: it never runs past its time, it keeps the moment before the first loud
 * block, it never asks the engine for a final result twice, and it always comes back with words or a
 * reason. The stop is a flag read by the loop, never a second thread calling stop() on a released
 * recorder.
 */
public final class StreamRecorder {

    public static final int RATE = 16000;
    public static final int BLOCK = 1600;              // 100 ms
    public static final int PEAK_FLOOR = 350;
    private static final int LOUD_PEAK = 1800;
    private static final int LOUD_AVG = 450;
    private static final int PRE_ROLL_BLOCKS = 4;      // ~400 ms kept before the first loud block
    private static final int SILENCE_STOP_MS = 320;    // his own endpoint: the word is finished
    private static final int NO_SPEECH_MS = 2600;
    public static final int MAX_MS = 8000;

    public interface Screen {
        /** What the engine has heard so far, for the line under the microphone. */
        void heard(String partial);
    }

    public static final class Result {
        public final String text;
        public final String why;
        public final int peak;
        public final long ms;
        public final String source;
        Result(String text, String why, int peak, long ms, String source) {
            this.text = text; this.why = why; this.peak = peak; this.ms = ms; this.source = source;
        }
        public boolean ok() { return text != null && text.length() > 0; }
    }

    private StreamRecorder() { }

    /** Records one command into the engine. Never waits longer than maxMs, never returns without a reason. */
    public static Result capture(Engine engine, int maxMs, Screen screen) {
        if (engine == null) return new Result("", "مفيش محرك", 0, 0, "-");
        Result first = once(engine, maxMs, MediaRecorder.AudioSource.VOICE_RECOGNITION, "المعالج", screen);
        if (first.ok() || first.peak > PEAK_FLOOR) return first;
        // the processed source gave silence: on some phones the raw microphone is the one that works
        engine.cancel();
        Result second = once(engine, maxMs, MediaRecorder.AudioSource.MIC, "الخام", screen);
        return second.ok() || second.peak > first.peak ? second : first;
    }

    private static Result once(Engine engine, int maxMs, int source, String label, Screen screen) {
        if (maxMs <= 0 || maxMs > MAX_MS) maxMs = MAX_MS;
        AudioRecord r = null;
        final long started = System.currentTimeMillis();
        try {
            int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) return new Result("", "مش لاقي المايك", 0, 0, label);
            if (min < BLOCK * 2) min = BLOCK * 2;
            r = new AudioRecord(source, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2);
            if (r.getState() != AudioRecord.STATE_INITIALIZED) return new Result("", "مش لاقي المايك", 0, 0, label);
            r.startRecording();
            if (r.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                return new Result("", "المايك مش بيسجل", 0, System.currentTimeMillis() - started, label);
            }

            byte[] block = new byte[BLOCK * 2];
            java.util.List<byte[]> pre = new java.util.ArrayList<byte[]>();
            boolean speech = false;
            long lastLoud = 0;
            int peakAll = 0;
            String heard = "";
            while (true) {
                int n = r.read(block, 0, block.length);
                long now = System.currentTimeMillis();
                if (n <= 0) {
                    if (!speech) return new Result("", "المايك مش بيقرا", peakAll, now - started, label);
                    break;
                }
                int samples = n / 2;
                int peak = 0;
                long sum = 0;
                for (int i = 0; i < samples; i++) {
                    short v = (short) ((block[i * 2] & 0xff) | (block[i * 2 + 1] << 8));
                    int a = v < 0 ? -v : v;
                    if (a > peak) peak = a;
                    sum += a;
                }
                long avg = sum / Math.max(1, samples);
                if (peak > peakAll) peakAll = peak;
                boolean loud = peak > LOUD_PEAK || avg > LOUD_AVG;
                byte[] copy = new byte[n];
                System.arraycopy(block, 0, copy, 0, n);
                if (!speech) {
                    pre.add(copy);
                    if (pre.size() > PRE_ROLL_BLOCKS) pre.remove(0);
                    if (loud) {
                        speech = true;
                        lastLoud = now;
                        for (int i = 0; i < pre.size(); i++) engine.feed(pre.get(i), pre.get(i).length / 2);
                        pre.clear();
                    } else if (now - started > NO_SPEECH_MS) {
                        return new Result("", "مش سامعك", peakAll, now - started, label);
                    }
                } else {
                    engine.feed(copy, samples);
                    if (loud) lastLoud = now;
                    String p = engine.partial();
                    if (p.length() > 0 && !p.equals(heard)) {
                        heard = p;
                        if (screen != null) {
                            try { screen.heard(p); } catch (Throwable ignored) { }
                        }
                    }
                    if (now - lastLoud > SILENCE_STOP_MS) break;      // he finished the word
                }
                if (now - started > maxMs) break;
            }
            if (!speech) return new Result("", "مش سامعك", peakAll, System.currentTimeMillis() - started, label);
            if (peakAll < PEAK_FLOOR) return new Result("", "مش سامعك", peakAll, System.currentTimeMillis() - started, label);
            String text = engine.finish();          // the only call to the final result
            long ms = System.currentTimeMillis() - started;
            if (text == null || text.length() == 0) return new Result("", "مفهمتش الكلام", peakAll, ms, label);
            return new Result(text, null, peakAll, ms, label);
        } catch (Throwable t) {
            String m = t.getMessage();
            return new Result("", "مش لاقي المايك (" + t.getClass().getSimpleName() + (m == null ? "" : ": " + m) + ")",
                    0, System.currentTimeMillis() - started, label);
        } finally {
            if (r != null) {
                try { r.stop(); } catch (Throwable ignored) { }
                try { r.release(); } catch (Throwable ignored) { }
            }
        }
    }
}
