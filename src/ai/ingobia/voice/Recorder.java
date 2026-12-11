package ai.ingobia.voice;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Records one spoken command as 16 kHz mono PCM16 for the on-device engine.
 *
 * Three rules, because a microphone that fails quietly turns into nonsense from the model:
 * it never blocks longer than it was given, it keeps the moment just before the first loud block
 * (so the first word is not lost), and it always comes back with either audio or a reason.
 */
public final class Recorder {

    public static final int RATE = 16000;
    /** Under this the microphone heard nothing at all, and the model must not be asked. */
    public static final int PEAK_FLOOR = 350;
    private static final int LOUD_PEAK = 1800;
    private static final int LOUD_AVG = 450;
    private static final int PRE_ROLL_BLOCKS = 4;     // ~400 ms kept before the first loud block
    private static final int SILENCE_STOP_MS = 600;   // he stopped talking: stop quickly instead of waiting

    public static final class Result {
        public final short[] pcm;
        public final String why;
        public final int peak;
        public final long ms;
        public final String source;
        Result(short[] pcm, String why, int peak, long ms, String source) {
            this.pcm = pcm; this.why = why; this.peak = peak; this.ms = ms; this.source = source;
        }
        public boolean ok() { return pcm != null && pcm.length > 0; }
    }

    private Recorder() { }

    /** Records one command; never waits longer than maxMs plus a moment, and never returns without a reason. */
    public static Result capture(int maxMs) {
        Result first = once(maxMs, MediaRecorder.AudioSource.VOICE_RECOGNITION, "المعالج");
        if (first.ok() || first.peak > PEAK_FLOOR) return first;
        // the processed source gave pure silence: on some phones the raw microphone is the one that works
        Result second = once(maxMs, MediaRecorder.AudioSource.MIC, "الخام");
        return second.ok() || second.peak > first.peak ? second : first;
    }

    private static Result once(int maxMs, int source, String label) {
        AudioRecord r = null;
        final boolean[] done = new boolean[1];
        final long started = System.currentTimeMillis();
        try {
            int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            if (min <= 0) return new Result(null, "مش لاقي المايك", 0, 0, label);
            if (min < RATE) min = RATE;
            r = new AudioRecord(source, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2);
            if (r.getState() != AudioRecord.STATE_INITIALIZED) {
                return new Result(null, "مش لاقي المايك", 0, 0, label);
            }
            final AudioRecord rec = r;
            // a read that never returns would leave the whole app waiting forever: stop the record from outside
            Thread stopper = new Thread(new Runnable() {
                public void run() {
                    long until = System.currentTimeMillis() + 12000L;
                    while (System.currentTimeMillis() < until) {
                        try { Thread.sleep(100); } catch (InterruptedException e) { return; }
                        synchronized (done) { if (done[0]) return; }
                    }
                    try { rec.stop(); } catch (Throwable ignored) { }
                }
            });
            stopper.setDaemon(true);
            stopper.start();

            r.startRecording();
            if (r.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                return new Result(null, "المايك مش بيسجل", 0, System.currentTimeMillis() - started, label);
            }
            short[] buf = new short[RATE / 10];
            List<short[]> pre = new ArrayList<short[]>();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            boolean speech = false;
            long lastLoud = 0;
            int peakAll = 0;
            while (true) {
                int n = r.read(buf, 0, buf.length);
                long now = System.currentTimeMillis();
                if (n <= 0) {
                    if (!speech) return new Result(null, "المايك مش بيقرا", peakAll, now - started, label);
                    break;
                }
                int peak = 0;
                long sum = 0;
                for (int i = 0; i < n; i++) {
                    int v = buf[i] < 0 ? -buf[i] : buf[i];
                    if (v > peak) peak = v;
                    sum += v;
                }
                long avg = sum / Math.max(1, n);
                if (peak > peakAll) peakAll = peak;
                boolean loud = peak > LOUD_PEAK || avg > LOUD_AVG;
                short[] copy = new short[n];
                System.arraycopy(buf, 0, copy, 0, n);
                if (!speech) {
                    pre.add(copy);
                    if (pre.size() > PRE_ROLL_BLOCKS) pre.remove(0);
                    if (loud) {
                        speech = true;
                        lastLoud = now;
                        for (int i = 0; i < pre.size(); i++) write(out, pre.get(i));
                        pre.clear();
                    } else if (now - started > 2600) {
                        return new Result(null, "مش سامعك", peakAll, now - started, label);
                    }
                } else {
                    write(out, copy);
                    if (loud) lastLoud = now;
                    if (now - lastLoud > SILENCE_STOP_MS) break;
                }
                if (now - started > maxMs) break;
            }
            byte[] all = out.toByteArray();
            if (all.length < RATE / 2) {                 // under half a second is not a command
                return new Result(null, "مش سامعك", peakAll, System.currentTimeMillis() - started, label);
            }
            if (peakAll < PEAK_FLOOR) {                  // nothing but room noise
                return new Result(null, "مش سامعك", peakAll, System.currentTimeMillis() - started, label);
            }
            short[] pcm = new short[all.length / 2];
            for (int i = 0; i < pcm.length; i++) {
                pcm[i] = (short) ((all[i * 2] & 0xff) | (all[i * 2 + 1] << 8));
            }
            return new Result(pcm, null, peakAll, System.currentTimeMillis() - started, label);
        } catch (Throwable t) {
            String m = t.getMessage();
            return new Result(null, "مش لاقي المايك (" + t.getClass().getSimpleName() + (m == null ? "" : ": " + m) + ")",
                    0, System.currentTimeMillis() - started, label);
        } finally {
            synchronized (done) { done[0] = true; }
            if (r != null) {
                try { r.stop(); } catch (Throwable ignored) { }
                try { r.release(); } catch (Throwable ignored) { }
            }
        }
    }

    private static void write(ByteArrayOutputStream out, short[] b) {
        for (int i = 0; i < b.length; i++) {
            out.write(b[i] & 0xff);
            out.write((b[i] >> 8) & 0xff);
        }
    }
}
